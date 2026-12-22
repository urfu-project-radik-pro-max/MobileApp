package com.example.mobilereader.ui.reader

import android.graphics.BitmapFactory
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.model.ContentElement
import kotlinx.coroutines.yield
import kotlin.math.min
import kotlin.math.roundToInt


class PagePart(
    val itemIndex: Int,
    val element: ContentElement,

    val text: AnnotatedString? = null,

    val isParagraphStart: Boolean = true,

    val imageHeightPx: Int? = null,
    val imageWidthPx: Int? = null,

    val charStart: Int = -1,
    val charEnd: Int = -1,

    val rowStart: Int = -1,
    val rowEnd: Int = -1,
    val tableLayout: TableLayout? = null,

    val headerRepeated: Boolean = false,

    val allowsVerticalScroll: Boolean = false,
)

class BookPage(
    val parts: List<PagePart>,

    val firstItemIndex: Int,


    val firstCharOffset: Int = 0,
)


const val LAYOUT_ENGINE_VERSION = 18

internal data class MeasuredParagraphLayout(
    val lineCount: Int,
    val heightPx: Int,
    val lineBottom: (Int) -> Float,
    val lineEnd: (Int) -> Int,
)

internal data class ParagraphPageFit(
    val sliceEnd: Int,
    val nextCharOffset: Int,
    val heightPx: Int,
    val completesElement: Boolean,
)

internal inline fun fitParagraphSlice(
    fullText: AnnotatedString,
    charOffset: Int,
    bidiText: BidiLayoutText,
    fullLayout: MeasuredParagraphLayout,
    availableHeightPx: Int,
    bottomPaddingPx: Int,
    canBreakPage: Boolean,
    measureSlice: (AnnotatedString) -> Int,
): ParagraphPageFit? {
    if (fullLayout.heightPx + bottomPaddingPx <= availableHeightPx) {
        return ParagraphPageFit(
            sliceEnd = fullText.length,
            nextCharOffset = fullText.length,
            heightPx = fullLayout.heightPx,
            completesElement = true,
        )
    }
    if (fullLayout.lineCount <= 1) {
        return if (canBreakPage) {
            null
        } else {
            ParagraphPageFit(
                sliceEnd = fullText.length,
                nextCharOffset = fullText.length,
                heightPx = fullLayout.heightPx,
                completesElement = true,
            )
        }
    }
    if (availableHeightPx <= 0 || fullLayout.lineBottom(0) > availableHeightPx) {
        if (canBreakPage) return null
    }

    var endLine = 0
    while (endLine + 1 < fullLayout.lineCount &&
        fullLayout.lineBottom(endLine + 1) <= availableHeightPx
    ) {
        endLine++
    }

    while (endLine >= 0) {
        if (endLine == fullLayout.lineCount - 1) {
            endLine--
            continue
        }
        val rawEnd = (charOffset + bidiText.sourceOffset(fullLayout.lineEnd(endLine)))
            .coerceIn(charOffset, fullText.length)
        if (rawEnd <= charOffset) {
            endLine--
            continue
        }
        val completesElement = rawEnd >= fullText.length
        var sliceEnd = rawEnd
        if (!completesElement) {
            while (sliceEnd > charOffset &&
                (fullText.text[sliceEnd - 1] == '\n' || fullText.text[sliceEnd - 1] == '\r')
            ) {
                sliceEnd--
            }
        }
        val sliceHeightPx = if (sliceEnd == fullText.length) {
            fullLayout.heightPx
        } else {
            measureSlice(fullText.subSequence(charOffset, sliceEnd))
        }
        val endingPaddingPx = if (completesElement) bottomPaddingPx else 0
        if (sliceHeightPx + endingPaddingPx <= availableHeightPx) {
            return ParagraphPageFit(
                sliceEnd = sliceEnd,
                nextCharOffset = rawEnd,
                heightPx = sliceHeightPx,
                completesElement = completesElement,
            )
        }
        endLine--
    }

    if (canBreakPage) return null

    var rawEnd = (charOffset + bidiText.sourceOffset(fullLayout.lineEnd(0)))
        .coerceIn(charOffset, fullText.length)
    if (rawEnd <= charOffset) {
        val nextCodePoint = fullText.text.codePointAt(charOffset)
        rawEnd = (charOffset + Character.charCount(nextCodePoint))
            .coerceAtMost(fullText.length)
    }
    val completesElement = rawEnd >= fullText.length
    var sliceEnd = rawEnd
    if (!completesElement) {
        while (sliceEnd > charOffset &&
            (fullText.text[sliceEnd - 1] == '\n' || fullText.text[sliceEnd - 1] == '\r')
        ) {
            sliceEnd--
        }
    }
    val sliceHeightPx = if (sliceEnd == fullText.length) {
        fullLayout.heightPx
    } else {
        measureSlice(fullText.subSequence(charOffset, sliceEnd))
    }
    return ParagraphPageFit(
        sliceEnd = sliceEnd,
        nextCharOffset = rawEnd,
        heightPx = sliceHeightPx,
        completesElement = completesElement,
    )
}

