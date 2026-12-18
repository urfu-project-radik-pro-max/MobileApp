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
import com.example.mobilereader.data.parser.ReaderResourceLimits
import com.example.mobilereader.data.parser.moveFileAtomically
import java.io.File
import java.io.IOException
import java.io.InputStream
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

    private class CachedOpenContent(
        val bookId: String,
        val contentHash: String?,
        val fileName: String,
        val fileLength: Long,
        val fileLastModified: Long,
        val content: BookContent,
    )

    private val storedBooksFile = File(filesDirectory, "books.json")
    private val pendingIndex = File(filesDirectory, "books.json.pending")
    private val storedBooksDirectory = File(filesDirectory, "books")
    private val storedPicturesDirectory = File(filesDirectory, "pictures")
    private val paginationDirectory = File(filesDirectory, "pagination")
    private val pendingDeletions = File(filesDirectory, "pending-book-deletions")
    private val json = bookRepositoryJson
    private val writingLock = Mutex()
    private var storageReady = false
    private var cachedOpenContent: CachedOpenContent? = null
    private val mutableBooks = MutableStateFlow<List<Book>>(emptyList())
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
                updateDuplicateSource(existing, sourceUri)
            }
        } finally {
            temporaryBookFile.delete()
            releaseUnusedRead(sourceUri)
        }
    }

    internal suspend fun importAndActivateEpub(
        selectedUri: Uri,
        settings: ReaderSettings,
    ): Book = importAndActivateEpub(selectedUri.toString(), settings)

    internal suspend fun importAndActivateEpub(
        sourceUri: String,
        settings: ReaderSettings,
    ): Book = withStorage {
        sources.persistRead(sourceUri)
        storedBooksDirectory.mkdirs()
        val bookId = UUID.randomUUID().toString()
        val temporaryBookFile = File(storedBooksDirectory, "$bookId.incoming")
        try {
            val contentHash = copyEpubAndHash({ sources.open(sourceUri) }, temporaryBookFile)
            val existing = mutableBooks.value.firstOrNull {
                it.format == BookFormat.EPUB && contentHash.equals(it.contentHash, ignoreCase = true)
            }
            if (existing != null) {
                updateDuplicateSource(existing, sourceUri)
            } else {
                storeAndActivateNewEpub(bookId, sourceUri, temporaryBookFile, contentHash, settings)
            }
        } finally {
            temporaryBookFile.delete()
            releaseUnusedRead(sourceUri)
        }
    }

    private fun updateDuplicateSource(existing: Book, sourceUri: String): Book {
        val updated = existing.copy(sourceUri = sourceUri)
        if (updated != existing) {
            writeBooks(mutableBooks.value.map { if (it.id == updated.id) updated else it })
            releaseUnusedRead(existing.sourceUri)
        }
        return updated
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
        val context = currentCoroutineContext()
        val temporaryPictures = File(cacheDirectory, "import-check-$bookId")
        val parsed = try {
            EpubParser.parsePackage(
                file = temporaryBookFile,
                imagesDir = temporaryPictures,
                checkActive = { context.ensureActive() },
            ).also { requireSelectableEpubText(it.content) }
        } finally {
            temporaryPictures.deleteRecursively()
        }
        val metadata = parsed.metadata
        context.ensureActive()
        val coverFile = File(storedPicturesDirectory, "$bookId.thumb.jpg")
        try {
            val coverFileName = writeCoverFile(metadata.coverBytes, coverFile)
            context.ensureActive()
            val newBook = buildImportedBook(
                bookId = bookId,
                sourceUri = sourceUri,
                coverFileName = coverFileName,
                contentHash = contentHash,
                sizeBytes = temporaryBookFile.length(),
                metadata = metadata,
            )
            writeBooks(mutableBooks.value + newBook)
            return newBook
        } catch (problem: Exception) {
            coverFile.delete()
            throw problem
        }
    }

    private suspend fun storeAndActivateNewEpub(
        bookId: String,
        sourceUri: String,
        temporaryBookFile: File,
        contentHash: String,
        settings: ReaderSettings,
    ): Book {
        val context = currentCoroutineContext()
        val extracted = File(storedPicturesDirectory, bookId)
        val finalFile = File(storedBooksDirectory, "$bookId.epub")
        val coverFile = File(storedPicturesDirectory, "$bookId.thumb.jpg")
        var committed = false
        try {
            val parsed = EpubParser.parsePackage(
                file = temporaryBookFile,
                imagesDir = extracted,
                checkActive = { context.ensureActive() },
            )
            requireSelectableEpubText(parsed.content)
            val metadata = parsed.metadata
            context.ensureActive()
            val coverFileName = writeCoverFile(metadata.coverBytes, coverFile)
            metadata.coverBytes?.let { bytes ->
                extracted.mkdirs()
                File(extracted, "reader-cover").writeBytes(bytes)
            }
            context.ensureActive()
            val sizeBytes = temporaryBookFile.length()
            moveAtomically(temporaryBookFile, finalFile)
            val opened = bookOpened(
                buildImportedBook(
                    bookId = bookId,
                    sourceUri = sourceUri,
                    coverFileName = coverFileName,
                    contentHash = contentHash,
                    sizeBytes = sizeBytes,
                    metadata = metadata,
                ),
                finalFile.name,
                settings.copy(centerHeadings = false),
            )
            writeBooks(
                mutableBooks.value.map {
                    if (it.fileName != null) it.copy(fileName = null) else it
                } + opened,
            )
            committed = true
            cachedOpenContent = CachedOpenContent(
                bookId = opened.id,
                contentHash = opened.contentHash,
                fileName = finalFile.name,
                fileLength = finalFile.length(),
                fileLastModified = finalFile.lastModified(),
                content = parsed.content,
            )
            pruneUnusedAssets()
            return opened
        } finally {
            if (!committed) {
                coverFile.delete()
                finalFile.delete()
                extracted.deleteRecursively()
            }
        }
    }

    private suspend fun writeCoverFile(coverBytes: ByteArray?, coverFile: File): String? =
        coverBytes?.let { bytes ->
            storedPicturesDirectory.mkdirs()
            if (writeThumbnail(bytes, coverFile)) coverFile.name else {
                coverFile.delete()
                null
            }
        }

    private fun buildImportedBook(
        bookId: String,
        sourceUri: String,
        coverFileName: String?,
        contentHash: String,
        sizeBytes: Long,
        metadata: com.example.mobilereader.data.model.BookMetadata,
    ): Book = Book(
        id = bookId,
        title = metadata.title?.trim().orEmpty(),
        author = metadata.author,
        format = BookFormat.EPUB,
        sourceUri = sourceUri,
        coverFileName = coverFileName,
        addedAtMillis = System.currentTimeMillis(),
        contentHash = contentHash,
        sizeBytes = sizeBytes,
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
            val coroutineContext = currentCoroutineContext()
            val content = cachedOpenContent
                ?.takeIf {
                    it.bookId == bookId &&
                        it.contentHash == book.contentHash &&
                        it.fileName == localFile.name &&
                        it.fileLength == localFile.length() &&
                        it.fileLastModified == localFile.lastModified()
                }
                ?.content
                ?: parseReadingContent(localFile, extracted) { coroutineContext.ensureActive() }.also {
                    cachedOpenContent = CachedOpenContent(
                        bookId = bookId,
                        contentHash = book.contentHash,
                        fileName = localFile.name,
                        fileLength = localFile.length(),
                        fileLastModified = localFile.lastModified(),
                        content = it,
                    )
                }
            coroutineContext.ensureActive()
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
            val coroutineContext = currentCoroutineContext()
            val contentHash = checkSourceRead(book, sourceUri) {
                copyEpubAndHash({ openSource(sourceUri) }, temporary)
            }
            if (book.contentHash != null && !contentHash.equals(book.contentHash, ignoreCase = true)) {
                throw IOException("The source EPUB has changed since import")
            }
            val content = parseReadingContent(temporary, extracted) { coroutineContext.ensureActive() }
            coroutineContext.ensureActive()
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
            cachedOpenContent = CachedOpenContent(
                bookId = opened.id,
                contentHash = opened.contentHash,
                fileName = finalFile.name,
                fileLength = finalFile.length(),
                fileLastModified = finalFile.lastModified(),
                content = content,
            )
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

    private fun parseReadingContent(
        file: File,
        extracted: File,
        checkActive: () -> Unit,
    ): BookContent {
        val cover = File(extracted, "reader-cover")
        return if (!cover.isFile) {
            val parsed = EpubParser.parsePackage(file, extracted, checkActive = checkActive)
            requireSelectableEpubText(parsed.content)
            parsed.metadata.coverBytes?.let { bytes ->
                extracted.mkdirs()
                cover.writeBytes(bytes)
            }
            parsed.content
        } else {
            EpubParser.parseContent(file, extracted, ReaderResourceLimits.DEFAULT, checkActive).also { content ->
                requireSelectableEpubText(content)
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
                if (cachedOpenContent?.bookId == bookId) cachedOpenContent = null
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
        changeBook(bookId) { it.copy(readerSettings = readerSettings.copy(centerHeadings = false)) }

    suspend fun updateReaderSettings(
        bookId: String,
        fallback: ReaderSettings,
        transform: (ReaderSettings) -> ReaderSettings,
    ): ReaderSettings {
        var result = fallback.copy(centerHeadings = false)
        changeBook(bookId) { oldBook ->
            val current = (oldBook.readerSettings ?: fallback).copy(centerHeadings = false)
            result = transform(current).copy(centerHeadings = false)
            oldBook.copy(readerSettings = result)
        }
        return result
    }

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

    suspend fun toggleBookmark(bookId: String, bookmark: Bookmark) =
        toggleBookmark(bookId, bookmark) { existing ->
            existing.id == bookmark.id ||
                (bookmark.textPosition != null && existing.textPosition == bookmark.textPosition) ||
                (bookmark.textPosition == null && existing.textPosition == null &&
                    existing.flatIndex == bookmark.flatIndex)
        }

    suspend fun toggleBookmark(
        bookId: String,
        bookmark: Bookmark,
        matchesExisting: (Bookmark) -> Boolean,
    ) = changeBook(bookId) { oldBook ->
        val hasMatch = oldBook.bookmarks.any(matchesExisting)
        val updated = if (hasMatch) {
            oldBook.bookmarks.filterNot(matchesExisting)
        } else {
            oldBook.bookmarks + bookmark.copy(bookId = bookId)
        }
        oldBook.copy(bookmarks = updated)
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
        moveFileAtomically(from, to)
    }

    private fun readStoredBooks(): List<Book>? = runCatching {
        if (storedBooksFile.exists()) decodeStoredBooks(storedBooksFile.readText()) else emptyList()
    }.getOrNull()

    private fun prepareStorage() {
        val storedBooks = readStoredBooks() ?: throw IOException("Cannot read the library index")
        mutableBooks.value = storedBooks
        if (pendingIndex.isFile) pendingIndex.delete()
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
