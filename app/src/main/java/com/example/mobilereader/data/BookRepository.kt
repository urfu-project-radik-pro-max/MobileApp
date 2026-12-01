package com.example.mobilereader.data

import android.content.Context
import android.net.Uri
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookContent
import com.example.mobilereader.data.model.BookFormat
import com.example.mobilereader.data.model.Bookmark
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.Quote
import com.example.mobilereader.data.model.ReadingProgress
import com.example.mobilereader.data.model.ReadingStatus
import com.example.mobilereader.data.parser.EpubParser
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val bookRepositoryJson = Json { ignoreUnknownKeys = true }

internal fun decodeStoredBooks(serialized: String): List<Book> =
    bookRepositoryJson.decodeFromString(serialized)

internal class BookSourceMissing : IOException("The source document is no longer available")

internal data class OpenedBook(val book: Book, val content: BookContent)

class BookRepository internal constructor(
    private val filesDirectory: File,
    private val cacheDirectory: File,
    private val sources: EpubSources,
    private val writeThumbnail: suspend (ByteArray, File) -> Boolean,
) {
    constructor(context: Context) : this(
        context.filesDir,
        context.cacheDir,
        AndroidEpubSources(context.contentResolver),
        { bytes, file -> writeCoverThumbnail(context, bytes, file) },
    )

    private val storedBooksFile = File(filesDirectory, "books.json")
    private val pendingIndex = File(filesDirectory, "books.json.pending")
    private val storedBooksDirectory = File(filesDirectory, "books")
    private val storedPicturesDirectory = File(filesDirectory, "pictures")
    private val paginationDirectory = File(filesDirectory, "pagination")
    private val pendingDeletions = File(filesDirectory, "pending-book-deletions")
    private val json = bookRepositoryJson
    private val writingLock = Mutex()
    private val initialBooks = readStoredBooks()
    private var storageReady = false
    private val mutableBooks = MutableStateFlow(initialBooks.orEmpty())
    val books: StateFlow<List<Book>> = mutableBooks

    fun bookById(bookId: String): Book? = mutableBooks.value.firstOrNull { it.id == bookId }

    internal suspend fun initialize() = withStorage { }

    suspend fun importEpub(selectedUri: Uri): Book = importEpub(selectedUri.toString())

    internal suspend fun importEpub(sourceUri: String): Book = withStorage {
        sources.persistRead(sourceUri)
        storedBooksDirectory.mkdirs()
        val bookId = UUID.randomUUID().toString()
        val temporaryBookFile = File(storedBooksDirectory, "$bookId.incoming")
        try {
            val contentHash = copyEpubAndHash({ sources.open(sourceUri) }, temporaryBookFile)
            val existing = mutableBooks.value.firstOrNull {
                it.format == BookFormat.EPUB && contentHash.equals(it.contentHash, ignoreCase = true)
            }
            if (existing == null) {
                storeNewEpub(bookId, sourceUri, temporaryBookFile, contentHash)
            } else {
                val updated = existing.copy(sourceUri = sourceUri)
                if (updated != existing) {
                    writeBooks(mutableBooks.value.map { if (it.id == updated.id) updated else it })
                    releaseUnusedRead(existing.sourceUri)
                }
                updated
            }
        } finally {
            temporaryBookFile.delete()
            releaseUnusedRead(sourceUri)
        }
    }

    private suspend fun copyEpubAndHash(openStream: () -> InputStream?, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val coroutineContext = currentCoroutineContext()
        openStream().use { selectedStream ->
            requireNotNull(selectedStream) { "Cannot open selected EPUB" }
            target.outputStream().use { storedStream ->
                val buffer = ByteArray(16 * 1024)
                var totalCopiedBytes = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val readBytes = selectedStream.read(buffer)
                    coroutineContext.ensureActive()
                    if (readBytes < 0) break
                    totalCopiedBytes += readBytes
                    require(totalCopiedBytes <= 768L * 1024 * 1024) { "Selected EPUB is too large" }
                    storedStream.write(buffer, 0, readBytes)
                    digest.update(buffer, 0, readBytes)
                }
            }
        }
        return digest.digest().toHexString()
    }

    private suspend fun storeNewEpub(
        bookId: String,
        sourceUri: String,
        temporaryBookFile: File,
        contentHash: String,
    ): Book {
        val metadata = EpubParser.parseMetadata(temporaryBookFile)
        val temporaryPictures = File(cacheDirectory, "import-check-$bookId")
        try {
            requireSelectableEpubText(EpubParser.parseContent(temporaryBookFile, temporaryPictures))
        } finally {
            temporaryPictures.deleteRecursively()
        }
        currentCoroutineContext().ensureActive()
        val coverFile = File(storedPicturesDirectory, "$bookId.thumb.jpg")
        try {
            val coverFileName = metadata.coverBytes?.let { coverBytes ->
                storedPicturesDirectory.mkdirs()
                if (writeThumbnail(coverBytes, coverFile)) coverFile.name else {
                    coverFile.delete()
                    null
                }
            }
            currentCoroutineContext().ensureActive()
            val newBook = Book(
                id = bookId,
                title = metadata.title?.takeIf { it.isNotBlank() } ?: "Untitled EPUB",
                author = metadata.author,
                format = BookFormat.EPUB,
                sourceUri = sourceUri,
                coverFileName = coverFileName,
                addedAtMillis = System.currentTimeMillis(),
                contentHash = contentHash,
                sizeBytes = temporaryBookFile.length(),
                genres = metadata.genres,
                series = metadata.series,
                seriesNumber = metadata.seriesNumber,
                publisher = metadata.publisher,
                year = metadata.year,
                isbn = metadata.isbn,
                translators = metadata.translators,
                description = metadata.description,
                language = metadata.language,
            )
            writeBooks(mutableBooks.value + newBook)
            return newBook
        } catch (problem: Exception) {
            coverFile.delete()
            throw problem
        }
    }

    internal suspend fun refreshSources() = withStorage {
        val grants = sources.persistedReads()
        for (book in mutableBooks.value) {
            currentCoroutineContext().ensureActive()
            val sourceUri = requireNotNull(book.sourceUri)
            if (sourceUri !in grants || sources.probe(sourceUri) == EpubSourceStatus.MISSING) {
                deleteStoredBook(book.id)
            }
        }
        pruneUnusedAssets()
    }

    internal suspend fun openBook(bookId: String, settings: ReaderSettings): OpenedBook = withStorage {
        val book = bookById(bookId) ?: throw BookSourceMissing()
        val sourceUri = requireNotNull(book.sourceUri)
        requireSource(book, sourceUri)
        val extracted = File(storedPicturesDirectory, bookId)
        val localFile = book.fileName?.let { File(storedBooksDirectory, it) }?.takeIf(File::isFile)
        if (localFile != null) {
            checkSourceRead(book, sourceUri) { openSource(sourceUri).close() }
            val content = parseReadingContent(localFile, extracted)
            currentCoroutineContext().ensureActive()
            val opened = bookOpened(book, localFile.name, settings)
            writeBooks(mutableBooks.value.map { if (it.id == bookId) opened else it })
            return@withStorage OpenedBook(opened, content)
        }
        switchActiveBook(book, sourceUri, settings, extracted)
    }

    private suspend fun switchActiveBook(
        book: Book,
        sourceUri: String,
        settings: ReaderSettings,
        extracted: File,
    ): OpenedBook {
        storedBooksDirectory.mkdirs()
        val temporary = File(storedBooksDirectory, "${book.id}.incoming")
        val finalFile = File(storedBooksDirectory, "${book.id}.epub")
        var committed = false
        try {
            val contentHash = checkSourceRead(book, sourceUri) {
                copyEpubAndHash({ openSource(sourceUri) }, temporary)
            }
            if (book.contentHash != null && !contentHash.equals(book.contentHash, ignoreCase = true)) {
                throw IOException("The source EPUB has changed since import")
            }
            val content = parseReadingContent(temporary, extracted)
            currentCoroutineContext().ensureActive()
            moveAtomically(temporary, finalFile)
            val opened = bookOpened(book.copy(contentHash = contentHash), finalFile.name, settings)
            writeBooks(mutableBooks.value.map {
                when {
                    it.id == book.id -> opened
                    it.fileName != null -> it.copy(fileName = null)
                    else -> it
                }
            })
            committed = true
            pruneUnusedAssets()
            return OpenedBook(opened, content)
        } finally {
            temporary.delete()
            if (!committed) {
                finalFile.delete()
                if (book.fileName == null) extracted.deleteRecursively()
            }
        }
    }

    private fun parseReadingContent(file: File, extracted: File): BookContent =
        EpubParser.parseContent(file, extracted).also { content ->
            requireSelectableEpubText(content)
            val cover = File(extracted, "reader-cover")
            if (!cover.isFile) {
                EpubParser.parseMetadata(file).coverBytes?.let { bytes ->
                    extracted.mkdirs()
                    cover.writeBytes(bytes)
                }
            }
        }

    private fun bookOpened(book: Book, fileName: String, settings: ReaderSettings): Book {
        val now = System.currentTimeMillis()
        return book.copy(
            fileName = fileName,
            lastOpenedAtMillis = now,
            startedAtMillis = book.startedAtMillis ?: now,
            status = if (book.status == ReadingStatus.FINISHED) book.status else ReadingStatus.READING,
            readerSettings = book.readerSettings ?: settings,
        )
    }

    private fun requireSource(book: Book, sourceUri: String) {
        if (sourceUri !in sources.persistedReads() || sources.probe(sourceUri) == EpubSourceStatus.MISSING) {
            deleteStoredBook(book.id)
            throw BookSourceMissing()
        }
    }

    private fun openSource(sourceUri: String): InputStream =
        sources.open(sourceUri) ?: throw IOException("The document provider is unavailable")

    private suspend fun <T> checkSourceRead(book: Book, sourceUri: String, read: suspend () -> T): T =
        try {
            read()
        } catch (problem: CancellationException) {
            throw problem
        } catch (problem: Exception) {
            requireSource(book, sourceUri)
            throw problem
        }

    internal fun paginationFileFor(bookId: String): File = File(paginationDirectory, "$bookId.json")

    internal suspend fun writeActivePagination(bookId: String, write: (File) -> Unit) = withStorage {
        if (bookById(bookId)?.fileName != null) write(paginationFileFor(bookId))
    }

    fun coverFileFor(book: Book): File? = book.coverFileName?.let { coverName ->
        File(storedPicturesDirectory, coverName).takeIf { it.isFile }
    }

    internal fun readerCoverFileFor(book: Book): File? =
        File(File(storedPicturesDirectory, book.id), "reader-cover").takeIf(File::isFile)

    suspend fun deleteBook(bookId: String) = withStorage { deleteStoredBook(bookId) }

    private fun deleteStoredBook(bookId: String) {
        val pending = File(pendingDeletions, deletionDirectoryName(bookId))
        val book = bookById(bookId)
        if (book != null) {
            val assets = deletionAssets(book, pending)
            restoreDeletedAssets(assets)
            if (!pending.isDirectory && !pending.mkdirs()) throw IOException("Cannot stage book deletion")
            try {
                for ((original, staged) in assets) {
                    if (original.exists()) moveAtomically(original, staged)
                }
                writeBooks(mutableBooks.value.filterNot { it.id == bookId })
            } catch (problem: Exception) {
                try {
                    restoreDeletedAssets(assets)
                } catch (restoreProblem: IOException) {
                    problem.addSuppressed(restoreProblem)
                }
                throw problem
            }
        }
        try {
            if (!pending.deleteRecursively()) throw IOException("Cannot remove staged book files")
        } finally {
            releaseUnusedRead(book?.sourceUri)
        }
    }

    private fun epubFileFor(book: Book) =
        File(storedBooksDirectory, book.fileName ?: "${book.id}.epub")

    private fun deletionDirectoryName(bookId: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bookId.toByteArray())

    private fun deletionAssets(book: Book, pending: File): List<Pair<File, File>> = buildList {
        add(epubFileFor(book) to File(pending, "epub"))
        book.coverFileName?.let { add(File(storedPicturesDirectory, it) to File(pending, "cover")) }
        add(File(storedPicturesDirectory, book.id) to File(pending, "extracted"))
        add(paginationFileFor(book.id) to File(pending, "pagination"))
    }

    private fun restoreDeletedAssets(assets: List<Pair<File, File>>) {
        for ((original, staged) in assets) {
            if (staged.exists()) moveAtomically(staged, original)
        }
    }

    suspend fun saveReaderSettings(bookId: String, readerSettings: ReaderSettings) =
        changeBook(bookId) { it.copy(readerSettings = readerSettings) }

    suspend fun saveProgress(bookId: String, readingProgress: ReadingProgress) =
        changeBook(bookId) { it.copy(progress = readingProgress) }

    suspend fun markFinished(bookId: String) = changeBook(bookId) { oldBook ->
        if (oldBook.status == ReadingStatus.FINISHED) oldBook else oldBook.copy(
            status = ReadingStatus.FINISHED,
            finishedAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun addReadingSeconds(bookId: String, elapsedSeconds: Long) =
        changeBook(bookId) { it.copy(readingSeconds = it.readingSeconds + elapsedSeconds) }

    suspend fun toggleBookmark(bookId: String, bookmark: Bookmark) = changeBook(bookId) { oldBook ->
        oldBook.copy(bookmarks = oldBook.bookmarks + bookmark.copy(bookId = bookId))
    }

    suspend fun removeBookmark(bookId: String, bookmarkId: String) = changeBook(bookId) { oldBook ->
        oldBook.copy(bookmarks = oldBook.bookmarks.filterNot { it.id == bookmarkId })
    }

    suspend fun addQuote(bookId: String, quote: Quote) = changeBook(bookId) { oldBook ->
        oldBook.copy(quotes = oldBook.quotes + quote.copy(bookId = bookId))
    }

    suspend fun removeQuote(bookId: String, quoteId: String) = changeBook(bookId) { oldBook ->
        oldBook.copy(quotes = oldBook.quotes.filterNot { it.id == quoteId })
    }

    private suspend fun changeBook(bookId: String, update: (Book) -> Book) = changeBookList { oldBooks ->
        oldBooks.map { oldBook -> if (oldBook.id == bookId) update(oldBook) else oldBook }
    }

    private suspend fun changeBookList(update: (List<Book>) -> List<Book>) = withStorage {
        val newBooks = update(mutableBooks.value)
        if (newBooks != mutableBooks.value) writeBooks(newBooks)
    }

    private suspend fun <T> withStorage(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        writingLock.withLock {
            if (!storageReady) prepareStorage()
            action()
        }
    }

    private fun writeBooks(newBooks: List<Book>) {
        try {
            pendingIndex.writeText(json.encodeToString(newBooks))
            moveAtomically(pendingIndex, storedBooksFile)
            mutableBooks.value = newBooks
        } finally {
            if (pendingIndex.isFile) pendingIndex.delete()
        }
    }

    private fun moveAtomically(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun readStoredBooks(): List<Book>? = runCatching {
        if (storedBooksFile.exists()) decodeStoredBooks(storedBooksFile.readText()) else emptyList()
    }.getOrNull()

    private fun prepareStorage() {
        if (initialBooks == null) throw IOException("Cannot read the library index")
        if (pendingIndex.isFile) pendingIndex.delete()
        val storedBooks = mutableBooks.value
        // The index is the commit point. Recover files only if their book still exists.
        val booksByDirectory = storedBooks.associateBy { deletionDirectoryName(it.id) }
        for (pending in pendingDeletions.listFiles().orEmpty()) {
            val book = booksByDirectory[pending.name]
            if (book?.sourceUri != null) restoreDeletedAssets(deletionAssets(book, pending))
            pending.deleteRecursively()
        }
        val withSources = storedBooks.filter { !it.sourceUri.isNullOrBlank() }
        val active = withSources.filter { it.fileName != null }.maxByOrNull { it.lastOpenedAtMillis ?: 0L }
        val retained = withSources.map { book ->
            if (book.id != active?.id && book.fileName != null) book.copy(fileName = null) else book
        }
        if (retained != storedBooks) writeBooks(retained)
        pruneUnusedAssets()
        val referencedUris = retained.mapNotNullTo(mutableSetOf(), Book::sourceUri)
        for (uri in sources.persistedReads() - referencedUris) sources.releaseRead(uri)
        storageReady = true
    }

    private fun pruneUnusedAssets() {
        val library = mutableBooks.value
        val active = library.firstOrNull { it.fileName != null }
        val covers = library.mapNotNullTo(mutableSetOf(), Book::coverFileName)
        storedBooksDirectory.listFiles().orEmpty().filter { it.name != active?.fileName }
            .forEach { it.deleteRecursively() }
        storedPicturesDirectory.listFiles().orEmpty().filter { it.name != active?.id && it.name !in covers }
            .forEach { it.deleteRecursively() }
        paginationDirectory.listFiles().orEmpty().filter { it.name != active?.let { "${it.id}.json" } }
            .forEach { it.deleteRecursively() }
        cacheDirectory.listFiles().orEmpty().filter { it.name.startsWith("import-check-") }
            .forEach { it.deleteRecursively() }
    }

    private fun releaseUnusedRead(sourceUri: String?) {
        if (sourceUri != null && mutableBooks.value.none { it.sourceUri == sourceUri } &&
            sourceUri in sources.persistedReads()
        ) {
            sources.releaseRead(sourceUri)
        }
    }
}

internal fun requireSelectableEpubText(content: BookContent) {
    val containsText = content.chapters.any { chapter ->
        chapter.elements.any { element ->
            val readableText = when (element) {
                is ContentElement.Paragraph -> element.text.text
                is ContentElement.Heading -> element.text
                is ContentElement.Table -> element.flatText()
                else -> ""
            }
            readableText.any(Char::isLetterOrDigit)
        }
    }
    require(containsText) {
        "EPUB has no selectable text and cannot be imported as a text book"
    }
}