class PaginationSpec(
    val contentWidthPx: Int,
    val contentHeightPx: Int,
    val density: Density,
    settings: ReaderSettings,
    val fontSize: Float,

    val bookFonts: Map<String, androidx.compose.ui.text.font.FontFamily> = emptyMap(),

    val embeddedFontSignature: String = "",

    val language: String? = null,
) {
    val settings: ReaderSettings = settings

    val key: String =
        "e$LAYOUT_ENGINE_VERSION | $contentWidthPx x $contentHeightPx | " +
            "$fontSize | ${settings.lineHeight} | " +
            "density=${density.density.toBits()}/${density.fontScale.toBits()} | " +
            "${settings.font} | " +
            "margins=${settings.pageMargins.name} | " +
            "centerHeadings=${settings.centerHeadings} | " +
            "${settings.startChaptersOnNewPage} | " +
            "lang=$language | " +
            "embeddedFonts=$embeddedFontSignature"
}


suspend fun paginateBook(
    items: List<ReaderItem>,
    measurer: TextMeasurer,
    spec: PaginationSpec,
    fromIndex: Int = 0,
    toIndex: Int = items.size,
): List<BookPage> {
    val pages = mutableListOf<BookPage>()
    var parts = mutableListOf<PagePart>()
    var usedHeightPx = 0
    var firstItemIndex = 0
    var firstCharOffset = 0

    fun closePage() {
        if (parts.isNotEmpty()) {
            pages += BookPage(parts.toList(), firstItemIndex, firstCharOffset)
            parts = mutableListOf()
        }
        usedHeightPx = 0
    }

    fun addPart(part: PagePart, heightPx: Int, itemIndex: Int, charOffset: Int = 0) {
        if (parts.isEmpty()) {
            firstItemIndex = itemIndex
            firstCharOffset = charOffset
        }
        parts += part
        usedHeightPx += heightPx
    }

    with(spec.density) {
        val fontSizePx = spec.fontSize.sp.toPx()
        val maxImageHeightPx = ReaderMetrics.maxImageHeight.roundToPx()
        val contentWidthPx = spec.contentWidthPx.coerceAtLeast(1)

        for (index in fromIndex.coerceAtLeast(0) until toIndex.coerceAtMost(items.size)) {
            if (index % 32 == 0) yield()
            val item = items[index]
            if (spec.settings.startChaptersOnNewPage &&
                index > 0 &&
                item.chapterIndex != items[index - 1].chapterIndex &&
                parts.isNotEmpty()
            ) {
                closePage()
            }

            val element = item.element
            val (topPadding, bottomPadding) = ReaderMetrics.verticalPaddings(
                element,
                spec.fontSize,
            )
            val topPaddingPx = topPadding.roundToPx()
            val bottomPaddingPx = bottomPadding.roundToPx()

            when (element) {
                is ContentElement.Paragraph, is ContentElement.Heading -> {
                    val fullText = when (element) {
                        is ContentElement.Paragraph -> element.text
                        is ContentElement.Heading -> element.styledText
                    }
                    val (startInset, endInset) = ReaderMetrics.horizontalInsets(
                        element,
                        contentWidthPx.toDp(),
                        spec.fontSize,
                    )
                    val textWidthPx = (contentWidthPx -
                        startInset.roundToPx() - endInset.roundToPx()).coerceAtLeast(1)

                    fun measureText(display: AnnotatedString, style: TextStyle): TextLayoutResult =
                        measurer.measure(
                            text = display,
                            style = style,
                            constraints = Constraints.fixedWidth(textWidthPx),
                            layoutDirection = LayoutDirection.Ltr,
                            density = spec.density,
                            placeholders = inlineImagePlaceholders(
                                text = display,
                                availableWidthPx = textWidthPx,
                                fontSizePx = style.fontSize.toPx(),
                            ),
                        )

                    if (fullText.isEmpty()) {
                        val textStyle = ReaderMetrics.textStyle(
                            element,
                            spec.settings,
                            spec.fontSize,
                            isParagraphStart = true,
                            bookFonts = spec.bookFonts,
                            language = spec.language,
                        )
                        val emptyLayout = measureText(fullText, textStyle)
                        val emptyHeightPx = topPaddingPx + emptyLayout.size.height + bottomPaddingPx
                        if (emptyHeightPx > spec.contentHeightPx - usedHeightPx &&
                            parts.isNotEmpty()
                        ) {
                            closePage()
                        }
                        addPart(
                            PagePart(
                                itemIndex = index,
                                element = element,
                                text = fullText,
                                charStart = 0,
                                charEnd = 0,
                                allowsVerticalScroll = emptyHeightPx > spec.contentHeightPx,
                            ),
                            emptyHeightPx,
                            index,
                        )
                        continue
                    }

                    var charOffset = 0
                    while (charOffset < fullText.length) {
                        val fragment = fullText.subSequence(charOffset, fullText.length)
                        val bidiText = BidiLayoutText.of(fragment)
                        val paragraphStart = charOffset == 0
                        val textStyle = ReaderMetrics.textStyle(
                            element,
                            spec.settings,
                            spec.fontSize,
                            isParagraphStart = paragraphStart,
                            bookFonts = spec.bookFonts,
                            language = spec.language,
                        )
                        val layout = measureText(bidiText.display, textStyle)
                        val firstPaddingPx = if (paragraphStart) topPaddingPx else 0
                        val availableHeightPx = spec.contentHeightPx -
                            usedHeightPx - firstPaddingPx
                        val fit = fitParagraphSlice(
                            fullText = fullText,
                            charOffset = charOffset,
                            bidiText = bidiText,
                            fullLayout = MeasuredParagraphLayout(
                                lineCount = layout.lineCount,
                                heightPx = layout.size.height,
                                lineBottom = layout::getLineBottom,
                                lineEnd = layout::getLineEnd,
                            ),
                            availableHeightPx = availableHeightPx,
                            bottomPaddingPx = bottomPaddingPx,
                            canBreakPage = parts.isNotEmpty(),
                            measureSlice = { slice ->
                                measureText(BidiLayoutText.of(slice).display, textStyle).size.height
                            },
                        )
                        if (fit == null) {
                            closePage()
                            continue
                        }
                        val endingPaddingPx = if (fit.completesElement) bottomPaddingPx else 0
                        val totalHeightPx = firstPaddingPx + fit.heightPx + endingPaddingPx
                        addPart(
                            PagePart(
                                itemIndex = index,
                                element = element,
                                text = fullText.subSequence(charOffset, fit.sliceEnd),
                                isParagraphStart = paragraphStart,
                                charStart = charOffset,
                                charEnd = fit.sliceEnd,
                                allowsVerticalScroll = totalHeightPx > spec.contentHeightPx,
                            ),
                            totalHeightPx,
                            index,
                            charOffset,
                        )
                        charOffset = fit.nextCharOffset
                        if (charOffset < fullText.length) closePage()
                    }
                }

                is ContentElement.Image -> {
                    val paddingPx = topPaddingPx + bottomPaddingPx
                    val imageSize = flowImageSizePx(
                        element = element,
                        contentWidthPx = contentWidthPx,
                        fontSizePx = fontSizePx,
                        maxHeightPx = min(maxImageHeightPx,
                            (spec.contentHeightPx - paddingPx).coerceAtLeast(1)),
                    )
                    if (imageSize.heightPx + paddingPx > spec.contentHeightPx - usedHeightPx &&
                        parts.isNotEmpty()
                    ) {
                        closePage()
                    }
                    addPart(
                        PagePart(
                            itemIndex = index,
                            element = element,
                            imageHeightPx = imageSize.heightPx,
                            imageWidthPx = imageSize.widthPx,
                        ),
                        imageSize.heightPx + paddingPx,
                        index,
                    )
                }

                is ContentElement.Table -> {
                    if (element.rows.isEmpty()) {
                        addPart(PagePart(index, element, rowStart = 0, rowEnd = 0),
                            topPaddingPx + bottomPaddingPx, index)
                        continue
                    }
                    val tableLayout = measureTableLayout(
                        element,
                        measurer,
                        spec.density,
                        spec.settings,
                        spec.fontSize,
                        contentWidthPx,
                        spec.language,
                        spec.bookFonts,
                    )
                    var startRow = 0
                    while (startRow < element.rows.size) {
                        val firstPaddingPx = if (startRow == 0) topPaddingPx else 0
                        val remainingHeightPx = spec.contentHeightPx -
                            usedHeightPx - firstPaddingPx
                        var endRow = TableGrid.rowsThatFit(
                            tableLayout.rowHeightsPx,
                            tableLayout.grid.noBreakAfterRow,
                            startRow,
                            remainingHeightPx,
                        )
                        if (endRow == startRow && parts.isNotEmpty()) {
                            closePage()
                            continue
                        }
                        if (endRow == startRow) {
                            endRow = firstUnbreakableTableGroupEnd(
                                startRow,
                                element.rows.size,
                                tableLayout.grid.noBreakAfterRow,
                            )
                        }
                        val finalPaddingPx =
                            if (endRow == element.rows.size) bottomPaddingPx else 0
                        val rowHeightPx = (startRow until endRow)
                            .sumOf { row -> tableLayout.rowHeightsPx[row] }
                        val partHeightPx = firstPaddingPx + rowHeightPx + finalPaddingPx
                        if (partHeightPx > spec.contentHeightPx - usedHeightPx &&
                            parts.isNotEmpty()
                        ) {
                            closePage()
                            continue
                        }
                        val tableCharStart = element.rowCharStart(startRow)
                        val tableCharEnd = element.rowCharStart(endRow)
                        addPart(
                            PagePart(
                                itemIndex = index,
                                element = element,
                                rowStart = startRow,
                                rowEnd = endRow,
                                tableLayout = tableLayout,
                                charStart = tableCharStart,
                                charEnd = tableCharEnd,
                                allowsVerticalScroll = partHeightPx > spec.contentHeightPx,
                            ),
                            partHeightPx,
                            index,
                            tableCharStart,
                        )
                        startRow = endRow
                        if (startRow < element.rows.size) closePage()
                    }
                }

                ContentElement.Divider, is ContentElement.Spacer -> {
                    val contentHeightPx = when (element) {
                        ContentElement.Divider -> ReaderMetrics.dividerHeight.roundToPx()
                        is ContentElement.Spacer ->
                            ReaderMetrics.spacerHeight(element, spec.fontSize).roundToPx()
                    }
                    val partHeightPx = contentHeightPx + topPaddingPx + bottomPaddingPx
                    if (partHeightPx > spec.contentHeightPx - usedHeightPx &&
                        parts.isNotEmpty()
                    ) {
                        closePage()
                    }
                    addPart(PagePart(index, element), partHeightPx, index)
                }
            }
        }
    }

    closePage()
    return pages
}

