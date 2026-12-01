package com.example.mobilereader.ui.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.mobilereader.MainActivity
import com.example.mobilereader.VolumeKeyPhase
import com.example.mobilereader.R
import com.example.mobilereader.ui.theme.appColorSchemeFor
import com.example.mobilereader.ui.theme.MobileReaderTheme
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.TranslationSettings
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.EXTERNAL_LINK_TAG
import com.example.mobilereader.data.model.FOOTNOTE_TAG
import com.example.mobilereader.data.model.LINK_TAG
import com.example.mobilereader.data.model.LinkedDocumentTarget
import com.example.mobilereader.data.model.NoteDocument
import com.example.mobilereader.data.model.Bookmark
import com.example.mobilereader.data.model.ParagraphStyle
import com.example.mobilereader.data.model.Quote
import com.example.mobilereader.ui.reader.selection.BookSelection
import com.example.mobilereader.ui.reader.selection.ReaderHighlights
import com.example.mobilereader.ui.reader.selection.SelectionAutoAdvance
import com.example.mobilereader.ui.reader.selection.SelectionAutoAdvanceEffect
import com.example.mobilereader.ui.reader.selection.SelectionController
import com.example.mobilereader.ui.reader.selection.SelectionHandles
import com.example.mobilereader.ui.reader.selection.SelectionText
import com.example.mobilereader.ui.reader.selection.bookSelectionGestures
import com.example.mobilereader.ui.reader.selection.readerHighlights
import com.example.mobilereader.ui.reader.selection.rememberReaderHighlights
import com.example.mobilereader.ui.reader.selection.rememberTextFragment
import com.example.mobilereader.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(
    bookId: String,
    onBack: () -> Unit,
    onMissing: () -> Unit,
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
    SystemBarsEffect(readerTheme, chromeVisible)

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
            onBack = onBack,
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

private data class VisibleNote(
    val key: String,
    val document: NoteDocument,
    val itemIndex: Int = 0,
    val scrollOffset: Int = 0,

    val underlay: ReaderReturnLocation,
    val contextualReturn: Boolean = false,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ReaderContent(
    ready: ReaderState.Ready,
    settings: ReaderSettings,
    viewModel: ReaderViewModel,
    appSettings: AppSettings,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onShowChrome: () -> Unit,
    onBack: () -> Unit,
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
    var translationSelection by remember { mutableStateOf<BookSelection?>(null) }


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

    val activity = LocalActivity.current
    var brightness by remember { mutableStateOf<Float?>(null) }
    var brightnessVisibleUntil by remember { mutableLongStateOf(0L) }
    LaunchedEffect(settings.brightnessGestureEnabled) {
        if (!settings.brightnessGestureEnabled) {
            brightnessVisibleUntil = 0L
        }
    }

    val setBrightness: (Float?) -> Unit = { value ->
        activity?.window?.let { window ->
            brightness = value
            window.attributes = window.attributes.apply {
                screenBrightness = value
                    ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
    val currentBrightness = rememberUpdatedState(brightness)
    val brightnessHandlers = remember(activity) {
        BrightnessHandlers { delta ->
            val window = activity?.window ?: return@BrightnessHandlers
            val current = currentBrightness.value
                ?: window.attributes.screenBrightness.takeIf { it >= 0f }
                ?: 0.5f


            val updated = brightnessFromPosition(brightnessPosition(current) + delta)
            brightness = updated
            window.attributes = window.attributes.apply { screenBrightness = updated }
            brightnessVisibleUntil = System.currentTimeMillis() + 900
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


    DisposableEffect(activity, appSettings.keepScreenOn) {
        val window = activity?.window
        if (appSettings.keepScreenOn) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }


    val turnController = remember(ready.book.id) {
        VolumeTurnController(SystemClock::uptimeMillis)
    }
    val mainActivity = activity as? MainActivity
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

    val context = LocalContext.current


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


    val latestOnNote = rememberUpdatedState<(String, NoteDocument) -> Unit> { key, note ->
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
    }
    val latestOnNavigate = rememberUpdatedState<(Int) -> Unit> { itemIndex ->
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        navigateWithHistory(ReaderReturnLocation.Main(itemIndex))
    }
    val latestOnNavigateLinked = rememberUpdatedState<(LinkedDocumentTarget) -> Unit> { target ->
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        navigateWithHistory(
            ReaderReturnLocation.Linked(
                documentId = target.documentId,
                itemIndex = target.elementIndex,
            ),
        )
    }
    val footnotes = remember(ready) {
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {


        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { selection.space = it }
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
                onSeekFractionConsumed = { seekFraction = null },
                seekPosition = seekPosition,
                onSeekPositionConsumed = { seekPosition = null },
                onToggleChrome = {
                    onToggleChrome()
                    searchHighlight = null
                },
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
                    translationSelection = selectedRange
                    viewModel.requestContextualTranslation(selectedRange)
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
                brightness = brightness,
                visibleUntil = brightnessVisibleUntil,
                colors = colors,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        val bookmarked = liveBook?.bookmarks?.any { bookmark ->
            ready.bookmarkAnchor(bookmark)?.itemIndex in
                displayedIndex.intValue..(displayedIndex.intValue + viewModel.bookmarkWindow)
        } == true

        val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
        val fullPages = pagination?.takeIf { !it.partial }?.pages


        var lastFullPages by remember { mutableStateOf<List<BookPage>?>(null) }
        LaunchedEffect(fullPages) { if (fullPages != null) lastFullPages = fullPages }
        val searchPages = fullPages ?: lastFullPages

        BackHandler(enabled = selectedPanel != null) { selectedPanel = null }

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
                        currentChapter = ready.chapterAt(displayedIndex.intValue),
                        chapterStartPages = searchPages?.map { it.firstItemIndex }?.let { pageStarts ->
                            ready.chapterStarts.map { start ->
                                pageStarts.indexOfLast { it <= start }.coerceAtLeast(0)
                            }
                        },
                        section = section,
                        onChapterClick = { target ->
                            selectedPanel = null
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            when (target) {
                                is ReaderNavigationTarget.ReadingOrder -> navigateWithHistory(
                                    ReaderReturnLocation.Main(target.flatItemIndex),
                                )
                                is ReaderNavigationTarget.Linked -> navigateWithHistory(
                                    ReaderReturnLocation.Linked(target.target.documentId, target.target.elementIndex),
                                )
                            }
                        },
                        onBookmarkClick = { bookmark ->
                            ready.bookmarkAnchor(bookmark)?.let { anchor ->
                                selectedPanel = null
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                navigateWithHistory(ReaderReturnLocation.Main(anchor.itemIndex, charOffset = anchor.charOffset))
                            }
                        },
                        onRemoveBookmark = { viewModel.removeBookmark(it) },
                        onCopyQuote = { text ->
                            clipboard.setText(AnnotatedString(text))
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        },
                        onQuoteClick = { quote ->
                            ready.quoteRange(quote)?.let { range ->
                                selectedPanel = null
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                navigateWithHistory(ReaderReturnLocation.Main(
                                    range.start.itemIndex, charOffset = range.start.charOffset,
                                ))
                            }
                        },
                        onRemoveQuote = { viewModel.removeQuote(it) },
                        bookmarked = bookmarked,
                        onToggleBookmark = {
                            haptics.performHapticFeedback(
                                if (bookmarked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                            )
                            viewModel.toggleBookmarkAt(displayedIndex.intValue)
                        },
                    )
                }
            }
        }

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
            title = ready.book.title,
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
            panelFraction = { panelFraction.floatValue },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        )

        val currentChapter = ready.chapterAt(displayedIndex.intValue)

        val pageInfo = ReaderNavigationPolicy.completePagePosition(pagePosition.value, fullPages)


        val chapterStartPages = remember(fullPages, ready) {
            if (fullPages.isNullOrEmpty()) {
                null
            } else {
                ready.chapterStarts.map { start ->
                    fullPages.indexOfLast { page -> page.firstItemIndex <= start }.coerceAtLeast(0)
                }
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


            viewModel.rememberNavigationOrigin(currentReturnLocation(), expires = true)
            seek()
            return true
        }

        ReaderBottomBar(
            visible = chromeVisible && !searchVisible && selectedPanel == null,
            showReturnButton = navigationBackAvailable && linkedDocumentId == null &&
                noteToShow == null && !searchVisible && !selection.active,
            returnLabel = returnLabel,
            onReturn = ::navigateBackInBook,


            allowBackDismiss = !searchVisible && selectedPanel == null &&
                !menuExpanded && linkedDocumentId == null,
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
                        seekFraction = targetPage.toFloat() /
                            (pageInfo.second - 1).coerceAtLeast(1)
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
                        commitProgressSeek(changed = true) { seekFraction = pending }
                    }
                } else {
                    val targetPage = ReaderNavigationPolicy.progressTargetIndex(
                        fraction = f,
                        firstIndex = 0,
                        lastIndexInclusive = info.second - 1,
                    )
                    val currentPage = (livePagePosition.value ?: info.first.toFloat()).roundToInt()
                    commitProgressSeek(targetPage != currentPage) {
                        seekFraction = targetPage.toFloat() /
                            (info.second - 1).coerceAtLeast(1)
                    }
                }
            },
            settings = settings,
            appSettings = appSettings,
            brightness = brightness,
            onUpdate = { transform -> viewModel.updateSettings(transform) },
            onUpdateApp = { transform -> viewModel.updateAppSettings(transform) },
            onBrightnessChange = setBrightness,
            translationSettings = translationSettings,
            onSaveTranslationSettings = { updated -> viewModel.updateTranslationSettings { updated } },
            closeSignal = closeBottomPanelSignal,
            onSettingsOpen = {
                menuExpanded = false
                selectedPanel = null
                searchVisible = false
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (pagination == null) {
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
                    onSeekConsumed = { linkedDocumentSeek = null },
                    settings = settings,
                    appSettings = appSettings,
                    fontSize = settings.fontSizeSp,
                    colors = colors,
                    bookFonts = ready.bookFonts,
                    language = ready.language,
                    footnotes = footnotes,
                    showReturnButton = navigationBackAvailable,
                    returnLabel = returnLabel,
                    onReturn = ::navigateBackInBook,
                    onBack = {
                        if (navigationBackAvailable) {
                            navigateBackInBook()
                        } else {
                            linkedDocumentId = null
                            linkedDocumentItem = 0
                            linkedDocumentScrollOffset = 0
                            linkedDocumentSeek = null
                        }
                    },
                    onPositionChanged = { item, offset ->
                        linkedDocumentItem = item
                        linkedDocumentScrollOffset = offset
                    },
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
            onReturn = ::navigateBackInBook,
            onPositionChanged = { item, offset ->
                noteToShow = noteToShow?.let { current ->
                    if (current.key == note.key) {
                        current.copy(itemIndex = item, scrollOffset = offset)
                    } else {
                        current
                    }
                }
            },
            onDismiss = { noteToShow = null },
        )
    }

    translationSelection?.let { selectedRange ->
        ContextualTranslationResultSheet(
            state = translationState,
            onRetry = { viewModel.requestContextualTranslation(selectedRange) },
            onDismiss = {
                translationSelection = null
                viewModel.clearContextualTranslation()
            },
        )
    }
}


internal fun noteInitialLazyIndex(savedIndex: Int, elementCount: Int): Int =
    savedIndex.coerceIn(0, elementCount.coerceAtLeast(0))


internal fun shouldReturnToPreviousNote(
    contextualReturn: Boolean,
    navigationBackAvailable: Boolean,
): Boolean = contextualReturn && navigationBackAvailable


@Composable
private fun ReaderReturnAffordance(
    visible: Boolean,
    colors: ReaderColors,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val transition = remember { MutableTransitionState(false) }
    transition.targetState = visible
    AnimatedVisibility(
        visibleState = transition,
        modifier = modifier,
        enter = scaleIn(
            initialScale = 0.9f,
            animationSpec = keyframes {
                durationMillis = 180
                0.9f at 0
                1.025f at 100
                1f at 180
            },
        ) + fadeIn(tween(70)),
        exit = scaleOut(targetScale = 0.94f, animationSpec = tween(100)) + fadeOut(tween(100)),
    ) {


        Box(Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.padding(12.dp)) {
            ReaderReturnButton(colors = colors, onClick = onClick, label = label, enabled = visible)
        }
    }
}

@Composable
private fun ReaderReturnButton(
    colors: ReaderColors,
    onClick: () -> Unit,
    label: String,
    enabled: Boolean,
) {
    val shape = RoundedCornerShape(24.dp)


    Box(
        modifier = Modifier
            .dropShadow(
                shape,
                Shadow(radius = 6.dp, offset = DpOffset(0.dp, 2.dp), color = Color.Black.copy(alpha = 0.16f)),
            )
            .background(colors.chrome, shape)
            .clip(shape)
            .then(
                if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier.clearAndSetSemantics {},
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = colors.onChrome,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteSheet(
    noteKey: String,
    note: NoteDocument,
    initialItem: Int,
    initialScrollOffset: Int,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily>,
    language: String?,
    footnotes: FootnoteHandler?,
    systemBackReturnsToPreviousNote: Boolean,
    showReturnButton: Boolean,
    returnLabel: String,
    onReturn: () -> Unit,
    onPositionChanged: (itemIndex: Int, scrollOffset: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        contentColor = colors.text,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !systemBackReturnsToPreviousNote,
            shouldDismissOnClickOutside = true,
        ),
    ) {


        BackHandler(enabled = systemBackReturnsToPreviousNote, onBack = onReturn)


        key(noteKey) {
            val initialIndex = noteInitialLazyIndex(initialItem, note.elements.size)
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = initialIndex,
                initialFirstVisibleItemScrollOffset = initialScrollOffset.coerceAtLeast(0),
            )
            LaunchedEffect(noteKey, listState) {
                snapshotFlow {
                    listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                }.collect { (item, offset) -> onPositionChanged(item, offset) }
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()


                    .heightIn(max = sheetMaxContentHeight()),
            ) {
                val returnRightPadding = WindowInsets.navigationBars.asPaddingValues()
                    .calculateRightPadding(LayoutDirection.Ltr) + 16.dp
                val contentWidth = ReaderMetrics.contentWidth(maxWidth, settings.pageMargins)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 84.dp),
                ) {
                    item(key = "note-title") {
                        Text(
                            text = stringResource(R.string.reader_note_title),
                            style = MaterialTheme.typography.titleLarge.copy(color = colors.text),
                            modifier = Modifier.padding(
                                start = 24.dp,
                                end = 24.dp,
                                bottom = 12.dp,
                            ),
                        )
                    }
                    items(note.elements.size, key = { it }) { index ->
                        RenderPart(
                            element = note.elements[index],
                            textOverride = null,
                            isParagraphStart = true,
                            imageHeightPx = null,
                            settings = settings,
                            appSettings = appSettings,
                            fontSize = fontSize,
                            colors = colors,
                            contentWidth = contentWidth,
                            bookFonts = bookFonts,
                            language = language,
                            footnotes = footnotes,
                        )
                    }
                }
                ReaderReturnAffordance(
                    visible = showReturnButton,
                    colors = colors,
                    onClick = onReturn,
                    label = returnLabel,
                    modifier = Modifier
                        .align(AbsoluteAlignment.BottomRight)
                        .absolutePadding(right = returnRightPadding, bottom = 12.dp),
                )
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkedDocumentOverlay(
    document: ReaderLinkedDocument,
    initialItem: Int,
    initialScrollOffset: Int,
    seek: ReaderReturnLocation.Linked?,
    onSeekConsumed: () -> Unit,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily>,
    language: String?,
    footnotes: FootnoteHandler?,
    showReturnButton: Boolean,
    returnLabel: String,
    onReturn: () -> Unit,
    onBack: () -> Unit,
    onPositionChanged: (itemIndex: Int, scrollOffset: Int) -> Unit,
) {
    val initialIndex = if (document.items.isEmpty()) {
        0
    } else {
        initialItem.coerceIn(0, document.items.lastIndex)
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset.coerceAtLeast(0),
    )
    LaunchedEffect(document.id, seek) {
        val target = seek
        if (target != null && target.documentId == document.id && document.items.isNotEmpty()) {
            listState.scrollToItem(
                target.itemIndex.coerceIn(0, document.items.lastIndex),
                target.scrollOffset.coerceAtLeast(0),
            )
            onSeekConsumed()
        }
    }
    LaunchedEffect(document.id, listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (item, offset) -> onPositionChanged(item, offset) }
    }
    val stableInsets = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val returnRightPadding = stableInsets.calculateRightPadding(LayoutDirection.Ltr) + 16.dp
        val contentWidth = ReaderMetrics.contentWidth(maxWidth, settings.pageMargins)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = stableInsets.calculateTopPadding() + 76.dp,
                bottom = stableInsets.calculateBottomPadding() + 48.dp,
            ),
        ) {
            items(document.items.size, key = { it }) { index ->
                val readerItem = document.items[index]
                RenderPart(
                    element = readerItem.element,
                    textOverride = null,
                    isParagraphStart = true,
                    imageHeightPx = null,
                    settings = settings,
                    appSettings = appSettings,
                    fontSize = fontSize,
                    colors = colors,
                    contentWidth = contentWidth,
                    bookFonts = bookFonts,
                    language = language,
                    footnotes = footnotes,
                )
            }
        }

        Surface(
            color = colors.chrome,
            contentColor = colors.onChrome,
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = stableInsets.calculateTopPadding())
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.reader_back),
                    )
                }
                Text(
                    text = document.title ?: stringResource(R.string.reader_contents),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }

        ReaderReturnAffordance(
            visible = showReturnButton,
            colors = colors,
            onClick = onReturn,
            label = returnLabel,
            modifier = Modifier
                .align(AbsoluteAlignment.BottomRight)
                .absolutePadding(
                    right = returnRightPadding,
                    bottom = stableInsets.calculateBottomPadding() + 18.dp,
                ),
        )
    }
}


