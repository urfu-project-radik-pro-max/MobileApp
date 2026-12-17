package com.example.mobilereader.ui.reader

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.magnifier
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mobilereader.MainActivity
import com.example.mobilereader.R
import com.example.mobilereader.VolumeKeyPhase
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.TranslationSettings
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.LinkedDocumentTarget
import com.example.mobilereader.data.model.NoteDocument
import com.example.mobilereader.ui.reader.selection.BookSelection
import com.example.mobilereader.ui.reader.selection.SelectionAutoAdvanceEffect
import com.example.mobilereader.ui.reader.selection.SelectionController
import com.example.mobilereader.ui.reader.selection.SelectionHandles
import com.example.mobilereader.ui.reader.selection.SelectionText
import com.example.mobilereader.ui.reader.selection.bookSelectionGestures
import com.example.mobilereader.ui.displayTitle
import com.example.mobilereader.ui.theme.MobileReaderTheme
import com.example.mobilereader.ui.theme.appColorSchemeFor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderScreen(
    bookId: String,
    onBack: () -> Unit,
    onMissing: () -> Unit,
    onOpenProfileSettings: () -> Unit = {},
    systemBarsActive: Boolean = true,
) {
    val viewModel: ReaderViewModel =
        viewModel(key = "reader-$bookId", factory = ReaderViewModel.factory(bookId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.load() }
    DisposableEffect(viewModel) { onDispose { viewModel.closeReader() } }

    var chromeVisible by rememberSaveable { mutableStateOf(false) }
    val readerTheme = appSettings.theme
    SystemBarsEffect(readerTheme, chromeVisible, active = systemBarsActive)

    when (val current = state) {
        ReaderState.Missing -> LaunchedEffect(bookId) { onMissing() }
        ReaderState.Loading -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator()
        }

        ReaderState.Error -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.reader_error_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.reader_error_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
            }
        }

        is ReaderState.Ready -> ReaderContent(
            ready = current,
            settings = settings,
            viewModel = viewModel,
            appSettings = appSettings,
            chromeVisible = chromeVisible,
            onToggleChrome = { chromeVisible = !chromeVisible },
            onShowChrome = { chromeVisible = true },
            onHideChrome = { chromeVisible = false },
            onBack = onBack,
            onOpenProfileSettings = onOpenProfileSettings,
        )
    }
}