internal fun firstUnbreakableTableGroupEnd(
    startRow: Int,
    rowCount: Int,
    noBreakAfterRow: BooleanArray,
): Int {
    if (rowCount <= 0) return 0
    var end = (startRow.coerceIn(0, rowCount - 1) + 1).coerceAtMost(rowCount)
    while (end < rowCount && noBreakAfterRow.getOrElse(end - 1) { false }) end++
    return end
}


internal data class FlowImageSize(val widthPx: Int, val heightPx: Int)

internal fun flowImageSizePx(
    element: ContentElement.Image,
    contentWidthPx: Int,
    fontSizePx: Float,
    maxHeightPx: Int,
    probeIfMissing: Boolean = true,
    aspectRatioOverride: Float? = null,
): FlowImageSize {
    val availableWidth = contentWidthPx.coerceAtLeast(1)
    val availableHeight = maxHeightPx.coerceAtLeast(1)
    val heightPerWidth = aspectRatioOverride
        ?: (if (probeIfMissing) imageAspectRatio(element.path) else cachedImageAspectRatio(element.path))
        ?: 1.4f
    val requestedWidth = when {
        element.widthFrac != null -> availableWidth * element.widthFrac.coerceIn(0.01f, 1f)
        element.widthEm != null -> element.widthEm.coerceAtLeast(0.05f) * fontSizePx
        element.heightEm != null -> element.heightEm.coerceAtLeast(0.05f) * fontSizePx / heightPerWidth
        else -> availableWidth.toFloat()
    }
    val requestedHeight = element.heightEm?.let { it.coerceAtLeast(0.05f) * fontSizePx }
        ?: requestedWidth * heightPerWidth
    val fit = min(1f, min(availableWidth / requestedWidth, availableHeight / requestedHeight))
    return FlowImageSize(
        widthPx = (requestedWidth * fit).roundToInt().coerceIn(1, availableWidth),
        heightPx = (requestedHeight * fit).roundToInt().coerceIn(1, availableHeight),
    )
}