class FootnoteHandler(
    val notes: Map<String, NoteDocument>,
    val onNote: (key: String, note: NoteDocument) -> Unit,
    val linkTargets: Map<String, Int> = emptyMap(),
    val onNavigate: (Int) -> Unit = {},
    val linkedDocumentTargets: Map<String, LinkedDocumentTarget> = emptyMap(),
    val onNavigateLinked: (LinkedDocumentTarget) -> Unit = {},
) {


    internal val linkInteractionListener = LinkInteractionListener { link ->
        (link as? LinkAnnotation.Clickable)?.let { open(it.tag) }
    }


    fun handles(key: String): Boolean =
        key in notes || key in linkTargets || key in linkedDocumentTargets

    fun open(key: String) {
        val note = notes[key]
        if (note != null) {
            onNote(key, note)
            return
        }
        linkTargets[key]?.let {
            onNavigate(it)
            return
        }
        linkedDocumentTargets[key]?.let(onNavigateLinked)
    }
}


internal fun AnnotatedString.withFootnoteLinks(
    accent: Color,
    handler: FootnoteHandler?,
): AnnotatedString {
    val internalRefs = if (handler == null) {
        emptyList()
    } else {
        (
            getStringAnnotations(FOOTNOTE_TAG, 0, length) +
                getStringAnnotations(LINK_TAG, 0, length)
            ).filter { handler.handles(it.item) }
    }
    val externalRefs = getStringAnnotations(EXTERNAL_LINK_TAG, 0, length)
    if (internalRefs.isEmpty() && externalRefs.isEmpty()) return this

    val builder = AnnotatedString.Builder(this)
    val styles = TextLinkStyles(
        style = SpanStyle(
            color = accent,
            textDecoration = TextDecoration.None,
        ),
        pressedStyle = SpanStyle(
            color = accent,
            textDecoration = TextDecoration.None,
            background = accent.copy(alpha = 0.18f),
        ),
    )
    for (ref in internalRefs) {
        builder.addLink(
            LinkAnnotation.Clickable(
                tag = ref.item,
                styles = styles,
                linkInteractionListener = handler?.linkInteractionListener,
            ),
            ref.start,
            ref.end,
        )
    }
    for (ref in externalRefs) {
        builder.addLink(
            LinkAnnotation.Url(url = ref.item, styles = styles),
            ref.start,
            ref.end,
        )
    }
    return builder.toAnnotatedString()
}


