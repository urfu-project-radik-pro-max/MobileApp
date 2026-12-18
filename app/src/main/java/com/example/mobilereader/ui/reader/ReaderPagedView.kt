package com.example.mobilereader.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.mobilereader.R
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.ParagraphStyle
import com.example.mobilereader.ui.reader.selection.BookSelection
import com.example.mobilereader.ui.reader.selection.ReaderHighlights
import com.example.mobilereader.ui.reader.selection.SelectionAutoAdvance
import com.example.mobilereader.ui.reader.selection.SelectionController
import com.example.mobilereader.ui.reader.selection.readerHighlights
import com.example.mobilereader.ui.reader.selection.rememberReaderHighlights
import com.example.mobilereader.ui.reader.selection.rememberTextFragment
import java.io.File
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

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
internal fun PagedReader(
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
    onBookFinished: () -> Unit,
    brightnessHandlers: BrightnessHandlers,
    turnController: VolumeTurnController,
    footnotes: FootnoteHandler?,
    quoteRanges: List<BookSelection>,
    searchHighlight: String?,
    selection: SelectionController,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val currentOnBookFinished = rememberUpdatedState(onBookFinished)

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
    val footerStyle = MaterialTheme.typography.labelSmall
    val footerTextPadding = 10.dp
    val footerLineHeight = with(density) { footerStyle.lineHeight.toDp() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stableInsets = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
        val topPadding = stableInsets.calculateTopPadding() + 16.dp
        val bottomInset = stableInsets.calculateBottomPadding()
        val footerHeight = if (settings.showPageCount) {
            maxOf(40.dp, footerLineHeight + footerTextPadding * 2)
        } else {
            40.dp
        }
        val bottomPadding = bottomInset + footerHeight

        val contentWidthPx = with(density) {
            ReaderMetrics.contentWidth(maxWidth, settings.pageMargins).roundToPx()
        }
        val contentHeightPx = with(density) {
            (constraints.maxHeight - topPadding.roundToPx() - bottomPadding.roundToPx())
                .coerceAtLeast(1)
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
                contentWidthPx,
                contentHeightPx,
                density,
                settings,
                settings.fontSizeSp,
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

            val initialPage = remember(current.key, current.partial) {
                pages.indexOfLast { page ->
                    page.firstItemIndex < viewModel.currentFlatIndex ||
                        (
                            page.firstItemIndex == viewModel.currentFlatIndex &&
                                page.firstCharOffset <= viewModel.currentCharOffset
                            )
                }.coerceAtLeast(0)
            }

            val pagerState = rememberPagerState(initialPage = initialPage) {
                realPageCount
            }
            val pageTurnAnimationEnabled = rememberUpdatedState(settings.pageTurnAnimationEnabled)

            suspend fun turnPage(targetPage: Int) {
                if (pageTurnAnimationEnabled.value) {
                    pagerState.animateScrollToPage(targetPage)
                } else {
                    pagerState.scrollToPage(targetPage)
                }
            }

            fun finishBook() {
                viewModel.markFinished()
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                currentOnBookFinished.value()
            }

            suspend fun stepPage(delta: Int) {
                if (ReaderNavigationPolicy.isPastLastBookPage(
                        currentPage = pagerState.currentPage,
                        delta = delta,
                        pageCount = realPageCount,
                        partialPagination = current.partial,
                    )
                ) {
                    finishBook()
                    return
                }
                turnPage((pagerState.currentPage + delta).coerceIn(0, (realPageCount - 1).coerceAtLeast(0)))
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
            LaunchedEffect(pagerState, current.key, current.partial) {
                snapshotFlow { pagerState.currentPage }
                    .drop(1)
                    .collect { page ->
                        pages.getOrNull(page)?.let {
                            viewModel.observeVisiblePosition(it.firstItemIndex, it.firstCharOffset)
                        }
                    }
            }
            DisposableEffect(pagerState, current.key, current.partial) {
                onDispose {
                    val page = pagerState.currentPage
                    if (page != initialPage) {
                        pages.getOrNull(page)?.let {
                            viewModel.observeVisiblePosition(it.firstItemIndex, it.firstCharOffset)
                        }
                    }
                }
            }
            LaunchedEffect(pagerState) {
                var firstSettle = true
                snapshotFlow { pagerState.settledPage }.collect { settled ->
                    if (current.partial) {
                        val flat = pages[settled].firstItemIndex
                        displayedIndex.intValue = flat
                        val preserveAnchor = ReaderNavigationPolicy.preservePositionOnSettle(
                            firstSettle,
                            settled,
                            initialPage,
                        )
                        firstSettle = false
                        if (!preserveAnchor) viewModel.saveProgress(flat, pages[settled].firstCharOffset)
                        return@collect
                    }
                    val flatIndex = pages[settled].firstItemIndex
                    displayedIndex.intValue = flatIndex
                    pagePosition.value = settled to realPageCount
                    val preserveAnchor = ReaderNavigationPolicy.preservePositionOnSettle(
                        firstSettle,
                        settled,
                        initialPage,
                    )
                    firstSettle = false
                    if (!preserveAnchor) viewModel.saveProgress(flatIndex, pages[settled].firstCharOffset)
                    if (ReaderNavigationPolicy.isLastBookPage(settled, realPageCount, current.partial)) {
                        viewModel.markFinished()
                    }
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
                    stepPage(if (forward) 1 else -1)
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

            val endSwipeDragThresholdPx = with(density) { 48.dp.toPx() }
            val endSwipeFlingThresholdPx = with(density) { 24.dp.toPx() }
            val forwardSwipeSign = ReaderProgression.forwardSwipeSign(ready.pageProgression)
            val endOfBookSwipeConnection = remember(
                pagerState,
                realPageCount,
                current.partial,
                forwardSwipeSign,
                endSwipeDragThresholdPx,
                endSwipeFlingThresholdPx,
            ) {
                var overscrollPx = 0f
                var triggeredInGesture = false

                fun isSettledOnLastPage(): Boolean =
                    ReaderNavigationPolicy.isLastBookPage(
                        pageIndex = pagerState.settledPage,
                        pageCount = realPageCount,
                        partialPagination = current.partial,
                    ) && pagerState.currentPage == realPageCount - 1

                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (source != NestedScrollSource.UserInput || !isSettledOnLastPage()) {
                            overscrollPx = 0f
                            return Offset.Zero
                        }
                        val forwardDelta = available.x * forwardSwipeSign
                        if (forwardDelta > 0f) {
                            overscrollPx += forwardDelta
                            if (!triggeredInGesture && overscrollPx >= endSwipeDragThresholdPx) {
                                triggeredInGesture = true
                                overscrollPx = 0f
                                finishBook()
                            }
                        } else if (available.x != 0f) {
                            overscrollPx = 0f
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        if (!triggeredInGesture && isSettledOnLastPage() && overscrollPx >= endSwipeFlingThresholdPx) {
                            finishBook()
                        }
                        overscrollPx = 0f
                        triggeredInGesture = false
                        return Velocity.Zero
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
                    .nestedScroll(endOfBookSwipeConnection)
                    .readerGestures(
                        onTapLeft = {
                            scope.launch {
                                val delta = ReaderProgression.horizontalTapDelta(
                                    leftEdge = true,
                                    progression = ready.pageProgression,
                                )
                                stepPage(delta)
                            }
                        },
                        onTapRight = {
                            scope.launch {
                                val delta = ReaderProgression.horizontalTapDelta(
                                    leftEdge = false,
                                    progression = ready.pageProgression,
                                )
                                stepPage(delta)
                            }
                        },
                        onTapCenter = onToggleChrome,
                        edgeTapPagingEnabled = settings.edgeTapPagingEnabled,
                        brightnessGestureEnabled = settings.brightnessGestureEnabled,
                        brightnessHandlers = brightnessHandlers,
                    ),
            ) { pageIndex ->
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
            }

            val shownPage = pagerState.currentPage
            if (settings.showPageCount && shownPage < realPageCount) {
                val footerText = if (settings.showChapterPagesLeft) {
                    val left = chapterLastPage[shownPage] - shownPage
                    if (left == 0) {
                        stringResource(R.string.reader_chapter_last_page)
                    } else {
                        pluralStringResource(R.plurals.reader_chapter_pages_left, left, left)
                    }
                } else {
                    stringResource(R.string.reader_page_of, shownPage + 1, realPageCount)
                }
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(bottomPadding)
                        .background(colors.background),
                ) {
                    Text(
                        text = footerText,
                        style = footerStyle,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = bottomInset + footerTextPadding,
                        ),
                    )
                }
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
    topPadding: Dp,
    bottomPadding: Dp,
    contentWidth: Dp,
    bookFonts: Map<String, FontFamily>,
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
            .clipToBounds()
            .then(
                if (allowsVerticalScroll) {
                    Modifier.verticalScroll(overflowScroll)
                } else {
                    Modifier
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
internal fun BrightnessOverlay(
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
                val locale = LocalConfiguration.current.locales[0]
                val percentFormat = remember(locale) { NumberFormat.getPercentInstance(locale) }
                Text(
                    text = percentFormat.format(brightnessPosition(brightness ?: 0f))
                        .replace("\u00A0%", "%")
                        .replace("\u202F%", "%")
                        .replace(" %", "%"),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun RenderPart(
    element: ContentElement,
    textOverride: AnnotatedString?,
    isParagraphStart: Boolean,
    imageHeightPx: Int?,
    imageWidthPx: Int? = null,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    contentWidth: Dp,
    bookFonts: Map<String, FontFamily> = emptyMap(),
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
                        inlineContent = rememberInlineImageContent(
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
                        val probedAspectRatio by produceState<Float?>(
                            initialValue = cachedImageAspectRatio(element.path),
                            element.path,
                        ) {
                            if (value == null) {
                                value = withContext(Dispatchers.IO) {
                                    imageAspectRatio(element.path)
                                }
                            }
                        }
                        flowImageSizePx(
                            element = element,
                            contentWidthPx = contentWidthPx,
                            fontSizePx = with(density) { fontSize.sp.toPx() },
                            maxHeightPx = maximumHeightPx,
                            probeIfMissing = false,
                            aspectRatioOverride = probedAspectRatio,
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
                    val layout = if (tableLayout != null) {
                        tableLayout
                    } else {
                        val tableMeasurer = rememberTextMeasurer(cacheSize = 0)
                        val measured by produceState<TableLayout?>(
                            initialValue = null,
                            element,
                            contentWidthPx,
                            density.density,
                            density.fontScale,
                            settings,
                            fontSize,
                            language,
                            bookFonts,
                        ) {
                            value = withContext(Dispatchers.Default) {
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
                        }
                        measured ?: return@Box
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
