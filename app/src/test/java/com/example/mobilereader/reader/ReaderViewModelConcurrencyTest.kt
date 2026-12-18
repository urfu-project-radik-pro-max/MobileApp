package com.example.mobilereader.reader

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mobilereader.data.BookRepository
import com.example.mobilereader.data.EpubSourceStatus
import com.example.mobilereader.data.EpubSources
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.SettingsRepository
import com.example.mobilereader.data.translation.ContextualTranslationGateway
import com.example.mobilereader.ui.reader.BookPage
import com.example.mobilereader.ui.reader.PagePart
import com.example.mobilereader.ui.reader.ReaderState
import com.example.mobilereader.ui.reader.ReaderViewModel
import java.io.File
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelConcurrencyTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val mainExecutor = Executors.newSingleThreadExecutor()
    private val mainDispatcher = mainExecutor.asCoroutineDispatcher()
    private val viewModelStores = mutableListOf<ViewModelStore>()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        Dispatchers.resetMain()
        mainExecutor.shutdownNow()
    }

    @Test
    fun `failed and cancelled pagination jobs release in-flight key and allow retry`() = runBlocking {
        val fixture = createLoadedViewModel()
        val viewModel = fixture.viewModel
        val ready = viewModel.state.value as ReaderState.Ready
        val attempts = AtomicInteger(0)
        val firstFailureSettled = CompletableDeferred<Unit>()

        viewModel.ensurePagination("key-retry", ReaderSettings(), ready.items) {
            if (attempts.incrementAndGet() == 1) {
                firstFailureSettled.complete(Unit)
                throw IllegalStateException("simulated failure")
            }
            listOf(BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0))
        }
        firstFailureSettled.await()
        delay(80)

        viewModel.ensurePagination("key-retry", ReaderSettings(), ready.items) {
            attempts.incrementAndGet()
            listOf(BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0))
        }

        awaitCondition { viewModel.pagination.value?.key == "key-retry" && viewModel.pagination.value?.partial == false }
        assertEquals(2, attempts.get())

        val cancelledStarted = CompletableDeferred<Unit>()
        val neverFinish = CompletableDeferred<Unit>()
        viewModel.ensurePagination("key-cancel", ReaderSettings(), ready.items) {
            cancelledStarted.complete(Unit)
            neverFinish.await()
            emptyList()
        }
        cancelledStarted.await()
        viewModel.closeReader()
        delay(50)

        val retried = CompletableDeferred<Unit>()
        viewModel.ensurePagination("key-cancel", ReaderSettings(), ready.items) {
            retried.complete(Unit)
            listOf(BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0))
        }
        retried.await()
        awaitCondition { viewModel.pagination.value?.key == "key-cancel" }
    }

    @Test
    fun `stale pagination job cannot publish old pages or clear newer job state`() = runBlocking {
        val fixture = createLoadedViewModel()
        val viewModel = fixture.viewModel
        val ready = viewModel.state.value as ReaderState.Ready

        val oldStarted = CompletableDeferred<Unit>()
        val allowOldToFinish = CompletableDeferred<Unit>()
        val newStarted = CompletableDeferred<Unit>()
        val allowNewToFinish = CompletableDeferred<Unit>()

        val oldPages = listOf(BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0))
        val newPages = listOf(
            BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0),
            BookPage(listOf(PagePart(0, ready.items[0].element)), firstItemIndex = 0, firstCharOffset = 5),
        )

        viewModel.ensurePagination("key-old", ReaderSettings(), ready.items) {
            oldStarted.complete(Unit)
            withContext(NonCancellable) {
                allowOldToFinish.await()
            }
            oldPages
        }
        oldStarted.await()

        viewModel.ensurePagination("key-new", ReaderSettings(), ready.items) {
            newStarted.complete(Unit)
            allowNewToFinish.await()
            newPages
        }
        newStarted.await()
        allowOldToFinish.complete(Unit)
        delay(50)

        // Old job must not have published key-old over the newer in-flight job.
        assertTrue(viewModel.pagination.value == null)

        allowNewToFinish.complete(Unit)
        awaitCondition { viewModel.pagination.value?.key == "key-new" && viewModel.pagination.value?.partial == false }
        assertEquals(2, viewModel.pagination.value?.pages?.size)
    }

    @Test
    fun `rapid settings updates serialize cleanly and preserve centerHeadings ownership`() = runBlocking {
        val fixture = createLoadedViewModel()
        val viewModel = fixture.viewModel

        viewModel.updateAppSettings { it.copy(centerHeadings = true) }
        awaitCondition { viewModel.appSettings.value.centerHeadings }

        viewModel.updateSettings { it.copy(fontSizeSp = 25f) }
        viewModel.updateSettings { it.copy(lineHeight = 1.95f) }

        awaitCondition {
            val s = viewModel.settings.value
            s.fontSizeSp == 25f && s.lineHeight == 1.95f
        }
        assertTrue(viewModel.settings.value.centerHeadings)
        assertFalse(requireNotNull(fixture.repository.bookById(fixture.bookId)?.readerSettings).centerHeadings)
    }

    @Test
    fun `rapid bookmark toggles do not create duplicate bookmarks`() = runBlocking {
        val fixture = createLoadedViewModel()
        val viewModel = fixture.viewModel

        viewModel.toggleBookmarkAt(0)
        viewModel.toggleBookmarkAt(0)
        delay(100)
        assertEquals(0, fixture.repository.bookById(fixture.bookId)?.bookmarks.orEmpty().size)

        viewModel.toggleBookmarkAt(0)
        awaitCondition { fixture.repository.bookById(fixture.bookId)?.bookmarks?.size == 1 }
        assertEquals(0, fixture.repository.bookById(fixture.bookId)?.bookmarks?.firstOrNull()?.flatIndex)
    }

    private data class LoadedFixture(
        val bookId: String,
        val repository: BookRepository,
        val viewModel: ReaderViewModel,
    )

    private suspend fun createLoadedViewModel(): LoadedFixture {
        val epubFile = temp.newFile("vm-test-${System.nanoTime()}.epub").also(::writeEpub)
        val sources = InMemoryEpubSources().apply { register(epubFile) }
        val repository = BookRepository(
            filesDirectory = temp.root,
            cacheDirectory = temp.newFolder("cache-${System.nanoTime()}"),
            sources = sources,
            writeThumbnail = { _, target ->
                target.writeBytes(byteArrayOf(1))
                true
            },
        )
        val settingsRepository = SettingsRepository(InMemoryPreferencesDataStore()) { _, _ -> }
        val book = repository.importEpub(sources.uriFor(epubFile))
        val store = ViewModelStore().also { viewModelStores += it }
        val factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    repository = repository,
                    settingsRepository = settingsRepository,
                    bookId = book.id,
                    translationGateway = ContextualTranslationGateway(allowUnencryptedConnection = false),
                    mainDispatcher = mainDispatcher,
                    defaultDispatcher = Dispatchers.Default,
                    ioDispatcher = Dispatchers.IO,
                    elapsedRealtime = { 0L },
                )
            }
        }
        val viewModel = ViewModelProvider(store, factory)[ReaderViewModel::class.java]
        viewModel.load()
        assertTrue(viewModel.state.value is ReaderState.Ready)
        return LoadedFixture(book.id, repository, viewModel)
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val lock = Mutex()
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            lock.withLock {
                val updated = transform(state.value)
                state.value = updated
                updated
            }
    }

    private suspend fun awaitCondition(predicate: () -> Boolean) {
        withTimeout(5_000) {
            while (!predicate()) {
                delay(15)
            }
        }
    }

    private fun writeEpub(file: File) {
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
                      <metadata><dc:title>VM Book</dc:title><dc:creator>Author</dc:creator></metadata>
                      <manifest>
                        <item id="chapter" href="chapter.xhtml" media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine><itemref idref="chapter"/></spine>
                    </package>
                """.trimIndent(),
                "chapter.xhtml" to """
                    <html xmlns="http://www.w3.org/1999/xhtml"><body>
                      <h1>Chapter One</h1><p>Readable paragraph for testing concurrency.</p>
                    </body></html>
                """.trimIndent(),
            )) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }

    private class InMemoryEpubSources : EpubSources {
        private val files = mutableMapOf<String, File>()
        private val grants = mutableSetOf<String>()

        fun uriFor(file: File) = "content://test/${file.name}"

        fun register(file: File): String = uriFor(file).also { files[it] = file }

        override fun persistedReads(): Set<String> = grants.toSet()

        override fun persistRead(sourceUri: String) {
            grants += sourceUri
        }

        override fun releaseRead(sourceUri: String) {
            grants -= sourceUri
        }

        override fun probe(sourceUri: String): EpubSourceStatus = EpubSourceStatus.AVAILABLE

        override fun open(sourceUri: String): InputStream = files.getValue(sourceUri).inputStream()
    }
}