internal fun AnnotatedString.withSearchHighlight(
    term: String?,
    highlight: Color,
): AnnotatedString {
    if (term.isNullOrBlank()) return this
    var builder: AnnotatedString.Builder? = null
    var index = text.indexOf(term, ignoreCase = true)
    while (index >= 0) {
        val target = builder ?: AnnotatedString.Builder(this).also { builder = it }
        target.addStyle(SpanStyle(background = highlight), index, index + term.length)
        index = text.indexOf(term, index + term.length, ignoreCase = true)
    }
    return builder?.toAnnotatedString() ?: this
}


@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PagedReader(
    ready: ReaderState.Ready,
    settings: ReaderSettings,
    appSettings: AppSettings,
    colors: ReaderColors,
    viewModel: ReaderViewModel,
    displayedIndex: MutableIntState,
    pagePosition: androidx.compose.runtime.MutableState<Pair<Int, Int>?>,
    livePagePosition: androidx.compose.runtime.MutableState<Float?>,
    seekFraction: Float?,
    onSeekFractionConsumed: () -> Unit,
    seekPosition: ReaderReturnLocation.Main?,
    onSeekPositionConsumed: () -> Unit,
    onToggleChrome: () -> Unit,
    brightnessHandlers: BrightnessHandlers,
    turnController: VolumeTurnController,
    footnotes: FootnoteHandler?,
    quoteRanges: List<BookSelection>,
    searchHighlight: String?,
    selection: SelectionController,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val liveBook by viewModel.book.collectAsStateWithLifecycle()


    DisposableEffect(Unit) {
        onDispose {
            pagePosition.value = null
            livePagePosition.value = null
        }
    }
    val density = LocalDensity.current
    val uiLayoutIsRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stableInsets = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
        val topPadding = stableInsets.calculateTopPadding() + 16.dp
        val bottomPadding = stableInsets.calculateBottomPadding() + 40.dp

        val contentWidthPx = with(density) {
            ReaderMetrics.contentWidth(maxWidth, settings.pageMargins).roundToPx()
        }
        val contentHeightPx = with(density) {
            (maxHeight - topPadding - bottomPadding).roundToPx()
        }

        val spec = remember(
            contentWidthPx,
            contentHeightPx,
            density.density,
            density.fontScale,
            settings,
            ready,
        ) {
            PaginationSpec(
                contentWidthPx, contentHeightPx, density, settings, settings.fontSizeSp,
                bookFonts = ready.bookFonts,
                embeddedFontSignature = ready.embeddedFontSignature,
                language = ready.language,
            )
        }
        LaunchedEffect(spec.key, ready) {


            val quickRange = ReaderNavigationPolicy.partialChapterRange(
                ready.chapterStarts,
                ready.items.size,
                viewModel.currentFlatIndex,
                settings.startChaptersOnNewPage,
            )
            val quick: (suspend () -> List<BookPage>)? = quickRange?.let { (from, to) ->
                { paginateBook(ready.items, measurer, spec, from, to) }
            }
            viewModel.ensurePagination(spec.key, settings, ready.items, quick) {
                paginateBook(ready.items, measurer, spec)
            }
        }

        val holder by viewModel.pagination.collectAsStateWithLifecycle()
        val current = holder
        if (current == null || current.pages.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
            return@BoxWithConstraints
        }


        val recomputing = current.key != spec.key || current.partial
        val renderSettings = if (current.key != spec.key) current.settings else settings

        key(current.key, current.partial) {


            val highlights = rememberReaderHighlights(
                controller = selection,
                quotes = quoteRanges,
                quoteColor = colors.quoteHighlight,
                selectionColor = colors.selection,
            )
            val pages = current.pages
            val realPageCount = pages.size


            val initialPage = pages.indexOfLast { page ->
                page.firstItemIndex < viewModel.currentFlatIndex ||
                    (
                        page.firstItemIndex == viewModel.currentFlatIndex &&
                            page.firstCharOffset <= viewModel.currentCharOffset
                        )
            }.coerceAtLeast(0)


            val extraPages = if (current.partial) 0 else 1
            val pagerState = rememberPagerState(initialPage = initialPage) {
                realPageCount + extraPages
            }
            val pageTurnAnimationEnabled = rememberUpdatedState(settings.pageTurnAnimationEnabled)

            suspend fun turnPage(targetPage: Int) {
                if (pageTurnAnimationEnabled.value) {
                    pagerState.animateScrollToPage(targetPage)
                } else {
                    pagerState.scrollToPage(targetPage)
                }
            }

            LaunchedEffect(settings.pageTurnAnimationEnabled, pagerState) {
                if (!settings.pageTurnAnimationEnabled && pagerState.isScrollInProgress) {
                    pagerState.scrollToPage(pagerState.targetPage)
                }
            }


            val chapterLastPage = remember(current) {
                val chapterOf = IntArray(realPageCount) { ready.chapterAt(pages[it].firstItemIndex) }
                val last = IntArray(realPageCount)
                for (i in realPageCount - 1 downTo 0) {
                    last[i] = if (i == realPageCount - 1 || chapterOf[i + 1] != chapterOf[i]) {
                        i
                    } else {
                        last[i + 1]
                    }
                }
                last
            }

            LaunchedEffect(pagerState) {
                snapshotFlow {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, (realPageCount - 1).coerceAtLeast(0).toFloat())
                }.collect { livePagePosition.value = it }
            }
            LaunchedEffect(pagerState, current.partial) {
                if (current.partial) {
                    snapshotFlow { pagerState.currentPage }
                        .drop(1)
                        .collect { page ->
                            pages.getOrNull(page)?.let {
                                viewModel.observeVisiblePosition(it.firstItemIndex, it.firstCharOffset)
                            }
                        }
                }
            }
            LaunchedEffect(pagerState) {
                var firstSettle = true
                snapshotFlow { pagerState.settledPage }.collect { settled ->
                    if (settled >= realPageCount) {

                        pagePosition.value = (realPageCount - 1) to realPageCount
                        viewModel.markFinished()
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        return@collect
                    }
                    if (current.partial) {


                        val flat = pages[settled].firstItemIndex
                        displayedIndex.intValue = flat
                        val preserveAnchor = ReaderNavigationPolicy.preservePositionOnSettle(
                            firstSettle, settled, initialPage,
                        )
                        firstSettle = false
                        if (!preserveAnchor) viewModel.saveProgress(flat, pages[settled].firstCharOffset)
                        return@collect
                    }
                    val flatIndex = pages[settled].firstItemIndex
                    displayedIndex.intValue = flatIndex
                    pagePosition.value = settled to realPageCount
                    val preserveAnchor = ReaderNavigationPolicy.preservePositionOnSettle(
                        firstSettle, settled, initialPage,
                    )
                    firstSettle = false
                    if (!preserveAnchor) viewModel.saveProgress(flatIndex, pages[settled].firstCharOffset)
                }
            }


            LaunchedEffect(pagerState, pages) {
                var initialChapter = -1
                var gestureTickedChapter = -1
                var lastTargetPage = -1
                snapshotFlow {
                    Triple(pagerState.targetPage, pagerState.isScrollInProgress, pagerState.currentPage)
                }.collect { (target, inProgress, current) ->
                    if (!inProgress) {
                        initialChapter = -1
                        gestureTickedChapter = -1
                        lastTargetPage = -1
                        return@collect
                    }

                    if (initialChapter == -1) {
                        initialChapter = pages.getOrNull(current)?.let {
                            ready.chapterAt(it.firstItemIndex)
                        } ?: -1
                        lastTargetPage = target
                    }

                    val page = pages.getOrNull(target) ?: return@collect
                    val chapter = ready.chapterAt(page.firstItemIndex)


                    val isStep = lastTargetPage != -1 && abs(target - lastTargetPage) <= 1
                    if (isStep && chapter != initialChapter && chapter != gestureTickedChapter) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        gestureTickedChapter = chapter
                    }

                    lastTargetPage = target
                }
            }
            LaunchedEffect(seekFraction, current.partial) {
                val fraction = seekFraction ?: return@LaunchedEffect
                if (!ReaderNavigationPolicy.canConsumeBookFractionSeek(current.partial)) {
                    return@LaunchedEffect
                }
                val page = (fraction * (realPageCount - 1)).roundToInt()
                    .coerceIn(0, realPageCount - 1)
                livePagePosition.value = page.toFloat()
                pagerState.scrollToPage(page)
                onSeekFractionConsumed()
            }
            LaunchedEffect(seekPosition) {
                val position = seekPosition ?: return@LaunchedEffect
                val item = position.flatItemIndex
                if (current.partial) {


                    if (!ReaderNavigationPolicy.partialHolderContainsTarget(
                            chapterStarts = ready.chapterStarts,
                            itemCount = ready.items.size,
                            partialFirstItem = pages.firstOrNull()?.firstItemIndex,
                            targetItem = item,
                        )
                    ) {
                        return@LaunchedEffect
                    }
                }
                val page = ReaderNavigationPolicy.pageIndexForLocation(pages, position)
                    ?: return@LaunchedEffect
                livePagePosition.value = page.toFloat()
                pagerState.scrollToPage(page)
                onSeekPositionConsumed()
            }
            LaunchedEffect(pagerState, turnController) {
                turnController.collectTurns { forward ->
                    val delta = if (forward) 1 else -1
                    turnPage(
                        (pagerState.currentPage + delta)
                            .coerceIn(0, realPageCount + extraPages - 1),
                    )
                }
            }


            DisposableEffect(selection, pagerState, realPageCount) {
                val mine = SelectionAutoAdvance(
                    step = { direction ->
                        val logicalDirection = ReaderProgression.selectionPageDelta(
                            direction,
                            ready.pageProgression,
                        )
                        turnPage(
                            (pagerState.currentPage + logicalDirection)
                                .coerceIn(0, (realPageCount - 1).coerceAtLeast(0)),
                        )
                    },
                    settle = { turnPage(pagerState.currentPage) },
                )
                selection.advance = mine
                selection.surfaceMoving = { pagerState.isScrollInProgress }
                onDispose {
                    if (selection.advance === mine) {
                        selection.advance = null
                        selection.surfaceMoving = { false }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                flingBehavior = if (settings.pageTurnAnimationEnabled) {
                    PagerDefaults.flingBehavior(state = pagerState)
                } else {
                    PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = snap())
                },
                reverseLayout = ReaderProgression.usesReversePagerLayout(
                    ready.pageProgression,
                    uiLayoutIsRtl = uiLayoutIsRtl,
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .readerGestures(
                        onTapLeft = {
                            scope.launch {
                                val delta = ReaderProgression.horizontalTapDelta(
                                    leftEdge = true,
                                    progression = ready.pageProgression,
                                )
                                turnPage(
                                    (pagerState.currentPage + delta)
                                        .coerceIn(0, realPageCount + extraPages - 1),
                                )
                            }
                        },
                        onTapRight = {
                            scope.launch {
                                val delta = ReaderProgression.horizontalTapDelta(
                                    leftEdge = false,
                                    progression = ready.pageProgression,
                                )
                                turnPage(
                                    (pagerState.currentPage + delta)
                                        .coerceIn(0, realPageCount + extraPages - 1),
                                )
                            }
                        },
                        onTapCenter = onToggleChrome,
                        edgeTapPagingEnabled = settings.edgeTapPagingEnabled,
                        brightnessGestureEnabled = settings.brightnessGestureEnabled,
                        brightnessHandlers = brightnessHandlers,
                    ),
            ) { pageIndex ->
                if (pageIndex < realPageCount) {
                    PageView(
                        page = pages[pageIndex],
                        settings = renderSettings,
                        appSettings = appSettings,
                        colors = colors,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding,
                        contentWidth = ReaderMetrics.contentWidth(maxWidth, renderSettings.pageMargins),
                        bookFonts = ready.bookFonts,
                        language = ready.language,
                        bookId = ready.book.id,
                        footnotes = footnotes,
                        searchHighlight = searchHighlight,
                        highlights = highlights,
                    )
                } else {
                    CompletionPage(
                        book = liveBook,
                        colors = colors,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topPadding),
                    )
                }
            }

            val shownPage = pagerState.currentPage
            if (settings.showPageCount && shownPage < realPageCount) {
                val footerText = if (settings.showChapterPagesLeft) {
                    val left = chapterLastPage[shownPage] - shownPage
                    if (left == 0) {
                        stringResource(R.string.reader_chapter_last_page)
                    } else {
                        stringResource(R.string.reader_chapter_pages_left, left)
                    }
                } else {
                    stringResource(R.string.reader_page_of, shownPage + 1, realPageCount)
                }
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = stableInsets.calculateBottomPadding() + 10.dp),
                )
            }
        }


        if (recomputing) {
            LoadingIndicator(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topPadding, end = 20.dp)
                    .size(28.dp),
            )
        }
    }
}

