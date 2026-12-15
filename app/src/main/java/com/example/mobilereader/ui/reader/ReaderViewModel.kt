package com.example.mobilereader.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mobilereader.MobileReaderApp
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.BookRepository
import com.example.mobilereader.data.BookSourceMissing
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.SettingsRepository
import com.example.mobilereader.data.TranslationSettings
import com.example.mobilereader.data.translation.ContextualTranslationGateway
import com.example.mobilereader.data.translation.ContextualTranslationException
import com.example.mobilereader.data.translation.ContextualTranslationProblem
import com.example.mobilereader.data.translation.ContextualTranslationRequest
import com.example.mobilereader.data.translation.ContextualTranslationResult
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookContent
import com.example.mobilereader.data.model.Bookmark
import com.example.mobilereader.data.model.BookNavigationTarget
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.LinkedDocumentTarget
import com.example.mobilereader.data.model.NoteDocument
import com.example.mobilereader.data.model.PageProgression
import com.example.mobilereader.data.model.previewText
import com.example.mobilereader.data.model.Quote
import com.example.mobilereader.data.model.ReadingProgress
import com.example.mobilereader.data.model.withFootnoteRefStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.example.mobilereader.ui.reader.selection.BookSelection
import java.io.File
import java.util.UUID


class ReaderItem(
    val chapterIndex: Int,
    val element: ContentElement,
)


class ReaderLinkedDocument(
    val id: String,
    val title: String?,
    val items: List<ReaderItem>,
)


sealed interface ReaderNavigationTarget {
    data class ReadingOrder(
        val flatItemIndex: Int,
        val chapterIndex: Int,
    ) : ReaderNavigationTarget

    data class Linked(val target: LinkedDocumentTarget) : ReaderNavigationTarget
}

class ReaderNavigationEntry(
    val title: String?,
    val depth: Int,
    val target: ReaderNavigationTarget,
)

sealed interface ReaderState {
    data object Loading : ReaderState
    data object Error : ReaderState
    data object Missing : ReaderState

    class Ready(
        val book: Book,
        val items: List<ReaderItem>,

        val chapterStarts: List<Int>,
        val chapterTitles: List<String?>,

        val chapterDepths: List<Int>,

        val notes: Map<String, NoteDocument>,

        val linkTargets: Map<String, Int> = emptyMap(),

        val linkedDocuments: Map<String, ReaderLinkedDocument> = emptyMap(),

        val linkedDocumentTargets: Map<String, LinkedDocumentTarget> = emptyMap(),

        val navigation: List<ReaderNavigationEntry> = emptyList(),

        val bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily> = emptyMap(),

        val embeddedFontSignature: String = embeddedFontSignature(emptyList()),

        val language: String? = null,

        val pageProgression: PageProgression = PageProgression.LTR,
    ) : ReaderState {
        fun chapterAt(flatIndex: Int): Int =
            chapterStarts.indexOfLast { it <= flatIndex }.coerceAtLeast(0)
    }
}

sealed interface ContextualTranslationState {
    data object Idle : ContextualTranslationState
    data class Loading(val selectedText: String) : ContextualTranslationState
    data class Success(
        val selectedText: String,
        val result: ContextualTranslationResult,
    ) : ContextualTranslationState
    data class Failure(
        val selectedText: String,
        val problem: ContextualTranslationProblem,
        val statusCode: Int? = null,
    ) : ContextualTranslationState
}