@Preview(name = "Reader · light", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun ReaderLightPreview() = ReaderPagePreview(AppTheme.WHITE)

@Preview(name = "Reader · Dark", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun ReaderDarkPreview() = ReaderPagePreview(AppTheme.OLED)

@Composable
private fun ReaderPagePreview(theme: AppTheme) {
    MobileReaderTheme(theme) {
        val colors = readerColors(theme)
        val settings = ReaderSettings()
        val appSettings = AppSettings()
        BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
            val contentWidth = maxWidth - 40.dp
            Column {
                ReaderTopBar(
                    visible = true,
                    title = "The Hound of the Baskervilles",
                    author = "Arthur Conan Doyle",
                    colors = colors,
                    searchVisible = false,
                    searchQuery = "",
                    onQueryChange = {},
                    onSearch = {},
                    menuExpanded = false,
                    onMenuExpandedChange = {},
                    onSectionSelected = {},
                    onBack = {},
                    onCloseSearch = {},
                )
                Column(Modifier.padding(horizontal = 20.dp, vertical = 32.dp)) {
                    val elements = listOf(
                        ContentElement.Heading("Chapter One", level = 1),
                        ContentElement.Paragraph(AnnotatedString("The road wound across the dark moor. Beyond the hills, a single window glowed in the gathering mist.")),
                        ContentElement.Paragraph(AnnotatedString("She stopped at the gate and listened. The wind moved through the grass, carrying a voice she could not quite understand.")),
                        ContentElement.Paragraph(AnnotatedString("Every unfamiliar word seemed to belong to the place itself, as though the landscape had invented its own language.")),
                    )
                    elements.forEach { element ->
                        RenderPart(
                            element = element,
                            textOverride = null,
                            isParagraphStart = true,
                            imageHeightPx = null,
                            settings = settings,
                            appSettings = appSettings,
                            fontSize = settings.fontSizeSp,
                            colors = colors,
                            contentWidth = contentWidth,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderContent(
    ready: ReaderState.Ready,
    settings: ReaderSettings,
    viewModel: ReaderViewModel,
    appSettings: AppSettings,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onShowChrome: () -> Unit,
    onHideChrome: () -> Unit,
    onBack: () -> Unit,
    onOpenProfileSettings: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    val chromeScheme = appColorSchemeFor(appSettings.theme, appSettings.dynamicColor)
    val colors = remember(appSettings.theme, chromeScheme) {
        readerColors(theme = appSettings.theme, chromeScheme = chromeScheme)
    }
    val liveBook by viewModel.book.collectAsStateWithLifecycle()
    val translationSettings by viewModel.translationSettings.collectAsStateWithLifecycle()
    val translationState by viewModel.translationState.collectAsStateWithLifecycle()
    val readerTutorialPending by viewModel.readerTutorialPending.collectAsStateWithLifecycle()
    var translationSelection by remember { mutableStateOf<BookSelection?>(null) }

    var tutorialStep by rememberSaveable(ready.book.id) {
        mutableStateOf<ReaderTutorialStep?>(null)
    }
    var tutorialDismissedForVisit by rememberSaveable(ready.book.id) {
        mutableStateOf(false)
    }
    var tutorialExampleVisible by rememberSaveable(ready.book.id) {
        mutableStateOf(false)
    }
    var selectedSettingsCategoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val bottomBarHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }

    val panelFraction = remember { mutableFloatStateOf(0f) }

    val displayedIndex = remember { mutableIntStateOf(viewModel.currentFlatIndex) }
    var seekFraction by remember { mutableStateOf<Float?>(null) }
    var seekPosition by remember { mutableStateOf<ReaderReturnLocation.Main?>(null) }

    var linkedDocumentId by rememberSaveable(ready.book.id) { mutableStateOf<String?>(null) }
    var linkedDocumentItem by rememberSaveable(ready.book.id) { mutableIntStateOf(0) }
    var linkedDocumentScrollOffset by rememberSaveable(ready.book.id) { mutableIntStateOf(0) }
    var linkedDocumentSeek by remember { mutableStateOf<ReaderReturnLocation.Linked?>(null) }
    LaunchedEffect(ready) {
        val id = linkedDocumentId
        if (id != null && id !in ready.linkedDocuments) {
            linkedDocumentId = null
            linkedDocumentItem = 0
            linkedDocumentScrollOffset = 0
            linkedDocumentSeek = null
        }
    }

    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchHighlight by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedPanel by remember { mutableStateOf<ReaderPanelSection?>(null) }
    var lastPanel by remember { mutableStateOf(ReaderPanelSection.CONTENTS) }
    var closeBottomPanelSignal by remember { mutableIntStateOf(0) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeight = with(LocalDensity.current) { topBarHeightPx.toDp() }
    LaunchedEffect(searchQuery) {
        delay(150.milliseconds)
        viewModel.search(searchQuery)
    }

    val pagePosition = remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val livePagePosition = remember { mutableStateOf<Float?>(null) }

    ReadingTimeEffect(viewModel)
    val brightnessController = rememberBrightnessController(settings.brightnessGestureEnabled)
    KeepScreenOnEffect(appSettings.keepScreenOn)

    val turnController = remember(ready.book.id) {
        VolumeTurnController(SystemClock::uptimeMillis)
    }
    VolumeKeyPagingEffect(
        turnController = turnController,
        viewModel = viewModel,
        searchVisible = searchVisible,
        linkedDocumentId = linkedDocumentId,
    )

    val selection = remember { SelectionController() }
    selection.textAt = { index ->
        ready.items.getOrNull(index)?.element?.let(SelectionText::elementText)
    }
    fun selectedText(): String =
        selection.selectedText(ready.items.size) { ready.items[it].element }

    LaunchedEffect(ready) { selection.clear() }

    var noteToShow by remember { mutableStateOf<VisibleNote?>(null) }
    val navigationReturnLocation by viewModel.navigationReturnLocation.collectAsStateWithLifecycle()
    val returnTimeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = ReaderNavigationSession.DEFAULT_TIMEOUT_MILLIS,
        containsIcons = true,
        containsText = true,
        containsControls = true,
    ) ?: ReaderNavigationSession.DEFAULT_TIMEOUT_MILLIS
    LaunchedEffect(returnTimeout) { viewModel.setReturnTimeoutMillis(returnTimeout) }
    val navigationBackAvailable = navigationReturnLocation != null
    val pagination by viewModel.pagination.collectAsStateWithLifecycle()
    val paginationReady = pagination?.pages?.isNotEmpty() == true

    LaunchedEffect(readerTutorialPending, tutorialStep, tutorialDismissedForVisit, paginationReady) {
        if (ReaderTutorialController.shouldAutoStart(
                tutorialPending = readerTutorialPending,
                activeStep = tutorialStep,
                dismissedForVisit = tutorialDismissedForVisit,
                paginationReady = paginationReady,
            )
        ) {
            tutorialStep = ReaderTutorialStep.BOTTOM_CONTROLS
        }
    }

    LaunchedEffect(tutorialStep) {
        val step = tutorialStep ?: return@LaunchedEffect
        menuExpanded = false
        searchVisible = false
        selectedPanel = null
        if (step != ReaderTutorialStep.CONTEXTUAL_TRANSLATION) {
            selection.clear()
            tutorialExampleVisible = false
        }
        step.settingsCategoryIndex?.let { categoryIndex ->
            selectedSettingsCategoryIndex = categoryIndex
        }
        if (step.needsChromeVisible) {
            onShowChrome()
        } else {
            onHideChrome()
        }
    }

    fun exitTutorial(markCompleted: Boolean) {
        tutorialStep = null
        tutorialExampleVisible = false
        tutorialDismissedForVisit = true
        selection.clear()
        closeBottomPanelSignal++
        onHideChrome()
        if (markCompleted) {
            viewModel.completeReaderTutorial()
        }
    }
    val returnPageNumber = (navigationReturnLocation as? ReaderReturnLocation.Main)?.let { origin ->
        pagination?.takeIf { holder -> !holder.partial }?.pages?.let { pages ->
            ReaderNavigationPolicy.pageIndexForLocation(pages, origin)?.plus(1)
        }
    }
    val currentReturnLabel = returnPageNumber?.let { stringResource(R.string.reader_return_page, it) }
        ?: stringResource(R.string.reader_return)

    var returnLabel by remember { mutableStateOf(currentReturnLabel) }
    if (navigationBackAvailable) returnLabel = currentReturnLabel

    fun currentBookSurfaceLocation(): ReaderReturnLocation {
        val documentId = linkedDocumentId
        return if (documentId != null) {
            ReaderReturnLocation.Linked(
                documentId = documentId,
                itemIndex = linkedDocumentItem,
                scrollOffset = linkedDocumentScrollOffset,
            )
        } else {
            ReaderReturnLocation.Main(
                flatItemIndex = viewModel.currentFlatIndex,
                charOffset = viewModel.currentCharOffset,
            )
        }
    }

    fun currentReturnLocation(): ReaderReturnLocation = noteToShow?.let { visible ->
        ReaderReturnLocation.Note(
            noteKey = visible.key,
            itemIndex = visible.itemIndex,
            scrollOffset = visible.scrollOffset,
            underlay = visible.underlay,
            contextualReturn = visible.contextualReturn,
        )
    } ?: currentBookSurfaceLocation()

    fun restoreReturnLocation(location: ReaderReturnLocation) {
        noteToShow = null
        selection.clear()
        fun restoreBookSurface(surface: ReaderReturnLocation): Boolean = when (surface) {
            is ReaderReturnLocation.Main -> {
                linkedDocumentId = null
                linkedDocumentItem = 0
                linkedDocumentScrollOffset = 0
                linkedDocumentSeek = null
                seekFraction = null
                seekPosition = surface
                true
            }

            is ReaderReturnLocation.Linked -> {
                if (surface.documentId !in ready.linkedDocuments) {
                    false
                } else {
                    linkedDocumentId = surface.documentId
                    linkedDocumentItem = surface.itemIndex
                    linkedDocumentScrollOffset = surface.scrollOffset
                    linkedDocumentSeek = surface
                    true
                }
            }

            is ReaderReturnLocation.Note -> restoreBookSurface(surface.underlay)
        }
        when (location) {
            is ReaderReturnLocation.Main,
            is ReaderReturnLocation.Linked -> restoreBookSurface(location)

            is ReaderReturnLocation.Note -> {
                if (!restoreBookSurface(location.underlay)) return
                val note = ready.notes[location.noteKey] ?: return
                noteToShow = VisibleNote(
                    key = location.noteKey,
                    document = note,
                    itemIndex = location.itemIndex,
                    scrollOffset = location.scrollOffset,
                    underlay = location.underlay,
                    contextualReturn = location.contextualReturn,
                )
            }
        }
    }

    fun navigateWithHistory(target: ReaderReturnLocation) {
        val origin = currentReturnLocation()
        if (origin == target) return
        viewModel.rememberNavigationOrigin(
            origin, expires = origin is ReaderReturnLocation.Main && target is ReaderReturnLocation.Main,
        )
        restoreReturnLocation(target)
        if (target is ReaderReturnLocation.Main) onShowChrome()
    }

    fun navigateBackInBook() {
        val target = viewModel.takeNavigationOrigin() ?: return
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        restoreReturnLocation(target)
        if (target is ReaderReturnLocation.Main) onShowChrome()
    }

    BackHandler(enabled = selection.active) { selection.clear() }

    BackHandler(enabled = !selection.active && linkedDocumentId != null) {
        if (navigationBackAvailable) {
            navigateBackInBook()
        } else {
            linkedDocumentId = null
            linkedDocumentItem = 0
            linkedDocumentScrollOffset = 0
            linkedDocumentSeek = null
        }
    }

    LaunchedEffect(ready.notes) {
        if (ready.notes.isEmpty()) noteToShow = null
    }

    val quoteRanges = remember(ready, liveBook?.quotes) {
        liveBook?.quotes.orEmpty().mapNotNull { quote ->
            ready.quoteRange(quote)
        }
    }

    val footnotes = rememberFootnoteHandler(
        ready = ready,
        onOpenNote = { key, note ->
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            val previous = noteToShow
            if (previous != null) {
                viewModel.rememberNavigationOrigin(currentReturnLocation())
            }
            noteToShow = VisibleNote(
                key = key,
                document = note,
                underlay = previous?.underlay ?: currentBookSurfaceLocation(),
                contextualReturn = previous != null,
            )
        },
        onNavigateToItem = { itemIndex ->
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            navigateWithHistory(ReaderReturnLocation.Main(itemIndex))
        },
        onNavigateToLinked = { target ->
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            navigateWithHistory(
                ReaderReturnLocation.Linked(
                    documentId = target.documentId,
                    itemIndex = target.elementIndex,
                ),
            )
        },
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ReaderSelectionSurface(
            ready = ready,
            settings = settings,
            appSettings = appSettings,
            colors = colors,
            viewModel = viewModel,
            displayedIndex = displayedIndex,
            pagePosition = pagePosition,
            livePagePosition = livePagePosition,
            seekFraction = seekFraction,
            onSeekFractionConsumed = { seekFraction = null },
            seekPosition = seekPosition,
            onSeekPositionConsumed = { seekPosition = null },
            onToggleChrome = {
                if (tutorialStep == null) {
                    onToggleChrome()
                    searchHighlight = null
                }
            },
            searchHighlight = searchHighlight,
            brightnessHandlers = brightnessController.handlers,
            turnController = turnController,
            footnotes = footnotes,
            quoteRanges = quoteRanges,
            selection = selection,
        )

        SelectionToolbar(
            controller = selection,
            colors = colors,
            onQuote = {
                val selected = selectedText()
                val range = selection.selection
                if (selected.isNotEmpty() && range != null) {
                    viewModel.addQuote(
                        text = selected,
                        chapterIndex = ready.chapterAt(range.start.itemIndex),
                        range = range,
                    )
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                selection.clear()
            },
            onTranslate = {
                val selected = selectedText()
                val selectedRange = selection.selection
                if (selected.isNotEmpty() && selectedRange != null) {
                    if (tutorialStep == ReaderTutorialStep.CONTEXTUAL_TRANSLATION) {
                        tutorialExampleVisible = true
                    } else {
                        translationSelection = selectedRange
                        viewModel.requestContextualTranslation(selectedRange)
                    }
                }
                selection.clear()
            },
            onCopy = {
                val selected = selectedText()
                if (selected.isNotEmpty()) {
                    clipboard.setText(AnnotatedString(selected))
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                selection.clear()
            },
        )

        if (settings.brightnessGestureEnabled) {
            BrightnessOverlay(
                brightness = brightnessController.brightness,
                visibleUntil = brightnessController.visibleUntil,
                colors = colors,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
        val fullPages = pagination?.takeIf { !it.partial }?.pages
        var lastFullPages by remember { mutableStateOf<List<BookPage>?>(null) }
        LaunchedEffect(fullPages) { if (fullPages != null) lastFullPages = fullPages }
        val searchPages = fullPages ?: lastFullPages

        ReaderSectionOverlay(
            ready = ready,
            liveBook = liveBook,
            chromeScheme = chromeScheme,
            colors = colors,
            topBarHeight = topBarHeight,
            displayedIndex = displayedIndex.intValue,
            searchPages = searchPages,
            selectedPanel = selectedPanel,
            lastPanel = lastPanel,
            viewModel = viewModel,
            onDismiss = { selectedPanel = null },
            onNavigate = ::navigateWithHistory,
        )

        ReaderSearchOverlay(
            visible = searchVisible,
            query = searchQuery,
            colors = colors,
            chapterTitles = ready.chapterTitles,
            results = searchResults,
            pages = searchPages,
            onResultClick = { match ->
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                searchHighlight = match.match
                navigateWithHistory(
                    ReaderReturnLocation.Main(match.itemIndex, charOffset = match.charStart),
                )
                searchVisible = false
            },
            onGoToPage = { page ->
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                searchPages?.getOrNull(page)?.let { target ->
                    navigateWithHistory(
                        ReaderReturnLocation.Main(
                            target.firstItemIndex,
                            charOffset = target.firstCharOffset,
                        ),
                    )
                }
                searchVisible = false
            },
            onClose = { searchVisible = false },
            topPadding = topBarHeight,
        )

        ReaderTopBar(
            visible = chromeVisible,
            title = ready.book.displayTitle(),
            author = ready.book.author,
            colors = colors,
            searchVisible = searchVisible,
            panelSection = selectedPanel,
            searchQuery = searchQuery,
            onQueryChange = { searchQuery = it },
            onSearch = {
                menuExpanded = false
                selectedPanel = null
                selection.clear()
                closeBottomPanelSignal++
                searchVisible = true
            },
            menuExpanded = menuExpanded,
            onMenuExpandedChange = { expanded ->
                menuExpanded = expanded
                if (expanded) {
                    selectedPanel = null
                    closeBottomPanelSignal++
                }
            },
            onSectionSelected = { section ->
                searchVisible = false
                selection.clear()
                closeBottomPanelSignal++
                lastPanel = section
                selectedPanel = section
                onShowChrome()
            },
            onBack = onBack,
            onCloseSearch = { searchVisible = false },
            onClosePanel = { selectedPanel = null },
            onOpenTutorial = {
                menuExpanded = false
                searchVisible = false
                selectedPanel = null
                selection.clear()
                tutorialExampleVisible = false
                tutorialStep = ReaderTutorialStep.BOTTOM_CONTROLS
            },
            highlighted = tutorialStep == ReaderTutorialStep.TOP_CONTROLS,
            panelFraction = { panelFraction.floatValue },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { if (topBarHeightPx != it.height) topBarHeightPx = it.height },
        )

        ReaderBottomChrome(
            visible = chromeVisible && !searchVisible && selectedPanel == null,
            showReturnButton = navigationBackAvailable && linkedDocumentId == null &&
                noteToShow == null && !searchVisible && !selection.active,
            returnLabel = returnLabel,
            onReturn = ::navigateBackInBook,
            allowBackDismiss = !searchVisible && selectedPanel == null &&
                !menuExpanded && linkedDocumentId == null && tutorialStep == null,
            colors = colors,
            panelFraction = panelFraction,
            ready = ready,
            displayedIndex = displayedIndex.intValue,
            pagePosition = pagePosition.value,
            fullPages = fullPages,
            livePagePosition = livePagePosition,
            seekFraction = seekFraction,
            onRememberSeekOrigin = {
                viewModel.rememberNavigationOrigin(currentReturnLocation(), expires = true)
            },
            onSeekFractionChange = { seekFraction = it },
            settings = settings,
            appSettings = appSettings,
            brightness = brightnessController.brightness,
            onBrightnessChange = brightnessController.onBrightnessChange,
            translationSettings = translationSettings,
            selectedSettingsCategoryIndex = selectedSettingsCategoryIndex,
            onSettingsCategorySelected = { selectedSettingsCategoryIndex = it },
            tutorialPanelOpen = tutorialStep?.settingsPanelOpen,
            highlighted = tutorialStep == ReaderTutorialStep.BOTTOM_CONTROLS ||
                tutorialStep == ReaderTutorialStep.READING_SETTINGS ||
                tutorialStep == ReaderTutorialStep.TRANSLATION_SETTINGS,
            onBarHeightChanged = { if (bottomBarHeightPx != it) bottomBarHeightPx = it },
            viewModel = viewModel,
            closeSignal = closeBottomPanelSignal,
            onSettingsOpen = {
                menuExpanded = false
                selectedPanel = null
                searchVisible = false
            },
            onOpenProfileSettings = onOpenProfileSettings,
        )

        tutorialStep?.let { activeStep ->
            BackHandler(enabled = !tutorialExampleVisible) {
                exitTutorial(markCompleted = false)
            }
            if (paginationReady) {
                ReaderTutorialCalloutOverlay(
                    step = activeStep,
                    colors = colors,
                    topBarHeight = topBarHeight,
                    bottomBarHeight = bottomBarHeight,
                    onShowExample = {
                        selection.clear()
                        tutorialExampleVisible = true
                    },
                    onNext = {
                        val nextStep = activeStep.next()
                        if (nextStep != null) {
                            tutorialStep = nextStep
                        } else {
                            exitTutorial(markCompleted = true)
                        }
                    },
                    onSkip = { exitTutorial(markCompleted = true) },
                    onDone = { exitTutorial(markCompleted = true) },
                )
            }
        }
    }

    ReaderModalOverlays(
        ready = ready,
        paginationReady = paginationReady,
        settings = settings,
        appSettings = appSettings,
        colors = colors,
        footnotes = footnotes,
        navigationBackAvailable = navigationBackAvailable,
        returnLabel = returnLabel,
        onReturn = ::navigateBackInBook,
        linkedDocumentId = linkedDocumentId,
        linkedDocumentItem = linkedDocumentItem,
        linkedDocumentScrollOffset = linkedDocumentScrollOffset,
        linkedDocumentSeek = linkedDocumentSeek,
        onLinkedDocumentSeekConsumed = { linkedDocumentSeek = null },
        onLinkedDocumentBack = {
            if (navigationBackAvailable) {
                navigateBackInBook()
            } else {
                linkedDocumentId = null
                linkedDocumentItem = 0
                linkedDocumentScrollOffset = 0
                linkedDocumentSeek = null
            }
        },
        onLinkedDocumentPositionChanged = { item, offset ->
            linkedDocumentItem = item
            linkedDocumentScrollOffset = offset
        },
        noteToShow = noteToShow,
        onNotePositionChanged = { key, item, offset ->
            noteToShow = noteToShow?.let { current ->
                if (current.key == key) {
                    current.copy(itemIndex = item, scrollOffset = offset)
                } else {
                    current
                }
            }
        },
        onDismissNote = { noteToShow = null },
        translationSelection = translationSelection,
        translationState = translationState,
        onRetryTranslation = { selectedRange -> viewModel.requestContextualTranslation(selectedRange) },
        onDismissTranslation = {
            translationSelection = null
            viewModel.clearContextualTranslation()
        },
        tutorialExampleVisible = tutorialExampleVisible,
        onDismissTutorialExample = { tutorialExampleVisible = false },
    )
}

@Composable
private fun ReadingTimeEffect(viewModel: ReaderViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var sessionStart = System.currentTimeMillis()
        var running = true
        fun flush() {
            if (running) {
                viewModel.addReadingTime((System.currentTimeMillis() - sessionStart) / 1000)
                running = false
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    sessionStart = System.currentTimeMillis()
                    running = true
                }

                Lifecycle.Event.ON_PAUSE -> flush()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            flush()
        }
    }
}

private class BrightnessController(
    private val brightnessState: MutableState<Float?>,
    private val visibleUntilState: MutableLongState,
    val handlers: BrightnessHandlers,
    val onBrightnessChange: (Float?) -> Unit,
) {
    val brightness: Float? get() = brightnessState.value
    val visibleUntil: Long get() = visibleUntilState.longValue
}

@Composable
private fun rememberBrightnessController(brightnessGestureEnabled: Boolean): BrightnessController {
    val activity = LocalActivity.current
    val brightnessState = remember { mutableStateOf<Float?>(null) }
    val visibleUntilState = remember { mutableLongStateOf(0L) }
    LaunchedEffect(brightnessGestureEnabled) {
        if (!brightnessGestureEnabled) {
            visibleUntilState.longValue = 0L
        }
    }

    val setBrightness: (Float?) -> Unit = { value ->
        activity?.window?.let { window ->
            brightnessState.value = value
            window.attributes = window.attributes.apply {
                screenBrightness = value
                    ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
    val currentBrightness = rememberUpdatedState(brightnessState.value)
    val brightnessHandlers = remember(activity) {
        BrightnessHandlers { delta ->
            val window = activity?.window ?: return@BrightnessHandlers
            val current = currentBrightness.value
                ?: window.attributes.screenBrightness.takeIf { it >= 0f }
                ?: 0.5f

            val updated = brightnessFromPosition(brightnessPosition(current) + delta)
            brightnessState.value = updated
            window.attributes = window.attributes.apply { screenBrightness = updated }
            visibleUntilState.longValue = System.currentTimeMillis() + 900
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply {
                    screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    return remember(brightnessState, visibleUntilState, brightnessHandlers, activity) {
        BrightnessController(
            brightnessState = brightnessState,
            visibleUntilState = visibleUntilState,
            handlers = brightnessHandlers,
            onBrightnessChange = setBrightness,
        )
    }
}

@Composable
private fun KeepScreenOnEffect(keepScreenOn: Boolean) {
    val activity = LocalActivity.current
    DisposableEffect(activity, keepScreenOn) {
        val window = activity?.window
        if (keepScreenOn) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
private fun VolumeKeyPagingEffect(
    turnController: VolumeTurnController,
    viewModel: ReaderViewModel,
    searchVisible: Boolean,
    linkedDocumentId: String?,
) {
    val mainActivity = LocalActivity.current as? MainActivity
    val currentSearchVisible by rememberUpdatedState(searchVisible)
    val currentLinkedDocumentId by rememberUpdatedState(linkedDocumentId)
    DisposableEffect(mainActivity, turnController) {
        val handler: (Boolean, VolumeKeyPhase) -> Boolean = handler@{ forward, phase ->
            when (phase) {
                VolumeKeyPhase.PRESS -> {
                    if (!viewModel.appSettings.value.volumeKeyPaging) return@handler false
                    if (currentSearchVisible) return@handler false
                    if (currentLinkedDocumentId != null) return@handler false
                    turnController.press(forward)
                }

                VolumeKeyPhase.REPEAT -> turnController.repeat(forward)
                VolumeKeyPhase.RELEASE -> turnController.release(forward)
            }
            true
        }
        mainActivity?.volumeKeyHandler = handler
        onDispose {
            turnController.releaseAll()
            if (mainActivity?.volumeKeyHandler == handler) mainActivity.volumeKeyHandler = null
        }
    }
}

@Composable
private fun rememberFootnoteHandler(
    ready: ReaderState.Ready,
    onOpenNote: (String, NoteDocument) -> Unit,
    onNavigateToItem: (Int) -> Unit,
    onNavigateToLinked: (LinkedDocumentTarget) -> Unit,
): FootnoteHandler? {
    val latestOnNote = rememberUpdatedState(onOpenNote)
    val latestOnNavigate = rememberUpdatedState(onNavigateToItem)
    val latestOnNavigateLinked = rememberUpdatedState(onNavigateToLinked)
    return remember(ready) {
        if (ready.notes.isEmpty() && ready.linkTargets.isEmpty() &&
            ready.linkedDocumentTargets.isEmpty()
        ) {
            null
        } else {
            FootnoteHandler(
                notes = ready.notes,
                onNote = { key, note -> latestOnNote.value(key, note) },
                linkTargets = ready.linkTargets,
                onNavigate = { itemIndex -> latestOnNavigate.value(itemIndex) },
                linkedDocumentTargets = ready.linkedDocumentTargets,
                onNavigateLinked = { target -> latestOnNavigateLinked.value(target) },
            )
        }
    }
}

@Composable
private fun ReaderSelectionSurface(
    ready: ReaderState.Ready,
    settings: ReaderSettings,
    appSettings: AppSettings,
    colors: ReaderColors,
    viewModel: ReaderViewModel,
    displayedIndex: MutableIntState,
    pagePosition: MutableState<Pair<Int, Int>?>,
    livePagePosition: MutableState<Float?>,
    seekFraction: Float?,
    onSeekFractionConsumed: () -> Unit,
    seekPosition: ReaderReturnLocation.Main?,
    onSeekPositionConsumed: () -> Unit,
    onToggleChrome: () -> Unit,
    searchHighlight: String?,
    brightnessHandlers: BrightnessHandlers,
    turnController: VolumeTurnController,
    footnotes: FootnoteHandler?,
    quoteRanges: List<BookSelection>,
    selection: SelectionController,
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced {
                selection.space = it
                selection.notifyGeometryChanged()
            }
            .pointerInput(selection) { bookSelectionGestures(selection, haptics) }
            .magnifier(sourceCenter = { selection.magnifierSource() }),
    ) {
        PagedReader(
            ready = ready,
            settings = settings,
            appSettings = appSettings,
            colors = colors,
            viewModel = viewModel,
            displayedIndex = displayedIndex,
            pagePosition = pagePosition,
            livePagePosition = livePagePosition,
            seekFraction = seekFraction,
            onSeekFractionConsumed = onSeekFractionConsumed,
            seekPosition = seekPosition,
            onSeekPositionConsumed = onSeekPositionConsumed,
            onToggleChrome = onToggleChrome,
            searchHighlight = searchHighlight,
            brightnessHandlers = brightnessHandlers,
            turnController = turnController,
            footnotes = footnotes,
            quoteRanges = quoteRanges,
            selection = selection,
        )

        SelectionAutoAdvanceEffect(selection)
        SelectionHandles(selection, colors.accent)
    }
}

@Composable
private fun ReaderSectionOverlay(
    ready: ReaderState.Ready,
    liveBook: Book?,
    chromeScheme: ColorScheme,
    colors: ReaderColors,
    topBarHeight: Dp,
    displayedIndex: Int,
    searchPages: List<BookPage>?,
    selectedPanel: ReaderPanelSection?,
    lastPanel: ReaderPanelSection,
    viewModel: ReaderViewModel,
    onDismiss: () -> Unit,
    onNavigate: (ReaderReturnLocation) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val bookmarked = liveBook?.bookmarks?.any { bookmark ->
        ready.bookmarkAnchor(bookmark)?.itemIndex in
            displayedIndex..(displayedIndex + viewModel.bookmarkWindow)
    } == true

    BackHandler(enabled = selectedPanel != null) { onDismiss() }

    ReaderFullScreenOverlay(
        visible = selectedPanel != null,
        colors = colors,
        topPadding = topBarHeight,
    ) {
        (selectedPanel ?: lastPanel).let { section ->
            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                ReaderPanelsContent(
                    colorScheme = chromeScheme,
                    ready = ready,
                    book = liveBook,
                    currentChapter = ready.chapterAt(displayedIndex),
                    chapterStartPages = remember(searchPages, ready) {
                        searchPages?.takeIf { it.isNotEmpty() }?.let { pages ->
                            ReaderNavigationPolicy.chapterStartPages(pages, ready.chapterStarts)
                        }
                    },
                    section = section,
                    onChapterClick = { target ->
                        onDismiss()
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        when (target) {
                            is ReaderNavigationTarget.ReadingOrder -> onNavigate(
                                ReaderReturnLocation.Main(target.flatItemIndex),
                            )

                            is ReaderNavigationTarget.Linked -> onNavigate(
                                ReaderReturnLocation.Linked(target.target.documentId, target.target.elementIndex),
                            )
                        }
                    },
                    onBookmarkClick = { bookmark ->
                        ready.bookmarkAnchor(bookmark)?.let { anchor ->
                            onDismiss()
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            onNavigate(ReaderReturnLocation.Main(anchor.itemIndex, charOffset = anchor.charOffset))
                        }
                    },
                    onRemoveBookmark = { viewModel.removeBookmark(it) },
                    onCopyQuote = { text ->
                        clipboard.setText(AnnotatedString(text))
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    },
                    onQuoteClick = { quote ->
                        ready.quoteRange(quote)?.let { range ->
                            onDismiss()
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            onNavigate(
                                ReaderReturnLocation.Main(
                                    range.start.itemIndex,
                                    charOffset = range.start.charOffset,
                                ),
                            )
                        }
                    },
                    onRemoveQuote = { viewModel.removeQuote(it) },
                    bookmarked = bookmarked,
                    onToggleBookmark = {
                        haptics.performHapticFeedback(
                            if (bookmarked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                        )
                        viewModel.toggleBookmarkAt(displayedIndex)
                    },
                )
            }
        }
    }
}

@Composable
private fun BoxScope.ReaderBottomChrome(
    visible: Boolean,
    showReturnButton: Boolean,
    returnLabel: String,
    onReturn: () -> Unit,
    allowBackDismiss: Boolean,
    colors: ReaderColors,
    panelFraction: MutableFloatState,
    ready: ReaderState.Ready,
    displayedIndex: Int,
    pagePosition: Pair<Int, Int>?,
    fullPages: List<BookPage>?,
    livePagePosition: State<Float?>,
    seekFraction: Float?,
    onRememberSeekOrigin: () -> Unit,
    onSeekFractionChange: (Float) -> Unit,
    settings: ReaderSettings,
    appSettings: AppSettings,
    brightness: Float?,
    onBrightnessChange: (Float?) -> Unit,
    translationSettings: TranslationSettings,
    selectedSettingsCategoryIndex: Int,
    onSettingsCategorySelected: (Int) -> Unit,
    tutorialPanelOpen: Boolean?,
    highlighted: Boolean,
    onBarHeightChanged: (Int) -> Unit,
    viewModel: ReaderViewModel,
    closeSignal: Int,
    onSettingsOpen: () -> Unit,
    onOpenProfileSettings: () -> Unit = {},
) {
    val currentChapter = ready.chapterAt(displayedIndex)
    val pageInfo = ReaderNavigationPolicy.completePagePosition(pagePosition, fullPages)

    val chapterStartPages = remember(fullPages, ready) {
        if (fullPages.isNullOrEmpty()) {
            null
        } else {
            ReaderNavigationPolicy.chapterStartPages(fullPages, ready.chapterStarts)
        }
    }
    val pagesReady = pageInfo != null && chapterStartPages != null
    val bookSegments = remember(chapterStartPages, pageInfo) {
        if (chapterStartPages == null || pageInfo == null) {
            emptyList()
        } else {
            val lastPage = (pageInfo.second - 1).coerceAtLeast(1)
            chapterStartPages.map { startPage -> startPage.toFloat() / lastPage }
        }
    }

    fun commitProgressSeek(changed: Boolean, seek: () -> Unit): Boolean {
        if (!changed) return false
        onRememberSeekOrigin()
        seek()
        return true
    }

    ReaderBottomBar(
        visible = visible,
        showReturnButton = showReturnButton,
        returnLabel = returnLabel,
        onReturn = onReturn,
        allowBackDismiss = allowBackDismiss,
        colors = colors,
        panelFraction = panelFraction,
        chapterStartPages = chapterStartPages,
        totalPages = pageInfo?.second,
        progressValuesReady = pagesReady,
        currentChapter = currentChapter,
        chapterLabel = ready.chapterTitles.getOrNull(currentChapter)
            ?: stringResource(R.string.reader_chapter_n, currentChapter + 1),
        livePagePosition = livePagePosition,
        pageInfo = pageInfo,
        pendingSeekFraction = seekFraction,
        bookSegments = bookSegments,
        onSeekChapter = { f ->
            if (pagesReady) {
                val startPage = chapterStartPages[currentChapter]
                val endPage = chapterStartPages.getOrNull(currentChapter + 1)?.minus(1)
                    ?: (pageInfo.second - 1)
                val targetPage = ReaderNavigationPolicy.progressTargetIndex(
                    fraction = f,
                    firstIndex = startPage,
                    lastIndexInclusive = endPage,
                )
                val currentPage = (livePagePosition.value ?: pageInfo.first.toFloat()).roundToInt()
                commitProgressSeek(targetPage != currentPage) {
                    onSeekFractionChange(
                        targetPage.toFloat() / (pageInfo.second - 1).coerceAtLeast(1),
                    )
                }
            } else {
                false
            }
        },
        onSeekBook = { f ->
            val info = pageInfo
            if (info == null) {
                val pending = ReaderNavigationPolicy.pendingBookFractionSeek(
                    currentFraction = seekFraction ?: Float.NaN,
                    requestedFraction = f,
                )
                if (pending == null) {
                    false
                } else {
                    commitProgressSeek(changed = true) { onSeekFractionChange(pending) }
                }
            } else {
                val targetPage = ReaderNavigationPolicy.progressTargetIndex(
                    fraction = f,
                    firstIndex = 0,
                    lastIndexInclusive = info.second - 1,
                )
                val currentPage = (livePagePosition.value ?: info.first.toFloat()).roundToInt()
                commitProgressSeek(targetPage != currentPage) {
                    onSeekFractionChange(
                        targetPage.toFloat() / (info.second - 1).coerceAtLeast(1),
                    )
                }
            }
        },
        settings = settings,
        appSettings = appSettings,
        brightness = brightness,
        onUpdate = { transform -> viewModel.updateSettings(transform) },
        onUpdateApp = { transform -> viewModel.updateAppSettings(transform) },
        onBrightnessChange = onBrightnessChange,
        translationSettings = translationSettings,
        onSaveTranslationSettings = { updated -> viewModel.updateTranslationSettings { updated } },
        selectedSettingsCategoryIndex = selectedSettingsCategoryIndex,
        onSettingsCategorySelected = onSettingsCategorySelected,
        closeSignal = closeSignal,
        onSettingsOpen = onSettingsOpen,
        onOpenProfileSettings = onOpenProfileSettings,
        tutorialPanelOpen = tutorialPanelOpen,
        highlighted = highlighted,
        onBarHeightChanged = onBarHeightChanged,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReaderModalOverlays(
    ready: ReaderState.Ready,
    paginationReady: Boolean,
    settings: ReaderSettings,
    appSettings: AppSettings,
    colors: ReaderColors,
    footnotes: FootnoteHandler?,
    navigationBackAvailable: Boolean,
    returnLabel: String,
    onReturn: () -> Unit,
    linkedDocumentId: String?,
    linkedDocumentItem: Int,
    linkedDocumentScrollOffset: Int,
    linkedDocumentSeek: ReaderReturnLocation.Linked?,
    onLinkedDocumentSeekConsumed: () -> Unit,
    onLinkedDocumentBack: () -> Unit,
    onLinkedDocumentPositionChanged: (Int, Int) -> Unit,
    noteToShow: VisibleNote?,
    onNotePositionChanged: (String, Int, Int) -> Unit,
    onDismissNote: () -> Unit,
    translationSelection: BookSelection?,
    translationState: ContextualTranslationState,
    onRetryTranslation: (BookSelection) -> Unit,
    onDismissTranslation: () -> Unit,
    tutorialExampleVisible: Boolean,
    onDismissTutorialExample: () -> Unit,
) {
    if (!paginationReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator()
        }
    }

    linkedDocumentId?.let { id ->
        ready.linkedDocuments[id]?.let { document ->
            key(document.id) {
                LinkedDocumentOverlay(
                    document = document,
                    initialItem = linkedDocumentItem,
                    initialScrollOffset = linkedDocumentScrollOffset,
                    seek = linkedDocumentSeek,
                    onSeekConsumed = onLinkedDocumentSeekConsumed,
                    settings = settings,
                    appSettings = appSettings,
                    fontSize = settings.fontSizeSp,
                    colors = colors,
                    bookFonts = ready.bookFonts,
                    language = ready.language,
                    footnotes = footnotes,
                    showReturnButton = navigationBackAvailable,
                    returnLabel = returnLabel,
                    onReturn = onReturn,
                    onBack = onLinkedDocumentBack,
                    onPositionChanged = onLinkedDocumentPositionChanged,
                )
            }
        }
    }

    noteToShow?.let { note ->
        val returnToPreviousNote = shouldReturnToPreviousNote(
            contextualReturn = note.contextualReturn,
            navigationBackAvailable = navigationBackAvailable,
        )
        NoteSheet(
            noteKey = note.key,
            note = note.document,
            initialItem = note.itemIndex,
            initialScrollOffset = note.scrollOffset,
            settings = settings,
            appSettings = appSettings,
            fontSize = settings.fontSizeSp,
            colors = colors,
            bookFonts = ready.bookFonts,
            language = ready.language,
            footnotes = footnotes,
            systemBackReturnsToPreviousNote = returnToPreviousNote,
            showReturnButton = note.contextualReturn && navigationBackAvailable,
            returnLabel = returnLabel,
            onReturn = onReturn,
            onPositionChanged = { item, offset ->
                onNotePositionChanged(note.key, item, offset)
            },
            onDismiss = onDismissNote,
        )
    }

    translationSelection?.let { selectedRange ->
        ContextualTranslationResultSheet(
            state = translationState,
            onRetry = { onRetryTranslation(selectedRange) },
            onDismiss = onDismissTranslation,
        )
    }

    if (tutorialExampleVisible) {
        ContextualTranslationResultSheet(
            state = tutorialPracticeTranslationState(),
            onRetry = {},
            onDismiss = onDismissTutorialExample,
            exampleBadge = stringResource(R.string.reader_tutorial_example_badge),
        )
    }
}