@Composable
private fun PageView(
    page: BookPage,
    settings: ReaderSettings,
    appSettings: AppSettings,
    colors: ReaderColors,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    contentWidth: androidx.compose.ui.unit.Dp,
    bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily>,
    language: String?,
    bookId: String,
    footnotes: FootnoteHandler?,
    searchHighlight: String?,
    highlights: ReaderHighlights,
) {
    val allowsVerticalScroll = page.parts.any(PagePart::allowsVerticalScroll)
    val overflowScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topPadding, bottom = bottomPadding)
            .then(
                if (allowsVerticalScroll) {


                    Modifier.verticalScroll(overflowScroll)
                } else {


                    Modifier.clipToBounds()
                },
            ),
    ) {
        page.parts.forEach { part ->
            val applyTopPadding = when (part.element) {
                is ContentElement.Paragraph, is ContentElement.Heading -> part.isParagraphStart
                is ContentElement.Table -> part.rowStart <= 0
                else -> true
            }
            val applyBottomPadding = when (val element = part.element) {
                is ContentElement.Paragraph ->
                    part.text == null || part.charEnd < 0 || part.charEnd >= element.text.length
                is ContentElement.Heading ->
                    part.text == null || part.charEnd < 0 || part.charEnd >= element.styledText.length
                is ContentElement.Table ->
                    part.rowEnd < 0 || part.rowEnd >= element.rows.size
                else -> true
            }
            RenderPart(
                element = part.element,
                textOverride = part.text,
                isParagraphStart = part.isParagraphStart,
                applyTopPadding = applyTopPadding,
                applyBottomPadding = applyBottomPadding,
                imageHeightPx = part.imageHeightPx,
                imageWidthPx = part.imageWidthPx,
                settings = settings,
                appSettings = appSettings,
                fontSize = settings.fontSizeSp,
                colors = colors,
                contentWidth = contentWidth,
                bookFonts = bookFonts,
                language = language,
                footnotes = footnotes,
                searchHighlight = searchHighlight,
                tableLayout = part.tableLayout,
                tableRowStart = part.rowStart,
                tableRowEnd = part.rowEnd,
                tableHeaderRepeated = part.headerRepeated,
                highlights = highlights,
                itemIndex = part.itemIndex,


                charStart = if (part.text != null) part.charStart.coerceAtLeast(0) else 0,
            )
        }
    }
}