internal fun cachedImageAspectRatio(path: String): Float? = synchronized(imageAspectCacheLock) {
    imageAspectCache[path]
}

internal fun imageAspectRatio(path: String): Float? {
    cachedImageAspectRatio(path)?.let { return it }
    val rasterAspectRatio = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        if (options.outWidth > 0 && options.outHeight > 0) {
            options.outHeight.toFloat() / options.outWidth
        } else {
            null
        }
    }.getOrNull()
    val resolved = rasterAspectRatio ?: svgFileAspectRatio(path)
    if (resolved != null) {
        synchronized(imageAspectCacheLock) {
            imageAspectCache[path] = resolved
        }
    }
    return resolved
}

private const val MAX_IMAGE_ASPECT_CACHE_ENTRIES = 512
private const val SVG_HEADER_PROBE_BYTES = 4096

private val imageAspectCacheLock = Any()
private val imageAspectCache = object : LinkedHashMap<String, Float>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
        size > MAX_IMAGE_ASPECT_CACHE_ENTRIES
}

private fun svgFileAspectRatio(path: String): Float? {
    if (!path.endsWith(".svg", ignoreCase = true)) return null
    val head = runCatching {
        java.io.FileInputStream(path).use { input ->
            val buffer = ByteArray(SVG_HEADER_PROBE_BYTES)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read <= 0) break
                total += read
            }
            String(buffer, 0, total, Charsets.UTF_8)
        }
    }.getOrNull() ?: return null
    return svgAspectRatio(head)
}


internal fun svgAspectRatio(markup: String): Float? {
    fun length(name: String): Float? {
        val raw = Regex("""(?i)\b$name\s*=\s*["']([^"']+)["']""")
            .find(markup)?.groupValues?.get(1)?.trim() ?: return null
        if ('%' in raw) return null
        return Regex("""\d+(\.\d+)?""").find(raw)?.value?.toFloatOrNull()
            ?.takeIf { it > 0f }
    }

    val width = length("width")
    val height = length("height")
    if (width != null && height != null) return height / width

    val viewBox = Regex("""(?i)viewBox\s*=\s*["']([^"']+)["']""")
        .find(markup)?.groupValues?.get(1)
        ?.trim()?.split(Regex("""[\s,]+"""))
        ?.mapNotNull { it.toFloatOrNull() }
    if (viewBox != null && viewBox.size == 4 && viewBox[2] > 0f && viewBox[3] > 0f) {
        return viewBox[3] / viewBox[2]
    }
    return null
}
