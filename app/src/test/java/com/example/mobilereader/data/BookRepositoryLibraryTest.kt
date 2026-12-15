package com.example.mobilereader.data

import com.example.mobilereader.BookRoute
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookFormat
import com.example.mobilereader.data.model.BookTextPosition
import com.example.mobilereader.data.model.Bookmark
import com.example.mobilereader.data.model.ReadingProgress
import com.example.mobilereader.initialBookRoute
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookRepositoryLibraryTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val deleted = book("deleted", "old-name.epub", "old-cover.jpg")
    private val kept = book("kept")
    private val sources = FakeEpubSources()
    private val index get() = File(temp.root, "books.json")

    @Test
    fun deleteRemovesOnlySelectedBookAndItsAssets() = runTest {
        val deletedFiles = seedAssets(deleted)
        val keptFiles = seedAssets(kept)
        saveIndex(deleted, kept)
        val repository = repository()

        repository.deleteBook(deleted.id)
        repository.deleteBook(deleted.id)

        assertEquals(listOf(kept), repository.books.value)
        assertEquals(listOf(kept), decodeStoredBooks(index.readText()))
        assertTrue(deletedFiles.none(File::exists))
        assertTrue(keptFiles.all(File::exists))
        assertNull(repository.coverFileFor(deleted))
        val reopened = repository()
        assertEquals(BookRoute.Library, initialBookRoute(true, deleted.id, "reading", reopened.books.value))
        assertEquals(BookRoute.Library, initialBookRoute(false, null, null, reopened.books.value))
        assertTrue(runCatching { reopened.openBook(deleted.id, ReaderSettings()) }.exceptionOrNull() is IOException)
    }

    @Test
    fun failedIndexWriteRestoresFilesAndAllowsRetry() = runTest {
        val assets = seedAssets(deleted)
        saveIndex(deleted)
        val blockedWrite = temp.newFolder("books.json.pending")
        val repository = repository()

        val failure = runCatching { repository.deleteBook(deleted.id) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(listOf(deleted), repository.books.value)
        assertEquals(listOf(deleted), decodeStoredBooks(index.readText()))
        assertTrue(assets.all(File::exists))
        assertTrue(blockedWrite.delete())
        repository.deleteBook(deleted.id)
        assertTrue(assets.none(File::exists))
    }

    @Test
    fun restartRestoresUncommittedDeletionAndCleansCommittedDeletion() = runTest {
        val active = kept.copy(fileName = "kept.epub", lastOpenedAtMillis = 1L)
        val assets = seedAssets(active)
        val pendingUncommitted = pendingDirectory(kept)
        assertTrue(assets.first().renameTo(File(pendingUncommitted, "epub")))
        val pendingCommitted = pendingDirectory(deleted)
        File(pendingCommitted, "cover").writeText("staged after commit")
        saveIndex(active)

        val reopened = repository()
        reopened.initialize()

        assertEquals(listOf(active), reopened.books.value)
        assertTrue(assets.all(File::exists))
        assertFalse(pendingUncommitted.exists())
        assertFalse(pendingCommitted.exists())
    }

    @Test
    fun missingCoverDoesNotUseAnotherBooksCover() = runTest {
        val withoutCover = deleted.copy(coverFileName = null)
        val keptFiles = seedAssets(kept)
        saveIndex(withoutCover, kept)
        val repository = repository()

        assertNull(repository.coverFileFor(withoutCover))
        assertNull(repository.coverFileFor(deleted))
        repository.deleteBook(withoutCover.id)
        assertTrue(keptFiles.all(File::exists))
    }

    @Test
    fun importLoadAndColdStartKeepBookMetadataAndProgress() = runTest {
        val epub = temp.newFile("sample.epub")
        writeEpub(epub)
        val repository = repository()

        val imported = repository.importEpub(sources.register(epub))
        assertEquals("A test book", imported.title)
        assertEquals("Sample Author", imported.author)
        assertTrue(repository.coverFileFor(imported)?.isFile == true)
        assertEquals(imported, repository.books.value.single())
        val content = repository.openBook(imported.id, ReaderSettings()).content
        assertEquals(1, content.chapters.size)

        val progress = ReadingProgress(
            fraction = 0.5f,
            elementIndex = 1,
            textPosition = BookTextPosition(0, 1, 5, "sample"),
        )
        repository.saveProgress(imported.id, progress)
        assertEquals(progress, repository.books.value.single().progress)

        val restarted = repository()
        restarted.initialize()
        assertEquals(BookRoute.Reading(imported.id), initialBookRoute(false, null, null, restarted.books.value))
        val restored = requireNotNull(restarted.bookById(imported.id))
        assertEquals(progress, restored.progress)
        assertEquals(content.chapters.size, restarted.openBook(restored.id, ReaderSettings()).content.chapters.size)
    }

    @Test
    fun importingTheSameEpubTwiceKeepsOneBookAndPersistsItsSha256() = runTest {
        val epub = temp.newFile("sample.epub").also { writeEpub(it) }
        val repository = repository()

        val first = repository.importEpub(sources.register(epub))
        val duplicate = repository.importEpub(sources.register(epub))

        val expectedHash = MessageDigest.getInstance("SHA-256").digest(epub.readBytes()).toHexString()
        assertEquals(expectedHash, first.contentHash)
        assertEquals(first, duplicate)
        assertStoredImports(first)
    }

    @Test
    fun identicalEpubBytesUnderAnotherUriUpdateTheExistingBook() = runTest {
        val original = temp.newFile("first.epub").also { writeEpub(it) }
        val renamed = original.copyTo(File(temp.root, "renamed.epub"))
        val first = repository().importEpub(sources.register(original))

        val duplicate = repository().importEpub(sources.register(renamed))

        assertEquals(first.copy(sourceUri = sources.uriFor(renamed)), duplicate)
        assertEquals(setOf(duplicate.sourceUri), sources.persistedReads())
        assertStoredImports(duplicate)
    }

    @Test
    fun concurrentImportsOfIdenticalBytesKeepOneBook() = runTest {
        val epub = temp.newFile("concurrent.epub").also { writeEpub(it) }
        val repository = repository()
        val ready = CyclicBarrier(2)
        val sourceUri = sources.register(epub)

        val imports = List(2) {
            async(Dispatchers.Default) {
                ready.await(10, TimeUnit.SECONDS)
                repository.importEpub(sourceUri)
            }
        }.awaitAll()

        assertEquals(imports.first(), imports.last())
        assertEquals(listOf(imports.first()), repository.books.value)
        assertStoredImports(imports.first())
    }

    @Test
    fun legacyBookWithoutUriAndItsAssetsAreRemovedOnStartup() = runTest {
        val legacy = deleted.copy(sourceUri = null)
        val assets = seedAssets(legacy)
        saveIndex(legacy, kept)
        val repository = repository()

        repository.initialize()

        assertEquals(listOf(kept), repository.books.value)
        assertEquals(listOf(kept), decodeStoredBooks(index.readText()))
        assertTrue(assets.none(File::exists))
    }

        @Test
    fun distinctEpubsWithIdenticalMetadataRemainSeparateBooks() = runTest {
        val firstSource = temp.newFile("first.epub").also { writeEpub(it, "First text.") }
        val secondSource = temp.newFile("second.epub").also { writeEpub(it, "Other text.") }
        val repository = repository()

        val first = repository.importEpub(sources.register(firstSource))
        val second = repository.importEpub(sources.register(secondSource))

        assertEquals(first.title, second.title)
        assertEquals(first.author, second.author)
        assertTrue(first.id != second.id)
        assertTrue(first.contentHash != second.contentHash)
        assertStoredImports(first, second)
    }

    @Test
    fun duplicateImportReturnsLatestReadingProgressBookmarksAndSettings() = runTest {
        val epub = temp.newFile("saved-progress.epub").also { writeEpub(it) }
        val repository = repository()
        val id = repository.importEpub(sources.register(epub)).id
        val position = BookTextPosition(0, 1, 5, "sample")
        val progress = ReadingProgress(elementIndex = 1, fraction = 0.5f, textPosition = position)
        val bookmark = Bookmark("saved", 1, 0, "Chapter", 1L, textPosition = position)
        val settings = ReaderSettings(fontSizeSp = 27f)
        repository.saveProgress(id, progress)
        repository.toggleBookmark(id, bookmark)
        repository.saveReaderSettings(id, settings)

        val duplicate = repository.importEpub(sources.register(epub))

        assertEquals(id, duplicate.id)
        assertEquals(progress, duplicate.progress)
        assertEquals(listOf(bookmark.copy(bookId = id)), duplicate.bookmarks)
        assertEquals(settings, duplicate.readerSettings)
        assertStoredImports(duplicate)
    }

    @Test
    fun duplicateAndFailedImportCleanUpTemporaryFiles() = runTest {
        val epub = temp.newFile("sample.epub").also { writeEpub(it) }
        val repository = repository()
        val stored = repository.importEpub(sources.register(epub))

        repository.importEpub(sources.register(epub))
        val failure = runCatching {
            repository.importEpub(sources.register(temp.newFile("broken.epub").apply { writeText("Broken EPUB") }))
        }.exceptionOrNull()

        assertTrue(failure is ZipException)
        assertStoredImports(stored)
    }

    @Test
    fun deletedEpubCanBeImportedAgainWithANewId() = runTest {
        val epub = temp.newFile("sample.epub").also { writeEpub(it) }
        val repository = repository()
        val first = repository.importEpub(sources.register(epub))

        repository.deleteBook(first.id)
        val reimported = repository.importEpub(sources.register(epub))

        assertTrue(first.id != reimported.id)
        assertEquals(first.contentHash, reimported.contentHash)
        assertNull(repository.bookById(first.id))
        assertStoredImports(reimported)
    }

    @Test
    fun corruptEpubDoesNotLeaveAnEntryOrCopiedFiles() = runTest {
        val repository = repository()

        val failure = runCatching {
            repository.importEpub(sources.register(temp.newFile("invalid.epub").apply { writeText("Not a ZIP archive") }))
        }.exceptionOrNull()

        assertTrue(failure is ZipException)
        assertTrue(repository.books.value.isEmpty())
        assertTrue(repository().books.value.isEmpty())
        assertTrue(File(temp.root, "books").listFiles().orEmpty().isEmpty())
        assertTrue(File(temp.root, "pictures").listFiles().orEmpty().isEmpty())
        assertTrue(sources.persistedReads().isEmpty())
    }

    @Test
    fun openingAnotherBookClearsThePreviousFullCopyResourcesAndPagination() = runTest {
        val first = epub("first.epub", "First.")
        val second = epub("second.epub", "Second.")
        val repository = repository()
        val imported = repository.importEpub(first)
        val active = repository.openBook(imported.id, ReaderSettings()).book
        val other = repository.importEpub(second)
        val previousFiles = seedReadingCache(active)

        assertEquals(setOf(active.fileName), assetNames("books"))
        assertNull(repository.bookById(other.id)?.lastOpenedAtMillis)
        assertTrue(requireNotNull(repository.coverFileFor(other)).length() < 100)
        val newActive = repository.openBook(other.id, ReaderSettings()).book
        repository.writeActivePagination(active.id) { it.writeText("stale") }

        assertEquals(setOf(newActive.fileName), assetNames("books"))
        assertTrue(previousFiles.none(File::exists))
        assertEquals(setOf(active.coverFileName, other.coverFileName, other.id), assetNames("pictures"))
        assertNull(repository.bookById(active.id)?.fileName)
        assertEquals(setOf(first, second), sources.persistedReads())
    }

    @Test
    fun corruptOrChangedSourceDoesNotReplaceTheActiveCopy() = runTest {
        val repository = repository()
        val first = repository.importEpub(epub("first.epub", "First."))
        val secondUri = epub("second.epub", "Second.")
        val second = repository.importEpub(secondUri)
        val active = repository.openBook(first.id, ReaderSettings()).book
        val previousFiles = seedReadingCache(active)
        sources.files.getValue(secondUri).writeText("Not an EPUB anymore")

        val failure = runCatching { repository.openBook(second.id, ReaderSettings()) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(active, repository.bookById(active.id))
        assertEquals(second, repository.bookById(second.id))
        assertEquals(setOf(active.fileName), assetNames("books"))
        assertTrue(previousFiles.all(File::exists))
    }

    @Test
    fun cancellationDuringCopyRetainsTheLastOpenedBook() = runTest {
        val repository = repository()
        val first = repository.importEpub(epub("first.epub", "First."))
        val secondUri = epub("second.epub", "Second.")
        val second = repository.importEpub(secondUri)
        val active = repository.openBook(first.id, ReaderSettings()).book
        val reading = CountDownLatch(1)
        val resumeRead = CountDownLatch(1)
        sources.openOverride = {
            object : InputStream() {
                override fun read(): Int {
                    reading.countDown()
                    check(resumeRead.await(10, TimeUnit.SECONDS))
                    return -1
                }
            }
        }
        val switching = async(Dispatchers.Default) { repository.openBook(second.id, ReaderSettings()) }
        try {
            assertTrue(reading.await(10, TimeUnit.SECONDS))
            switching.cancel()
        } finally {
            resumeRead.countDown()
            switching.cancelAndJoin()
        }
        assertEquals(setOf(active.fileName), assetNames("books"))
        assertEquals(active, repository.bookById(active.id))
        assertNull(repository.bookById(second.id)?.fileName)
    }

    @Test
    fun failedActivationCommitKeepsThePreviousBookAndCleansTheCandidate() = runTest {
        val repository = repository()
        val first = repository.importEpub(epub("first.epub", "First."))
        val second = repository.importEpub(epub("second.epub", "Second."))
        val active = repository.openBook(first.id, ReaderSettings()).book
        val previousFiles = seedReadingCache(active)
        temp.newFolder("books.json.pending")

        val failure = runCatching { repository.openBook(second.id, ReaderSettings()) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(listOf(active, second), decodeStoredBooks(index.readText()))
        assertEquals(setOf(active.fileName), assetNames("books"))
        assertFalse(second.id in assetNames("pictures"))
        assertTrue(previousFiles.all(File::exists))
    }

    @Test
    fun checkingLibraryOnlyProbesAndRemovesConfirmedMissingSources() = runTest {
        val repository = repository()
        val missing = repository.importEpub(epub("missing.epub", "Missing."))
        val revoked = repository.importEpub(epub("revoked.epub", "Revoked."))
        val offline = repository.importEpub(epub("offline.epub", "Offline."))
        val calls = sources.openCount
        sources.status[requireNotNull(missing.sourceUri)] = EpubSourceStatus.MISSING
        sources.grants.remove(revoked.sourceUri)
        sources.status[requireNotNull(offline.sourceUri)] = EpubSourceStatus.UNAVAILABLE

        repository.refreshSources()

        assertEquals(calls, sources.openCount)
        assertEquals(listOf(offline), repository.books.value)
        assertNull(repository.coverFileFor(missing))
        assertNull(repository.coverFileFor(revoked))
        assertEquals(setOf(offline.sourceUri), sources.persistedReads())
    }

    @Test
    fun sourceIsRecheckedBeforeOpeningAnExistingActiveCopy() = runTest {
        val repository = repository()
        val book = repository.importEpub(epub("cached.epub", "Cached."))
        val active = repository.openBook(book.id, ReaderSettings()).book
        val cachedFiles = seedReadingCache(active)
        sources.status[requireNotNull(book.sourceUri)] = EpubSourceStatus.UNAVAILABLE
        sources.openOverride = { throw FileNotFoundException("Cloud is temporarily offline") }

        val offline = runCatching { repository.openBook(book.id, ReaderSettings()) }.exceptionOrNull()

        assertTrue(offline is FileNotFoundException)
        assertEquals(active, repository.bookById(active.id))
        assertTrue(cachedFiles.all(File::exists))
        sources.status[requireNotNull(book.sourceUri)] = EpubSourceStatus.MISSING
        val missing = runCatching { repository.openBook(book.id, ReaderSettings()) }.exceptionOrNull()

        assertTrue(missing is BookSourceMissing)
        assertNull(repository.bookById(book.id))
        assertTrue(cachedFiles.none(File::exists))
        assertEquals(BookRoute.Library, initialBookRoute(false, null, null, repository.books.value))
    }

    @Test
    fun startupRemovesInterruptedCopiesAndKeepsActiveAssetsAndThumbnails() = runTest {
        val repository = repository()
        val first = repository.importEpub(epub("first.epub", "First."))
        val active = repository.openBook(first.id, ReaderSettings()).book
        val other = repository.importEpub(epub("second.epub", "Second."))
        val activeFiles = seedReadingCache(active)
        val orphanFiles = seedReadingCache(other.copy(fileName = "${other.id}.epub")) +
            writeFixture("books/${other.id}.incoming") + writeFixture("cache/import-check-orphan/font") +
            writeFixture("books.json.pending")
        sources.grants.add("content://test/orphan")
        val restarted = repository()

        restarted.initialize()

        assertTrue(activeFiles.all(File::exists))
        assertTrue(orphanFiles.none(File::exists))
        assertEquals(setOf(active.coverFileName, other.coverFileName, active.id), assetNames("pictures"))
        assertFalse("content://test/orphan" in sources.persistedReads())
        assertEquals(BookRoute.Reading(active.id), initialBookRoute(false, null, null, restarted.books.value))
    }

    @Test
    fun deletingOneOfTwoBooksWithTheSameUriKeepsTheSharedGrant() = runTest {
        val repository = repository()
        val uri = epub("edited.epub", "Before.")
        val first = repository.importEpub(uri)
        writeEpub(sources.files.getValue(uri), "After.")
        val second = repository.importEpub(uri)

        repository.deleteBook(first.id)
        assertEquals(setOf(uri), sources.persistedReads())
        repository.deleteBook(second.id)
        assertTrue(sources.persistedReads().isEmpty())
    }

    @Test
    fun importAndActivateAllowsImmediateOpenWithoutReopeningDeletedOrCorruptSource() = runTest {
        val epub = temp.newFile("immediate.epub").also { writeEpub(it, "Immediate content.") }
        val uri = sources.register(epub)
        val repository = repository()

        val imported = repository.importAndActivateEpub(uri, ReaderSettings(fontSizeSp = 21f, centerHeadings = true))
        assertEquals("${imported.id}.epub", imported.fileName)
        assertEquals(21f, imported.readerSettings?.fontSizeSp)
        assertEquals(false, imported.readerSettings?.centerHeadings)
        assertTrue(File(temp.root, "books/${imported.id}.epub").isFile)
        assertTrue(repository.readerCoverFileFor(imported)?.isFile == true)

        val opensBefore = sources.openCount
        val opened = repository.openBook(imported.id, ReaderSettings())
        assertEquals(opensBefore + 1, sources.openCount)
        assertEquals(1, opened.content.chapters.size)
    }

    @Test
    fun rapidSettingsUpdatesDoNotOverwriteEachOtherAndKeepCenterHeadingsFalse() = runTest {
        val repository = repository()
        val book = repository.importEpub(epub("settings.epub", "Settings text."))

        val jobs = listOf(
            async(Dispatchers.Default) {
                repository.updateReaderSettings(book.id, ReaderSettings()) {
                    it.copy(fontSizeSp = 24f, centerHeadings = true)
                }
            },
            async(Dispatchers.Default) {
                repository.updateReaderSettings(book.id, ReaderSettings()) {
                    it.copy(lineHeight = 1.9f, showPageCount = false)
                }
            },
        )
        jobs.awaitAll()

        val saved = requireNotNull(repository.bookById(book.id)?.readerSettings)
        assertEquals(24f, saved.fontSizeSp, 0.001f)
        assertEquals(1.9f, saved.lineHeight, 0.001f)
        assertFalse(saved.showPageCount)
        assertFalse(saved.centerHeadings)
    }

    @Test
    fun rapidToggleBookmarkDoesNotCreateDuplicates() = runTest {
        val repository = repository()
        val book = repository.importEpub(epub("bookmarks.epub", "Bookmark text."))
        val pos = BookTextPosition(0, 1, 0, "Bookmark")
        val b1 = Bookmark("b1", 1, 0, "Bookmark", 1L, textPosition = pos)
        val b2 = Bookmark("b2", 1, 0, "Bookmark", 2L, textPosition = pos)

        repository.toggleBookmark(book.id, b1) { existing -> existing.textPosition == pos }
        repository.toggleBookmark(book.id, b2) { existing -> existing.textPosition == pos }

        assertTrue(repository.bookById(book.id)?.bookmarks.orEmpty().isEmpty())

        repository.toggleBookmark(book.id, b1) { existing -> existing.textPosition == pos }
        assertEquals(1, repository.bookById(book.id)?.bookmarks.orEmpty().size)
    }

    private fun epub(fileName: String, text: String): String =
        sources.register(temp.newFile(fileName).also { writeEpub(it, text) })

    private fun seedReadingCache(book: Book): List<File> = listOf(
        File(temp.root, "books/${requireNotNull(book.fileName)}"),
        writeFixture("pictures/${book.id}/fonts/fixture.ttf"),
        writeFixture("pagination/${book.id}.json"),
    )

    private fun writeFixture(path: String): File = File(temp.root, path).apply {
        requireNotNull(parentFile).mkdirs()
        writeText("fixture")
    }

    private fun repository() =
        BookRepository(temp.root, File(temp.root, "cache"), sources) { _, target ->
            target.writeBytes(byteArrayOf(1))
            true
        }

    private fun assertStoredImports(vararg books: Book) {
        assertEquals(books.toList(), decodeStoredBooks(index.readText()))
        assertEquals(books.mapNotNull(Book::fileName).toSet(), assetNames("books"))
        assertEquals(books.mapNotNull(Book::coverFileName).toSet(), assetNames("pictures"))
        assertEquals(emptySet<String>(), assetNames("cache"))
    }

    private fun assetNames(directory: String): Set<String> =
        File(temp.root, directory).list().orEmpty().toSet()

    private fun book(id: String, fileName: String? = null, coverName: String = "$id.cover") =
        Book(
            id, id, format = BookFormat.EPUB, fileName = fileName, sourceUri = "content://test/$id",
            coverFileName = coverName, addedAtMillis = 1L,
            lastOpenedAtMillis = if (fileName == null) null else 1L,
        )

    private fun saveIndex(vararg books: Book) {
        index.writeText(bookRepositoryJson.encodeToString(books.toList()))
    }

    private fun seedAssets(book: Book): List<File> = buildList {
        book.fileName?.let {
            add(File(temp.root, "books/$it"))
            add(File(temp.root, "pictures/${book.id}/fonts/font.ttf"))
            add(File(temp.root, "pagination/${book.id}.json"))
        }
        book.coverFileName?.let { add(File(temp.root, "pictures/$it")) }
    }.onEach { file ->
        requireNotNull(file.parentFile).mkdirs()
        file.writeText("sample asset")
    }

        private fun pendingDirectory(book: Book): File {
        val name = Base64.getUrlEncoder().withoutPadding().encodeToString(book.id.toByteArray())
        return File(temp.root, "pending-book-deletions/$name").apply { mkdirs() }
    }

    private fun writeEpub(file: File, chapterText: String = "Text suitable for reading.") {
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, text) in mapOf(
                "mimetype" to "application/epub+zip",
                "META-INF/container.xml" to """
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">
                      <rootfiles><rootfile full-path="content.opf" media-type="application/oebps-package+xml"/></rootfiles>
                    </container>
                """.trimIndent(),
                "content.opf" to """
                    <package xmlns="http://www.idpf.org/2007/opf" xmlns:dc="http://purl.org/dc/elements/1.1/" version="3.0">
                      <metadata><dc:title>A test book</dc:title><dc:creator>Sample Author</dc:creator></metadata>
                      <manifest>
                        <item id="chapter" href="chapter.xhtml" media-type="application/xhtml+xml"/>
                        <item id="cover" href="cover.png" media-type="image/png" properties="cover-image"/>
                      </manifest>
                      <spine><itemref idref="chapter"/></spine>
                    </package>
                """.trimIndent(),
                "chapter.xhtml" to """
                    <html xmlns="http://www.w3.org/1999/xhtml"><body>
                      <h1>Chapter</h1><p>$chapterText</p>
                    </body></html>
                """.trimIndent(),
            )) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("cover.png"))
            zip.write(Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aTr0AAAAASUVORK5CYII="))
            zip.closeEntry()
        }
    }
}

private class FakeEpubSources : EpubSources {
    val files = mutableMapOf<String, File>()
    val grants = mutableSetOf<String>()
    val status = mutableMapOf<String, EpubSourceStatus>()
    var openOverride: (() -> InputStream)? = null
    var openCount = 0
        private set

    fun uriFor(file: File) = "content://test/${file.name}"

    fun register(file: File): String = uriFor(file).also { files[it] = file }

    override fun persistedReads(): Set<String> = grants.toSet()

    override fun persistRead(sourceUri: String) {
        grants += sourceUri
    }

    override fun releaseRead(sourceUri: String) {
        grants -= sourceUri
    }

    override fun probe(sourceUri: String): EpubSourceStatus = status[sourceUri] ?: EpubSourceStatus.AVAILABLE

    override fun open(sourceUri: String): InputStream {
        openCount++
        return openOverride?.invoke() ?: files.getValue(sourceUri).inputStream()
    }
}