class BrightnessHandlers(
    val onDelta: (Float) -> Unit,
)

@Composable
private fun Modifier.readerGestures(
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    edgeTapPagingEnabled: Boolean,
    brightnessGestureEnabled: Boolean,
    brightnessHandlers: BrightnessHandlers,
): Modifier {
    val currentOnTapLeft = rememberUpdatedState(onTapLeft)
    val currentOnTapRight = rememberUpdatedState(onTapRight)
    val currentOnTapCenter = rememberUpdatedState(onTapCenter)

    val tapModifier = Modifier.pointerInput(edgeTapPagingEnabled) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Final,
            )
            val tap = ReaderTapGesture(
                startX = down.position.x,
                startY = down.position.y,
                touchSlop = viewConfiguration.touchSlop,
            )
            tap.observe(1, down.position.x, down.position.y, down.isConsumed)
            var releasedX = down.position.x
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    tap.cancel()
                } else {
                    releasedX = change.position.x
                    tap.observe(
                        pointerCount = event.changes.size,
                        x = change.position.x,
                        y = change.position.y,
                        consumed = change.isConsumed,
                    )
                }
                if (event.changes.none { it.pressed }) {
                    break
                }
            }
            if (tap.canTap) {
                when (readerTapTarget(releasedX, size.width.toFloat(), edgeTapPagingEnabled)) {
                    ReaderTapTarget.LEFT -> currentOnTapLeft.value()
                    ReaderTapTarget.RIGHT -> currentOnTapRight.value()
                    ReaderTapTarget.CENTER -> currentOnTapCenter.value()
                    ReaderTapTarget.NONE -> Unit
                }
            }
        }
    }

    val brightnessModifier = if (brightnessGestureEnabled) {
        Modifier.pointerInput(brightnessHandlers) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                if (!canStartBrightnessGesture(
                        down.position.x,
                        size.width.toFloat(),
                        brightnessGestureEnabled,
                    )
                ) {
                    return@awaitEachGesture
                }

                val slop = viewConfiguration.touchSlop
                var dragging = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        break
                    }
                    if (event.changes.size > 1) {
                        break
                    }
                    if (change.isConsumed) {
                        break
                    }

                    val totalDx = change.position.x - down.position.x
                    val totalDy = change.position.y - down.position.y
                    if (!dragging) {
                        if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx) * 1.5f) {
                            dragging = true
                        } else if (abs(totalDx) > slop) {
                            break
                        }
                    }
                    if (dragging) {
                        val dy = change.position.y - change.previousPosition.y
                        brightnessHandlers.onDelta(-dy / (size.height * 0.7f))
                        change.consume()
                    }
                }
            }
        }
    } else {
        Modifier
    }

    return this.then(tapModifier).then(brightnessModifier)
}