class ReaderViewModel internal constructor(
    private val repository: BookRepository,
    private val settingsRepository: SettingsRepository,
    private val bookId: String,
    private val translationGateway: ContextualTranslationGateway,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    elapsedRealtime: () -> Long = android.os.SystemClock::elapsedRealtime,
) : ViewModel() {

    constructor(
        repository: BookRepository,
        settingsRepository: SettingsRepository,
        bookId: String,
        translationGateway: ContextualTranslationGateway,
    ) : this(
        repository = repository,
        settingsRepository = settingsRepository,
        bookId = bookId,
        translationGateway = translationGateway,
        mainDispatcher = Dispatchers.Main.immediate,
        defaultDispatcher = Dispatchers.Default,
        ioDispatcher = Dispatchers.IO,
        elapsedRealtime = android.os.SystemClock::elapsedRealtime,
    )

    val book: StateFlow<Book?> = repository.books
        .map { books -> books.firstOrNull { it.id == bookId } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.bookById(bookId))

    private val _settings = MutableStateFlow(
        (repository.bookById(bookId)?.readerSettings ?: ReaderSettings()).copy(centerHeadings = false),
    )
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()
    private val settingsUpdateLock = Mutex()

    val appSettings: StateFlow<AppSettings> = settingsRepository.appSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val translationSettings: StateFlow<TranslationSettings> = settingsRepository.translationSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, TranslationSettings())

    val readerTutorialPending: StateFlow<Boolean?> = settingsRepository.readerTutorialPending
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val mutableTranslationState = MutableStateFlow<ContextualTranslationState>(
        ContextualTranslationState.Idle,
    )
    val translationState: StateFlow<ContextualTranslationState> = mutableTranslationState.asStateFlow()
    private var translationJob: Job? = null

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state = _state.asStateFlow()


    class PaginationHolder(
        val key: String,
        val pages: List<BookPage>,
        val settings: ReaderSettings,
        val partial: Boolean = false,
    )

    private val _pagination = MutableStateFlow<PaginationHolder?>(null)
    val pagination = _pagination.asStateFlow()
    private var paginationJob: Job? = null
    private var paginationKeyInFlight: String? = null
    private var paginationToken = 0L


    var currentFlatIndex: Int = 0
        private set


    var currentCharOffset: Int = 0
        private set

    private val navigationSession = ReaderNavigationSession(
        viewModelScope, elapsedRealtime,
    )
    private var returnTimeoutMillis = ReaderNavigationSession.DEFAULT_TIMEOUT_MILLIS
    private var expirePageReturns = AppSettings().autoHideReturnButton

    val navigationReturnLocation = navigationSession.returnLocation

    fun rememberNavigationOrigin(location: ReaderReturnLocation, expires: Boolean = false) {
        navigationSession.remember(location, expires)
    }

    fun takeNavigationOrigin(): ReaderReturnLocation? = navigationSession.take()

    fun clearNavigationHistory() = navigationSession.clear()

    fun setReturnTimeoutMillis(timeoutMillis: Long) {
        returnTimeoutMillis = timeoutMillis
        navigationSession.configureExpiry(returnTimeoutMillis.takeIf { expirePageReturns })
    }


    fun observeVisiblePosition(flatIndex: Int, charOffset: Int = 0) {
        currentFlatIndex = flatIndex
        currentCharOffset = charOffset
    }


    fun ensurePagination(
        key: String,
        settings: ReaderSettings,
        items: List<ReaderItem>,
        quick: (suspend () -> List<BookPage>)? = null,
        full: suspend () -> List<BookPage>,
    ) {
        if (paginationKeyInFlight == key && paginationJob?.isActive == true) return

        paginationJob?.cancel()
        paginationKeyInFlight = null
        if (_pagination.value?.key == key && _pagination.value?.partial == false) return
        val token = ++paginationToken
        paginationKeyInFlight = key
        paginationJob = viewModelScope.launch(defaultDispatcher) {
            try {
                val cacheFile = repository.paginationFileFor(bookId)
                val (signature, cached) = withContext(ioDispatcher) {
                    val computedSignature = PaginationCache.contentSignature(items)
                    computedSignature to PaginationCache.load(cacheFile, key, items, computedSignature)
                }
                ensureActive()
                if (!cached.isNullOrEmpty()) {
                    withContext(mainDispatcher) {
                        if (paginationToken == token) {
                            _pagination.value = PaginationHolder(key, cached, settings)
                            paginationKeyInFlight = null
                        }
                    }
                    return@launch
                }
                if (quick != null && _pagination.value?.key != key) {
                    val quickPages = quick()
                    ensureActive()
                    if (quickPages.isNotEmpty()) {
                        withContext(mainDispatcher) {
                            if (paginationToken == token) {
                                _pagination.value = PaginationHolder(key, quickPages, settings, partial = true)
                            }
                        }
                    }
                }
                val pages = full()
                ensureActive()
                val published = withContext(mainDispatcher) {
                    if (paginationToken == token) {
                        _pagination.value = PaginationHolder(key, pages, settings)
                        paginationKeyInFlight = null
                        true
                    } else {
                        false
                    }
                }
                if (published) {
                    repository.writeActivePagination(bookId) {
                        PaginationCache.save(it, key, items, pages, signature)
                    }
                }
            } catch (problem: CancellationException) {
                throw problem
            } catch (_: Exception) {
                // Leave paginationKeyInFlight cleared in finally so retry with the same key can run.
            } finally {
                withContext(NonCancellable + mainDispatcher) {
                    if (paginationToken == token && paginationKeyInFlight == key) {
                        paginationKeyInFlight = null
                    }
                }
            }
        }
    }


    private val _searchResults = MutableStateFlow<SearchResults?>(null)
    val searchResults = _searchResults.asStateFlow()
    private var searchJob: Job? = null
    private var saveProgressJob: Job? = null


    fun search(rawQuery: String) {
        val query = rawQuery.trim()
        searchJob?.cancel()
        val ready = _state.value as? ReaderState.Ready
        if (ready == null || query.length < 2) {
            _searchResults.value = null
            return
        }
        if (_searchResults.value?.query == query) return
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            val results = searchBook(ready.items, query)
            withContext(Dispatchers.Main.immediate) { _searchResults.value = results }
        }
    }

    suspend fun load() {
        _state.value = ReaderState.Loading
        clearNavigationHistory()
        try {
            saveProgressJob?.join()
            val globalSettings = settingsRepository.settings.first()
            val initialAppSettings = settingsRepository.appSettings.first()
            val (book, content) = repository.openBook(bookId, globalSettings)
            val (loadedFonts, fontSignature) = withContext(ioDispatcher) {
                loadBookFonts(content) to embeddedFontSignature(content.fonts)
            }
            val next = withContext(defaultDispatcher) {
                buildReady(book, content, loadedFonts, fontSignature)
            }
            val restored = (next as? ReaderState.Ready)?.resolvePosition(book.progress.textPosition)
            currentFlatIndex = restored?.itemIndex ?: 0
            currentCharOffset = restored?.charOffset ?: 0
            _settings.value = (book.readerSettings ?: globalSettings)
                .copy(centerHeadings = initialAppSettings.centerHeadings)
            _state.value = next
        } catch (problem: CancellationException) {
            throw problem
        } catch (_: BookSourceMissing) {
            _state.value = ReaderState.Missing
        } catch (_: Exception) {
            _state.value = ReaderState.Error
        }
    }

    fun closeReader() {
        paginationToken++
        paginationJob?.cancel()
        paginationKeyInFlight = null
        _pagination.value = null
        searchJob?.cancel()
        _searchResults.value = null
        clearContextualTranslation()
        clearNavigationHistory()
        _state.value = ReaderState.Loading
    }

    private fun buildReady(
        book: Book,
        content: BookContent,
        loadedFonts: Map<String, androidx.compose.ui.text.font.FontFamily>,
        fontSignature: String,
    ): ReaderState {


        if (!content.hasSequentialContent()) return ReaderState.Error

        val items = mutableListOf<ReaderItem>()


        repository.readerCoverFileFor(book)?.let { cover: File ->
            items += ReaderItem(0, ContentElement.Image(cover.absolutePath))
        }

        val chapterStarts = mutableListOf<Int>()
        val chapterTitles = mutableListOf<String?>()
        val chapterDepths = mutableListOf<Int>()
        fun adjustedText(text: androidx.compose.ui.text.AnnotatedString) =
            text.withFootnoteRefStyle()
        fun adjusted(element: ContentElement): ContentElement = when (element) {
            is ContentElement.Paragraph -> element.copy(text = adjustedText(element.text))
            is ContentElement.Heading -> element.copy(
                styledText = adjustedText(element.styledText),
            )
            is ContentElement.Table -> element.copy(
                rows = element.rows.map { row ->
                    com.example.mobilereader.data.model.TableRow(
                        cells = row.cells.map { cell ->
                            com.example.mobilereader.data.model.TableCell(
                                text = adjustedText(cell.text),
                                colSpan = cell.colSpan,
                                rowSpan = cell.rowSpan,
                                align = cell.align,
                                header = cell.header,
                                block = cell.block,
                            )
                        },
                        isHeader = row.isHeader,
                    )
                },
            )
            else -> element
        }
        content.chapters.forEachIndexed { index, chapter ->
            chapterStarts += items.size
            chapterTitles += chapter.title
            chapterDepths += chapter.depth
            val adjustedElements = chapter.elements.map(::adjusted)
            items += chapterReaderItems(index, adjustedElements)
        }

        val linkedDocuments = content.linkedDocuments.mapValues { (_, document) ->
            val adjustedElements = document.elements.map(::adjusted)
            ReaderLinkedDocument(
                id = document.id,
                title = document.title,
                items = chapterReaderItems(0, adjustedElements),
            )
        }
        val navigation = content.navigation.mapNotNull { entry ->
            val target = when (val source = entry.target) {
                is BookNavigationTarget.ReadingOrder -> {
                    val start = chapterStarts.getOrNull(source.chapterIndex)
                        ?: return@mapNotNull null
                    ReaderNavigationTarget.ReadingOrder(
                        flatItemIndex = (start + source.elementIndex)
                            .coerceIn(0, items.lastIndex.coerceAtLeast(0)),
                        chapterIndex = source.chapterIndex,
                    )
                }

                is BookNavigationTarget.Linked -> {
                    val document = linkedDocuments[source.documentId]
                        ?: return@mapNotNull null
                    if (source.elementIndex !in document.items.indices) return@mapNotNull null
                    ReaderNavigationTarget.Linked(
                        LinkedDocumentTarget(source.documentId, source.elementIndex),
                    )
                }
            }
            ReaderNavigationEntry(entry.title, entry.depth, target)
        }.ifEmpty {


            chapterTitles.mapIndexed { index, title ->
                ReaderNavigationEntry(
                    title = title,
                    depth = chapterDepths[index],
                    target = ReaderNavigationTarget.ReadingOrder(
                        flatItemIndex = chapterStarts[index],
                        chapterIndex = index,
                    ),
                )
            }
        }

        if (items.isEmpty()) {
            return ReaderState.Error
        } else {
            return ReaderState.Ready(
                book = book,
                items = items,
                chapterStarts = chapterStarts,
                chapterTitles = chapterTitles,
                chapterDepths = chapterDepths,
                notes = content.notes.mapValues { (_, note) ->
                    NoteDocument(
                        elements = note.elements.map(::adjusted),
                    )
                },

                linkTargets = content.linkTargets.mapNotNull { (key, target) ->
                    val (chapter, element) = target
                    chapterStarts.getOrNull(chapter)?.let { start ->
                        key to (start + element).coerceIn(0, items.lastIndex.coerceAtLeast(0))
                    }
                }.toMap(),
                linkedDocuments = linkedDocuments,
                linkedDocumentTargets = content.linkedDocumentTargets.filterValues { target ->
                    val document = linkedDocuments[target.documentId]
                    document != null && target.elementIndex in document.items.indices
                },
                navigation = navigation,
                bookFonts = loadedFonts,
                embeddedFontSignature = fontSignature,
                language = content.language,
                pageProgression = ReaderProgression.resolve(
                    content.pageProgression,
                    content.language,
                ),
            )
        }
    }


    private fun loadBookFonts(
        content: BookContent,
    ): Map<String, androidx.compose.ui.text.font.FontFamily> =
        content.fonts
            .filter { File(it.path).exists() }
            .groupBy { it.family }
            .mapNotNull { (family, faces) ->
                runCatching {
                    family to androidx.compose.ui.text.font.FontFamily(
                        faces.map { face ->
                            androidx.compose.ui.text.font.Font(
                                file = File(face.path),
                                weight = if (face.bold) {
                                    androidx.compose.ui.text.font.FontWeight.Bold
                                } else {
                                    androidx.compose.ui.text.font.FontWeight.Normal
                                },
                                style = if (face.italic) {
                                    androidx.compose.ui.text.font.FontStyle.Italic
                                } else {
                                    androidx.compose.ui.text.font.FontStyle.Normal
                                },
                            )
                        },
                    )
                }.getOrNull()
            }
            .toMap()

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch {
            settingsUpdateLock.withLock {
                val fallback = settingsRepository.settings.first()
                val updated = repository.updateReaderSettings(bookId, fallback, transform)
                settingsRepository.update { current ->
                    transform(current.copy(centerHeadings = false)).copy(centerHeadings = false)
                }
                _settings.value = updated.copy(centerHeadings = appSettings.value.centerHeadings)
            }
        }
    }

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.updateApp(transform) }
    }

    fun updateTranslationSettings(transform: (TranslationSettings) -> TranslationSettings) {
        viewModelScope.launch { settingsRepository.updateTranslationSettings(transform) }
    }

    fun completeReaderTutorial() {
        viewModelScope.launch { settingsRepository.setReaderTutorialPending(false) }
    }

    fun requestContextualTranslation(selection: BookSelection) {
        translationJob?.cancel()
        val ready = state.value as? ReaderState.Ready ?: return
        val currentSettings = translationSettings.value
        val pages = pagination.value?.takeIf { holder -> !holder.partial }?.pages
        val context = try {
            ContextualTranslationContextBuilder.build(
                items = ready.items,
                selection = selection,
                contextPageCount = currentSettings.contextPageCount,
                pages = pages,
            )
        } catch (error: ContextualTranslationException) {
            mutableTranslationState.value = ContextualTranslationState.Failure(
                selectedText = "",
                problem = error.problem,
            )
            return
        }
        mutableTranslationState.value = ContextualTranslationState.Loading(context.selectedText)
        translationJob = viewModelScope.launch {
            mutableTranslationState.value = try {
                val result = translationGateway.translate(
                    request = ContextualTranslationRequest(
                        selectedText = context.selectedText,
                        surroundingParagraph = context.surroundingParagraph,
                        context = context.context,
                        sourceLanguage = ready.language,
                        targetLanguage = "ru",
                        instruction = currentSettings.instruction,
                    ),
                    serverAddress = currentSettings.serverAddress,
                )
                ContextualTranslationState.Success(context.selectedText, result)
            } catch (error: CancellationException) {
                throw error
            } catch (error: ContextualTranslationException) {
                ContextualTranslationState.Failure(
                    selectedText = context.selectedText,
                    problem = error.problem,
                    statusCode = error.statusCode,
                )
            } catch (error: Exception) {
                ContextualTranslationState.Failure(
                    selectedText = context.selectedText,
                    problem = ContextualTranslationProblem.NETWORK,
                )
            }
        }
    }

    fun clearContextualTranslation() {
        translationJob?.cancel()
        mutableTranslationState.value = ContextualTranslationState.Idle
    }

    fun saveProgress(firstVisibleIndex: Int, charOffset: Int = 0) {
        val ready = _state.value as? ReaderState.Ready ?: return
        val position = ready.savedPosition(firstVisibleIndex, charOffset) ?: return
        observeVisiblePosition(firstVisibleIndex, charOffset)
        val fullPages = _pagination.value?.takeIf { holder -> !holder.partial }?.pages
        val currentPage = fullPages?.let { pages ->
            ReaderNavigationPolicy.pageIndexForLocation(
                pages,
                ReaderReturnLocation.Main(firstVisibleIndex, charOffset),
            )
        }
        val fraction = when {
            currentPage != null && fullPages.size > 1 ->
                currentPage.toFloat() / (fullPages.size - 1)
            currentPage != null && fullPages.size == 1 ->
                1f
            else ->
                (book.value ?: ready.book).progress.fraction
        }
        val chapter = ready.chapterAt(firstVisibleIndex)
        val pageCounts = pageCountsFor(ready, chapter, firstVisibleIndex, charOffset)
        val progress = ReadingProgress(
            chapterIndex = chapter,
            elementIndex = firstVisibleIndex,
            fraction = fraction,
            pagesLeftInChapter = pageCounts.first,
            totalPages = pageCounts.second,
            textPosition = position,
        )
        val previousSave = saveProgressJob
        saveProgressJob = viewModelScope.launch {
            previousSave?.join()
            repository.saveProgress(bookId, progress)
        }
    }


    private fun pageCountsFor(
        ready: ReaderState.Ready,
        chapter: Int,
        firstVisibleIndex: Int,
        charOffset: Int,
    ): Pair<Int, Int> {
        val holder = _pagination.value ?: return -1 to 0
        if (holder.partial) return -1 to 0
        val pages = holder.pages
        if (pages.isEmpty()) return -1 to 0

        val currentPage = ReaderNavigationPolicy.pageIndexForLocation(
            pages,
            ReaderReturnLocation.Main(firstVisibleIndex, charOffset),
        ) ?: return -1 to 0
        val chapterEnd = ready.chapterStarts.getOrNull(chapter + 1) ?: ready.items.size
        val lastPageOfChapter = ReaderNavigationPolicy.pageIndexForLocation(
            pages,
            ReaderReturnLocation.Main(chapterEnd - 1, Int.MAX_VALUE),
        ) ?: return -1 to 0

        return (lastPageOfChapter - currentPage).coerceAtLeast(0) to pages.size
    }


    fun markFinished() {
        viewModelScope.launch { repository.markFinished(bookId) }
    }


    fun addReadingTime(seconds: Long) {
        if (seconds < 1 || seconds > 24 * 60 * 60) return
        viewModelScope.launch {
            repository.addReadingSeconds(bookId, seconds)
        }
    }


    val bookmarkWindow = 4

    fun bookmarkNear(flatIndex: Int): Bookmark? =
        (state.value as? ReaderState.Ready)?.let { ready ->
            book.value?.bookmarks?.firstOrNull { bookmark ->
                ready.bookmarkAnchor(bookmark)?.itemIndex in flatIndex..(flatIndex + bookmarkWindow)
            }
        }


    fun toggleBookmarkAt(flatIndex: Int) {
        val ready = _state.value as? ReaderState.Ready ?: return
        val charOffset = currentCharOffset.takeIf { currentFlatIndex == flatIndex } ?: 0
        val position = ready.savedPosition(flatIndex, charOffset) ?: return
        val candidate = Bookmark(
            id = UUID.randomUUID().toString(),
            flatIndex = flatIndex,
            chapterIndex = ready.chapterAt(flatIndex),
            preview = previewAt(ready, flatIndex),
            createdAtMillis = System.currentTimeMillis(),
            textPosition = position,
        )
        viewModelScope.launch {
            repository.toggleBookmark(bookId, candidate) { bookmark ->
                ready.bookmarkAnchor(bookmark)?.itemIndex in flatIndex..(flatIndex + bookmarkWindow)
            }
        }
    }

    fun removeBookmark(bookmarkId: String) {
        viewModelScope.launch { repository.removeBookmark(bookId, bookmarkId) }
    }

    fun addQuote(text: String, chapterIndex: Int, range: BookSelection) {
        val ready = _state.value as? ReaderState.Ready ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val startPosition = ready.savedPosition(range.start.itemIndex, range.start.charOffset) ?: return
        val endPosition = ready.savedPosition(range.end.itemIndex, range.end.charOffset) ?: return
        if (com.example.mobilereader.ui.reader.selection.SelectionText.extract(
                range, ready.items.size,
            ) { ready.items[it].element } != trimmed
        ) return
        viewModelScope.launch {
            repository.addQuote(
                bookId,
                Quote(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    chapterIndex = chapterIndex,
                    createdAtMillis = System.currentTimeMillis(),
                    startItem = range.start.itemIndex,
                    startChar = range.start.charOffset,
                    endItem = range.end.itemIndex,
                    endChar = range.end.charOffset,
                    startPosition = startPosition,
                    endPosition = endPosition,
                ),
            )
        }
    }

    fun removeQuote(quoteId: String) {
        viewModelScope.launch { repository.removeQuote(bookId, quoteId) }
    }

    private fun previewAt(ready: ReaderState.Ready, flatIndex: Int): String {
        for (i in flatIndex until ready.items.size) {
            ready.items[i].element.previewText()?.let { return it }
        }
        return ""
    }


    init {
        viewModelScope.launch {
            combine(
                settingsRepository.settings,
                book,
                settingsRepository.appSettings,
            ) { global, current, app ->
                (current?.readerSettings ?: global).copy(
                    centerHeadings = app.centerHeadings,
                )
            }.distinctUntilChanged().collect { resolved ->
                _settings.value = resolved
            }
        }
        viewModelScope.launch {
            settingsRepository.appSettings.map { it.autoHideReturnButton }.distinctUntilChanged()
                .collect { enabled ->
                    expirePageReturns = enabled
                    navigationSession.configureExpiry(returnTimeoutMillis.takeIf { enabled })
                }
        }

    }

    companion object {
        fun factory(bookId: String) = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MobileReaderApp
                ReaderViewModel(
                    repository = app.bookRepository,
                    settingsRepository = app.settingsRepository,
                    bookId = bookId,
                    translationGateway = ContextualTranslationGateway(
                        allowUnencryptedConnection = app.applicationInfo.flags and
                            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0,
                    ),
                )
            }
        }
    }
}

internal fun chapterReaderItems(
    chapterIndex: Int,
    elements: List<ContentElement>,
): List<ReaderItem> = elements.map { element -> ReaderItem(chapterIndex, element) }


internal fun BookContent.hasSequentialContent(): Boolean =
    chapters.any { it.elements.isNotEmpty() }
