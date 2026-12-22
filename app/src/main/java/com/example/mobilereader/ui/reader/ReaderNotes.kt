package com.example.mobilereader.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.mobilereader.R
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.model.EXTERNAL_LINK_TAG
import com.example.mobilereader.data.model.FOOTNOTE_TAG
import com.example.mobilereader.data.model.LINK_TAG
import com.example.mobilereader.data.model.LinkedDocumentTarget
import com.example.mobilereader.data.model.NoteDocument

internal data class VisibleNote(
    val key: String,
    val document: NoteDocument,
    val itemIndex: Int = 0,
    val scrollOffset: Int = 0,
    val underlay: ReaderReturnLocation,
    val contextualReturn: Boolean = false,
)

internal fun noteInitialLazyIndex(savedIndex: Int, elementCount: Int): Int =
    savedIndex.coerceIn(0, elementCount.coerceAtLeast(0))

internal fun shouldReturnToPreviousNote(
    contextualReturn: Boolean,
    navigationBackAvailable: Boolean,
): Boolean = contextualReturn && navigationBackAvailable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteSheet(
    noteKey: String,
    note: NoteDocument,
    initialItem: Int,
    initialScrollOffset: Int,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    bookFonts: Map<String, FontFamily>,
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
                    item(key = "note-title", contentType = "note-title") {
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
                    items(
                        count = note.elements.size,
                        key = { it },
                        contentType = { index -> note.elements[index]::class },
                    ) { index ->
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
internal fun LinkedDocumentOverlay(
    document: ReaderLinkedDocument,
    initialItem: Int,
    initialScrollOffset: Int,
    seek: ReaderReturnLocation.Linked?,
    onSeekConsumed: () -> Unit,
    settings: ReaderSettings,
    appSettings: AppSettings,
    fontSize: Float,
    colors: ReaderColors,
    bookFonts: Map<String, FontFamily>,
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
            items(
                count = document.items.size,
                key = { it },
                contentType = { index -> document.items[index].element::class },
            ) { index ->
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