@Composable
private fun BrightnessOverlay(
    brightness: Float?,
    visibleUntil: Long,
    colors: ReaderColors,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(visibleUntil) {
        if (visibleUntil == 0L) return@LaunchedEffect
        visible = true
        delay((visibleUntil - System.currentTimeMillis()).coerceAtLeast(0).milliseconds)
        visible = false
    }
    AnimatedVisibility(
        visible = visible && brightness != null,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            color = colors.chrome,
            contentColor = colors.onChrome,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.padding(start = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = colors.accent,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(brightnessPosition(brightness ?: 0f) * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}


@Composable
private fun RenderPart(
    element: ContentElement,
    textOverride: androidx.compose.ui.text.AnnotatedString?,
    isParagraphStart: Boolean,
    imageHeightPx: Int?,
    imageWidthPx: Int? = null,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    contentWidth: androidx.compose.ui.unit.Dp,
    bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily> = emptyMap(),
    language: String? = null,
    footnotes: FootnoteHandler? = null,
    searchHighlight: String? = null,
    highlights: ReaderHighlights? = null,
    itemIndex: Int = -1,
    charStart: Int = 0,
    tableLayout: TableLayout? = null,
    tableRowStart: Int = -1,
    tableRowEnd: Int = -1,
    tableHeaderRepeated: Boolean = false,
    applyTopPadding: Boolean = true,
    applyBottomPadding: Boolean = true,
) {
    val (topPadding, bottomPadding) = ReaderMetrics.verticalPaddings(element, fontSize)
    val effectiveTopPadding = if (applyTopPadding) topPadding else 0.dp
    val effectiveBottomPadding = if (applyBottomPadding) bottomPadding else 0.dp
    val density = LocalDensity.current
    val contentWidthPx = with(density) { contentWidth.roundToPx() }
    val (startInset, endInset) = ReaderMetrics.horizontalInsets(element, contentWidth, fontSize)
    val (leftInset, _) = ReaderMetrics.physicalHorizontalInsets(element, contentWidth, fontSize)
    val horizontalPadding = ReaderMetrics.horizontalPadding(settings.pageMargins)
    val leftPadding = horizontalPadding + leftInset
    val textWidthPx = with(density) {
        (contentWidthPx - startInset.roundToPx() - endInset.roundToPx()).coerceAtLeast(1)
    }
    val textWidth = with(density) { textWidthPx.toDp() }
    val invertImages = appSettings.autoInvertImages && appSettings.theme == AppTheme.OLED

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth()) {
            when (element) {
                is ContentElement.Paragraph, is ContentElement.Heading -> {
                    val rawText = if (element is ContentElement.Paragraph) {
                        textOverride ?: element.text
                    } else {
                        textOverride ?: (element as ContentElement.Heading).styledText
                    }
                    val defaultColor = if (element is ContentElement.Paragraph &&
                        element.style == ParagraphStyle.QUOTE
                    ) {
                        colors.secondaryText
                    } else {
                        colors.text
                    }
                    val decoratedText = remember(
                        rawText,
                        colors.accent,
                        footnotes,
                        searchHighlight,
                    ) {
                        rawText.withoutPublisherColors()
                            .withFootnoteLinks(colors.accent, footnotes)
                            .withSearchHighlight(
                                searchHighlight,
                                colors.accent.copy(alpha = 0.3f),
                            )
                    }
                    val bidiText = remember(decoratedText) { BidiLayoutText.of(decoratedText) }
                    val fragment = rememberTextFragment(
                        highlights,
                        itemIndex,
                        charStart,
                        rawText.length,
                        bidiText,
                    )
                    val textStyle = ReaderMetrics.textStyle(
                        element,
                        settings,
                        fontSize,
                        isParagraphStart,
                        bookFonts,
                        language,
                    ).copy(color = defaultColor)
                    Text(
                        text = bidiText.display,
                        style = textStyle,
                        onTextLayout = { fragment?.layout = it },
                        modifier = Modifier
                            .absolutePadding(
                                left = leftPadding,
                                top = effectiveTopPadding,
                                bottom = effectiveBottomPadding,
                            )
                            .width(textWidth)
                            .readerHighlights(fragment, highlights),
                        inlineContent = inlineImageContent(
                            text = bidiText.display,
                            availableWidthPx = textWidthPx,
                            fontSizePx = with(density) { textStyle.fontSize.toPx() },
                            invert = invertImages,
                        ),
                    )
                }

                is ContentElement.Image -> {
                    val maximumHeightPx = with(density) {
                        ReaderMetrics.maxImageHeight.roundToPx()
                    }
                    val imageSize = if (imageWidthPx != null && imageHeightPx != null) {
                        FlowImageSize(imageWidthPx, imageHeightPx)
                    } else {
                        flowImageSizePx(
                            element = element,
                            contentWidthPx = contentWidthPx,
                            fontSizePx = with(density) { fontSize.sp.toPx() },
                            maxHeightPx = maximumHeightPx,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .absolutePadding(
                                left = horizontalPadding,
                                top = topPadding,
                                bottom = bottomPadding,
                            )
                            .width(contentWidth),
                    ) {
                        AsyncImage(
                            model = File(element.path),
                            contentDescription = element.altText,
                            contentScale = if (element.heightEm != null &&
                                (element.widthFrac != null || element.widthEm != null)
                            ) ContentScale.FillBounds else ContentScale.Fit,
                            colorFilter = imageColorFilter(invertImages),
                            modifier = Modifier
                                .width(with(density) { imageSize.widthPx.toDp() })
                                .height(with(density) { imageSize.heightPx.toDp() }),
                        )
                    }
                }

                ContentElement.Divider -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topPadding, bottom = bottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalDivider(
                        color = colors.secondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.width(96.dp),
                    )
                }

                is ContentElement.Spacer -> Spacer(
                    Modifier.height(
                        ReaderMetrics.spacerHeight(element, fontSize) +
                            topPadding + bottomPadding,
                    ),
                )

                is ContentElement.Table -> {
                    val tableMeasurer = rememberTextMeasurer(cacheSize = 0)
                    val layout = tableLayout ?: remember(
                        element,
                        contentWidthPx,
                        density.density,
                        density.fontScale,
                        settings,
                        fontSize,
                        language,
                        bookFonts,
                    ) {
                        measureTableLayout(
                            element,
                            tableMeasurer,
                            density,
                            settings,
                            fontSize,
                            contentWidthPx,
                            language,
                            bookFonts,
                        )
                    }
                    TableBlock(
                        table = element,
                        layout = layout,
                        rowStart = if (tableRowStart >= 0) tableRowStart else 0,
                        rowEnd = if (tableRowEnd >= 0) tableRowEnd else element.rows.size,
                        headerRepeated = tableHeaderRepeated,
                        settings = settings,
                        fontSize = fontSize,
                        language = language,
                        bookFonts = bookFonts,
                        invertImages = invertImages,
                        footnotes = footnotes,
                        searchHighlight = searchHighlight,
                        colors = colors,
                        highlights = highlights,
                        itemIndex = itemIndex,
                        modifier = Modifier.absolutePadding(
                            left = horizontalPadding,
                            top = effectiveTopPadding,
                            bottom = effectiveBottomPadding,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemBarsEffect(theme: AppTheme, chromeVisible: Boolean) {
    val activity = LocalActivity.current
    val currentTheme by rememberUpdatedState(theme)
    val chromeScheme = MaterialTheme.colorScheme
    val colors = remember(theme, chromeScheme) {
        readerColors(theme, chromeScheme)
    }

    LaunchedEffect(theme, chromeVisible, colors) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !theme.isDark()
        controller.isAppearanceLightNavigationBars = !theme.isDark()
        window.statusBarColor = if (chromeVisible) {
            colors.chrome.toArgb()
        } else {
            colors.background.toArgb()
        }
        window.navigationBarColor = colors.background.toArgb()


        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            val controller = WindowCompat.getInsetsController(window, window.decorView)


            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = !currentTheme.isDark()
            controller.isAppearanceLightNavigationBars = !currentTheme.isDark()
        }
    }
}


@Composable
private fun TonalBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    colors: ReaderColors,
    onClick: () -> Unit,
    tint: Color = colors.onChrome,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.onChrome.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint)
    }
}

@Composable
private fun ReaderTopBar(
    visible: Boolean,
    title: String,
    author: String?,
    colors: ReaderColors,
    searchVisible: Boolean,
    panelSection: ReaderPanelSection? = null,
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onSectionSelected: (ReaderPanelSection) -> Unit,
    onBack: () -> Unit,
    onCloseSearch: () -> Unit,
    onClosePanel: () -> Unit = {},
    modifier: Modifier = Modifier,
    panelFraction: () -> Float = { 0f },
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchVisible) {
        if (searchVisible) focusRequester.requestFocus()
    }

    val overlayVisible = searchVisible || panelSection != null
    AnimatedVisibility(
        visible = visible || overlayVisible,
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        Surface(
            color = colors.chrome,
            contentColor = colors.onChrome,
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 4.dp,
            modifier = Modifier
                .graphicsLayer {

                    translationY = if (overlayVisible) 0f else -panelFraction() * size.height * 1.25f
                }
                .padding(WindowInsets.statusBars.asPaddingValues())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
        ) {
            AnimatedContent(
                targetState = overlayVisible,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 2 }).togetherWith(
                        fadeOut() + slideOutVertically { -it / 2 }
                    ).using(SizeTransform(clip = false))
                },
                label = "topBarContent",
            ) { overlayShown ->
                if (overlayShown && searchVisible) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        TonalBarButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back),
                            colors = colors,
                            onClick = onCloseSearch,
                        )
                        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.reader_search_placeholder),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.secondaryText,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onChrome),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onQueryChange("")
                                        focusRequester.requestFocus()
                                        keyboard?.show()
                                    },
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.reader_search_clear),
                                    tint = colors.secondaryText,
                                )
                            }
                        } else {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    }
                } else if (overlayShown && panelSection != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        TonalBarButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back),
                            colors = colors,
                            onClick = onClosePanel,
                        )
                        Text(
                            text = stringResource(when (panelSection) {
                                ReaderPanelSection.CONTENTS -> R.string.reader_contents
                                ReaderPanelSection.BOOKMARKS -> R.string.reader_bookmarks
                                ReaderPanelSection.QUOTES -> R.string.reader_quotes
                            }),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        TonalBarButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back),
                            colors = colors,
                            onClick = onBack,
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!author.isNullOrBlank()) {
                                Text(
                                    text = author,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box {
                            TonalBarButton(
                                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                contentDescription = stringResource(R.string.reader_contents),
                                colors = colors,
                                onClick = { onMenuExpandedChange(true) },
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { onMenuExpandedChange(false) },
                            ) {
                                listOf(
                                    ReaderPanelSection.CONTENTS to R.string.reader_contents,
                                    ReaderPanelSection.BOOKMARKS to R.string.reader_bookmarks,
                                    ReaderPanelSection.QUOTES to R.string.reader_quotes,
                                ).forEach { (section, label) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(label)) },
                                        onClick = {
                                            onMenuExpandedChange(false)
                                            onSectionSelected(section)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reader_search)) },
                                    onClick = {
                                        onMenuExpandedChange(false)
                                        onSearch()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

    }
}


