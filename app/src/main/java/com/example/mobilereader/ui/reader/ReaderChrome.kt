package com.example.mobilereader.ui.reader

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import java.text.NumberFormat
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.mobilereader.R
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.TranslationSettings
import com.example.mobilereader.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun ReaderReturnAffordance(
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

@Composable
internal fun SystemBarsEffect(
    theme: AppTheme,
    chromeVisible: Boolean,
    active: Boolean = true,
) {
    val activity = LocalActivity.current
    val currentTheme by rememberUpdatedState(theme)
    val chromeScheme = MaterialTheme.colorScheme
    val colors = remember(theme, chromeScheme) {
        readerColors(theme, chromeScheme)
    }

    LaunchedEffect(theme, chromeVisible, colors, active) {
        if (!active) return@LaunchedEffect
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
internal fun TonalBarButton(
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
internal fun ReaderTopBar(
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
    onOpenTutorial: () -> Unit = {},
    highlighted: Boolean = false,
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
            border = if (highlighted) BorderStroke(2.dp, colors.accent) else null,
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
                                contentDescription = stringResource(R.string.reader_menu),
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
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reader_tutorial_menu_item)) },
                                    onClick = {
                                        onMenuExpandedChange(false)
                                        onOpenTutorial()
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
internal fun ReaderBottomBar(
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
    selectedSettingsCategoryIndex: Int,
    onSettingsCategorySelected: (Int) -> Unit,
    closeSignal: Int,
    onSettingsOpen: () -> Unit,
    onOpenProfileSettings: () -> Unit = {},
    tutorialPanelOpen: Boolean? = null,
    highlighted: Boolean = false,
    onBarHeightChanged: (Int) -> Unit = {},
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
    val defaultBarChromePx = with(density) { 190.dp.toPx() }
    val barChromePx = remember { floatArrayOf(defaultBarChromePx) }
    fun fullPx(): Float = (
        windowHeightPx - statusTopPx - navBottomPx -
            with(density) { 16.dp.toPx() } - barChromePx[0]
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

    fun settlePanel(targetPx: Float) = panelMotion.animateTo(targetPx)

    BackHandler(enabled = allowBackDismiss && visible &&
        showPanelContent
    ) {
        settlePanel(0f)
    }

    fun settleWithVelocity(velocity: Float) {
        val position = panelHeight.value
        val maxHeightPx = fullPx()
        val anchors = listOf(0f, halfPx, maxHeightPx)
        val target = when {
            velocity < -2500f -> maxHeightPx
            velocity > 2500f -> 0f
            velocity < -400f -> anchors.filter { it > position + 1f }.minOrNull() ?: maxHeightPx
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
            panelMotion.snapTo((panelHeight.value - delta).coerceIn(0f, fullPx()))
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

    val visibilityState = remember { MutableTransitionState(visible) }
    visibilityState.targetState = visible
    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState) {
        if (visibilityState.isIdle && !visibilityState.currentState) {
            panelMotion.snapTo(0f)
        }
    }

    LaunchedEffect(tutorialPanelOpen, halfPx) {
        when (tutorialPanelOpen) {
            true -> panelMotion.animateTo(halfPx)
            false -> panelMotion.animateTo(0f)
            null -> Unit
        }
    }

    LaunchedEffect(halfPx) {
        snapshotFlow { (panelHeight.value / halfPx).coerceIn(0f, 1f) }
            .collect { panelFraction.floatValue = it }
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Column(
            modifier = Modifier
                .onSizeChanged { onBarHeightChanged(it.height) }
                .padding(
                    WindowInsets.systemBarsIgnoringVisibility.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ).asPaddingValues(),
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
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
                border = if (highlighted) BorderStroke(2.dp, colors.accent) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (panelHeight.value <= 0.5f) barChromePx[0] = size.height.toFloat()
                    },
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    val handleDescription = stringResource(
                        if (panelMotion.isOpen) {
                            R.string.reader_settings_handle_close
                        } else {
                            R.string.reader_settings_handle_open
                        },
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .then(panelDrag)
                            .semantics {
                                contentDescription = handleDescription
                                role = Role.Button
                            }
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
                                    onCategorySelected = onSettingsCategorySelected,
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
                        TonalBarButton(
                            icon = Icons.Rounded.Person,
                            contentDescription = stringResource(R.string.reader_profile_settings),
                            colors = colors,
                            onClick = onOpenProfileSettings,
                        )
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
                            val locale = LocalConfiguration.current.locales[0]
                            titleLines.second?.let { secondLine ->
                                Text(
                                    text = secondLine.uppercase(locale),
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
    val locale = LocalConfiguration.current.locales[0]
    ProgressRow(
        label = stringResource(R.string.reader_track_chapter).uppercase(locale),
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
        label = stringResource(R.string.reader_track_book).uppercase(locale),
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
    val currentOnSeek by rememberUpdatedState(onSeek)
    val normalizedSegments = remember(segments) {
        segments.filter { it > 0.001f && it < 0.999f }.distinct().sorted()
    }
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
                        if (currentOnSeek(value)) {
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
                            val committed = dragValue?.let(currentOnSeek) == true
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
            val tickColor = colors.chrome.copy(alpha = 0.7f)
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val trackHeight = 6.dp.toPx()
                        val top = (size.height - trackHeight) / 2
                        val radius = CornerRadius(trackHeight / 2)
                        val minStep = 4.dp.toPx()
                        val bounds = mutableListOf(0f)
                        var lastBound = 0f
                        for (s in normalizedSegments) {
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
                        val tickWidth = 1.dp.toPx()
                        val thumbWidth = 4.dp.toPx()
                        val thumbHeight = 18.dp.toPx()
                        val thumbTop = (size.height - thumbHeight) / 2

                        onDrawBehind {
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
                            for (i in 1 until bounds.size - 1) {
                                val x = bounds[i] * w
                                drawRect(
                                    color = tickColor,
                                    topLeft = Offset(x - tickWidth / 2, top),
                                    size = Size(tickWidth, trackHeight),
                                )
                            }
                            val thumbX = position.coerceIn(thumbWidth / 2, w - thumbWidth / 2)
                            drawRoundRect(
                                color = active,
                                topLeft = Offset(thumbX - thumbWidth / 2, thumbTop),
                                size = Size(thumbWidth, thumbHeight),
                                cornerRadius = CornerRadius(thumbWidth / 2),
                            )
                        }
                    },
            )
        }
        val locale = LocalConfiguration.current.locales[0]
        val integerFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
        val percentFormat = remember(locale) { NumberFormat.getPercentInstance(locale) }
        val remainingTemplate = stringResource(R.string.reader_percent_left, "\u0000")
        val placeholderIndex = remainingTemplate.indexOf('\u0000')
        Text(
            text = buildAnnotatedString {
                if (!showValue) {
                    withStyle(SpanStyle(color = colors.secondaryText)) { append("…") }
                    return@buildAnnotatedString
                }
                val formattedValue = pagesLeftOf?.let { integerFormat.format(it(shown)) }
                    ?: percentFormat.format(1f - shown)
                        .replace("\u00A0%", "%")
                        .replace("\u202F%", "%")
                        .replace(" %", "%")
                if (placeholderIndex >= 0) {
                    val prefix = remainingTemplate.substring(0, placeholderIndex)
                    val suffix = remainingTemplate.substring(placeholderIndex + 1)
                    if (prefix.isNotEmpty()) {
                        withStyle(SpanStyle(color = colors.secondaryText)) { append(prefix) }
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.onChrome)) {
                        append(formattedValue)
                    }
                    if (suffix.isNotEmpty()) {
                        withStyle(SpanStyle(color = colors.secondaryText)) { append(suffix) }
                    }
                } else {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.onChrome)) {
                        append(formattedValue)
                    }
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