private val chapterHeadPattern = Regex(
    """^((?:розділ|частина|глава|часть|раздел|том|книга|chapter|part|book)\s+[0-9ivxlcdm]+[.:)]?|\d+[.:)]?)\s+(.+)$""",
    RegexOption.IGNORE_CASE,
)


private fun splitChapterTitle(title: String): Pair<String, String?> {
    val cleaned = title.trim()
    val newline = cleaned.indexOf('\n')
    if (newline > 0) {
        val second = cleaned.substring(newline + 1).replace('\n', ' ').trim()
        return cleaned.take(newline).trim() to second.ifEmpty { null }
    }
    val boundary = Regex("""[.!?…]\s+""").find(cleaned)
    if (boundary != null) {
        val first = cleaned.substring(0, boundary.range.first + 1).trimEnd('.').trim()
        val second = cleaned.substring(boundary.range.last + 1).trim()
        if (second.isNotEmpty()) return first to second
    }
    chapterHeadPattern.matchEntire(cleaned)?.let { match ->
        return match.groupValues[1].trimEnd('.', ':', ')') to match.groupValues[2].trim()
    }
    return cleaned to null
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderBottomBar(
    visible: Boolean,
    showReturnButton: Boolean,
    returnLabel: String,
    onReturn: () -> Unit,
    allowBackDismiss: Boolean,
    colors: ReaderColors,
    panelFraction: androidx.compose.runtime.MutableFloatState,

    chapterStartPages: List<Int>?,

    totalPages: Int?,

    progressValuesReady: Boolean,
    currentChapter: Int,
    chapterLabel: String,
    livePagePosition: androidx.compose.runtime.State<Float?>,
    pageInfo: Pair<Int, Int>?,
    pendingSeekFraction: Float?,
    bookSegments: List<Float>,

    onSeekChapter: (Float) -> Boolean,
    onSeekBook: (Float) -> Boolean,
    settings: ReaderSettings,
    appSettings: AppSettings,
    brightness: Float?,
    onUpdate: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onUpdateApp: ((AppSettings) -> AppSettings) -> Unit,
    onBrightnessChange: (Float?) -> Unit,
    translationSettings: TranslationSettings,
    onSaveTranslationSettings: (TranslationSettings) -> Unit,
    closeSignal: Int,
    onSettingsOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp


    val halfPx = with(density) { (screenHeight * 0.48f).toPx() }
    val windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
    val statusTopPx = with(density) {
        WindowInsets.systemBarsIgnoringVisibility.asPaddingValues().calculateTopPadding().toPx()
    }
    val navBottomPx = with(density) {
        WindowInsets.systemBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding().toPx()
    }
    var barChromePx by remember { mutableFloatStateOf(with(density) { 190.dp.toPx() }) }
    val fullPx = (
        windowHeightPx - statusTopPx - navBottomPx -
            with(density) { 16.dp.toPx() } - barChromePx
        ).coerceAtLeast(halfPx)
    val panelMotion = remember(scope) { ReaderPanelMotion(scope) }
    val panelHeight = panelMotion.height
    val panelOpen = panelMotion.isOpen
    val showPanelContent by remember(panelMotion) {
        derivedStateOf { panelMotion.isOpen || panelMotion.height.value > 0.5f }
    }
    val showReturnAffordance by remember(panelMotion, density) {
        derivedStateOf { !panelMotion.isOpen && panelMotion.height.value <= with(density) { 12.dp.toPx() } }
    }
    var selectedSettingsCategoryIndex by rememberSaveable { mutableIntStateOf(0) }

    fun settlePanel(targetPx: Float) = panelMotion.animateTo(targetPx)


    BackHandler(enabled = allowBackDismiss && visible &&
        showPanelContent
    ) {
        settlePanel(0f)
    }

    fun settleWithVelocity(velocity: Float) {
        val position = panelHeight.value
        val anchors = listOf(0f, halfPx, fullPx)
        val target = when {

            velocity < -2500f -> fullPx
            velocity > 2500f -> 0f
            velocity < -400f -> anchors.filter { it > position + 1f }.minOrNull() ?: fullPx
            velocity > 400f -> anchors.filter { it < position - 1f }.maxOrNull() ?: 0f
            else -> anchors.minByOrNull { abs(it - position) } ?: 0f
        }
        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        settlePanel(target)
    }


    val panelDrag = Modifier.draggable(
        orientation = Orientation.Vertical,
        onDragStarted = { panelMotion.startDrag() },
        state = rememberDraggableState { delta ->
            panelMotion.snapTo((panelHeight.value - delta).coerceIn(0f, fullPx))
        },
        onDragStopped = { velocity -> settleWithVelocity(velocity) },
    )


    fun togglePanel() {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        if (panelMotion.isOpen) settlePanel(0f) else {
            onSettingsOpen()
            settlePanel(halfPx)
        }
    }

    LaunchedEffect(closeSignal) { if (closeSignal > 0) panelMotion.snapTo(0f) }


    LaunchedEffect(visible) {
        if (!visible) {
            panelMotion.snapTo(0f)
        }
    }


    LaunchedEffect(halfPx) {
        snapshotFlow { (panelHeight.value / halfPx).coerceIn(0f, 1f) }
            .collect { panelFraction.floatValue = it }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Column(
            modifier = Modifier
                .padding(
                    WindowInsets.systemBarsIgnoringVisibility.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ).asPaddingValues(),
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {


            ReaderReturnAffordance(


                visible = showReturnButton && showReturnAffordance,
                colors = colors,
                onClick = onReturn,
                label = returnLabel,
                modifier = Modifier
                    .align(AbsoluteAlignment.Right)


                    .absoluteOffset(x = 12.dp)
                    .zIndex(1f)
                    .graphicsLayer { translationY = panelHeight.value },
            )
            Surface(
                color = colors.chrome,
                contentColor = colors.onChrome,
                shape = RoundedCornerShape(30.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (panelHeight.value <= 0.5f) barChromePx = size.height.toFloat()
                    },
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {


                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .then(panelDrag)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                settlePanel(if (panelMotion.isOpen) 0f else halfPx)
                            },
                    ) {
                        Box(
                            Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(colors.onChrome.copy(alpha = 0.35f)),
                        )
                    }


                    if (showPanelContent) {
                        Box(Modifier.clipToBounds().layout { measurable, constraints ->
                            val height = panelHeight.value.roundToInt().coerceIn(0, constraints.maxHeight)
                            val placeable = measurable.measure(
                                constraints.copy(minHeight = height, maxHeight = height),
                            )
                            layout(placeable.width, height) { placeable.placeRelative(0, 0) }
                        }) {
                            ReaderSettingsControls(
                                    selectedCategoryIndex = selectedSettingsCategoryIndex,
                                    onCategorySelected = { selectedSettingsCategoryIndex = it },
                                    settings = settings,
                                    appSettings = appSettings,
                                    colors = colors,
                                    brightness = brightness,
                                    onUpdate = onUpdate,
                                    onUpdateApp = onUpdateApp,
                                    onBrightnessChange = onBrightnessChange,
                                    translationSettings = translationSettings,
                                    onSaveTranslationSettings = onSaveTranslationSettings,
                                )
                        }
                    }


                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(Modifier.width(48.dp))
                        val titleLines = remember(chapterLabel) { splitChapterTitle(chapterLabel) }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .then(panelDrag)
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = titleLines.first,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            titleLines.second?.let { secondLine ->


                                Text(
                                    text = secondLine.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText,
                                    letterSpacing = 1.2.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                    autoSize = TextAutoSize.StepBased(
                                        minFontSize = 7.sp,
                                        maxFontSize = MaterialTheme.typography.labelSmall.fontSize,
                                        stepSize = 0.5.sp,
                                    ),
                                )
                            }
                        }
                        TonalBarButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.reader_settings),
                            colors = colors,
                            onClick = { togglePanel() },
                            tint = if (panelOpen) {
                                colors.accent
                            } else {
                                colors.onChrome
                            },
                        )
                    }

                    Spacer(Modifier.height(10.dp))


                    ReaderProgressRows(
                        chapterStartPages = chapterStartPages,
                        totalPages = totalPages,
                        progressValuesReady = progressValuesReady,
                        currentChapter = currentChapter,
                        livePagePosition = livePagePosition,
                        pageInfo = pageInfo,
                        pendingSeekFraction = pendingSeekFraction,
                        bookSegments = bookSegments,
                        onSeekChapter = onSeekChapter,
                        onSeekBook = onSeekBook,
                        colors = colors,
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}


@Composable
private fun ReaderProgressRows(
    chapterStartPages: List<Int>?,
    totalPages: Int?,
    progressValuesReady: Boolean,
    currentChapter: Int,
    livePagePosition: androidx.compose.runtime.State<Float?>,
    pageInfo: Pair<Int, Int>?,
    pendingSeekFraction: Float?,
    bookSegments: List<Float>,
    onSeekChapter: (Float) -> Boolean,
    onSeekBook: (Float) -> Boolean,
    colors: ReaderColors,
) {
    val livePage = livePagePosition.value.takeIf { pageInfo != null }
    val bookFraction = pageInfo?.let { (page, total) ->
        if (total <= 1) 1f else (livePage ?: page.toFloat()) / (total - 1)
    } ?: (pendingSeekFraction ?: 0f)
    val chapterFraction = if (progressValuesReady && pageInfo != null && chapterStartPages != null) {
        val page = livePage ?: pageInfo.first.toFloat()
        val start = chapterStartPages.getOrElse(currentChapter) { 0 }
        val end = chapterStartPages.getOrNull(currentChapter + 1)?.minus(1) ?: pageInfo.second - 1
        if (end <= start) 1f else (page - start) / (end - start)
    } else 0f
    val chapterSpan = if (chapterStartPages != null && totalPages != null) {
        val startPage = chapterStartPages.getOrNull(currentChapter) ?: 0
        val endPage = chapterStartPages.getOrNull(currentChapter + 1)?.minus(1) ?: totalPages - 1
        (endPage - startPage).coerceAtLeast(0)
    } else null
    ProgressRow(
        label = stringResource(R.string.reader_track_chapter).uppercase(),
        fraction = chapterFraction.coerceIn(0f, 1f),
        onSeek = onSeekChapter,
        colors = colors,
        pagesLeftOf = chapterSpan?.let { span ->
            { f -> ((1f - f) * span).roundToInt() }
        },
        showValue = progressValuesReady,
    )
    Spacer(Modifier.height(6.dp))
    ProgressRow(
        label = stringResource(R.string.reader_track_book).uppercase(),
        labelWidth = 48.dp,
        valueWidth = 60.dp,
        fraction = bookFraction.coerceIn(0f, 1f),
        onSeek = onSeekBook,
        colors = colors,
        segments = bookSegments,
        pagesLeftOf = totalPages?.let { total ->
            { f -> ((1f - f) * (total - 1).coerceAtLeast(0)).roundToInt() }
        },
        showValue = progressValuesReady,
    )
}


@Composable
private fun ProgressRow(
    label: String,
    labelWidth: Dp = 72.dp,
    valueWidth: Dp = 84.dp,
    fraction: Float,

    onSeek: (Float) -> Boolean,
    colors: ReaderColors,
    segments: List<Float> = emptyList(),

    pagesLeftOf: ((Float) -> Int)? = null,

    showValue: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val shown = (dragValue ?: fraction).coerceIn(0f, 1f)


    LaunchedEffect(fraction, dragging, dragValue) {
        val held = dragValue
        if (!dragging && held != null) {
            if (abs(fraction - held) < 0.02f) {
                dragValue = null
            } else {
                delay(600.milliseconds)
                dragValue = null
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryText,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier.width(labelWidth),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val value = (offset.x / size.width).coerceIn(0f, 1f)
                        dragValue = value
                        if (onSeek(value)) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        } else {
                            dragValue = null
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragValue = (offset.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                            dragging = false
                            val committed = dragValue?.let(onSeek) == true
                            if (!committed) dragValue = null
                        },
                        onDragCancel = {
                            dragging = false
                            dragValue = null
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        val previous = dragValue ?: 0f
                        val updated = (previous + dragAmount / size.width).coerceIn(0f, 1f)
                        if ((updated * 100).roundToInt() != (previous * 100).roundToInt()) {
                            haptics.performHapticFeedback(
                                HapticFeedbackType.SegmentFrequentTick,
                            )
                        }
                        dragValue = updated
                    }
                },
        ) {
            val active = colors.accent
            val inactive = colors.secondaryText.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val trackHeight = 6.dp.toPx()
                val top = (size.height - trackHeight) / 2
                val radius = CornerRadius(trackHeight / 2)

                val minStep = 4.dp.toPx()
                val bounds = mutableListOf(0f)
                val raw = segments.filter { it > 0.001f && it < 0.999f }.distinct().sorted()
                var lastBound = 0f
                for (s in raw) {
                    if ((s - lastBound) * w >= minStep) {
                        bounds.add(s)
                        lastBound = s
                    }
                }
                if ((1f - lastBound) * w >= minStep || bounds.size == 1) {
                    bounds.add(1f)
                } else {
                    bounds[bounds.lastIndex] = 1f
                }

                val position = shown * w

                drawRoundRect(
                    color = inactive,
                    topLeft = Offset(0f, top),
                    size = Size(w, trackHeight),
                    cornerRadius = radius,
                )


                if (position > 0) {
                    drawRoundRect(
                        color = active,
                        topLeft = Offset(0f, top),
                        size = Size(position, trackHeight),
                        cornerRadius = radius,
                    )
                }


                val tickWidth = 1.dp.toPx()
                for (i in 1 until bounds.size - 1) {
                    val x = bounds[i] * w
                    drawRect(
                        color = colors.chrome.copy(alpha = 0.7f),
                        topLeft = Offset(x - tickWidth / 2, top),
                        size = Size(tickWidth, trackHeight)
                    )
                }


                val thumbWidth = 4.dp.toPx()
                val thumbHeight = 18.dp.toPx()
                val thumbX = position.coerceIn(thumbWidth / 2, w - thumbWidth / 2)
                drawRoundRect(
                    color = active,
                    topLeft = Offset(thumbX - thumbWidth / 2, (size.height - thumbHeight) / 2),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = CornerRadius(thumbWidth / 2),
                )
            }
        }
        val leftWord = stringResource(R.string.reader_percent_left)
        Text(
            text = buildAnnotatedString {
                if (!showValue) {
                    withStyle(SpanStyle(color = colors.secondaryText)) { append("…") }
                    return@buildAnnotatedString
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.onChrome)) {
                    append(
                        pagesLeftOf?.let { "${it(shown)}" }
                            ?: "${((1f - shown) * 100).roundToInt()}%",
                    )
                }
                withStyle(SpanStyle(color = colors.secondaryText)) {
                    append(" ")
                    append(leftWord)
                }
            },
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.sp,
                maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                stepSize = 0.5.sp,
            ),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(valueWidth),
        )
    }
}
