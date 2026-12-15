package com.example.mobilereader.ui.reader

import androidx.compose.ui.text.AnnotatedString
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.EXTERNAL_LINK_TAG
import com.example.mobilereader.data.model.FOOTNOTE_TAG
import com.example.mobilereader.data.model.INLINE_IMAGE_ALT_TAG
import com.example.mobilereader.data.model.INLINE_IMAGE_ID_TAG
import com.example.mobilereader.data.model.INLINE_IMAGE_SIZE_TAG
import com.example.mobilereader.data.model.INLINE_IMAGE_TAG
import com.example.mobilereader.data.model.LINK_TAG
import com.example.mobilereader.data.parser.moveFileAtomically
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest


object PaginationCache {


    private const val FORMAT_VERSION = 11

    @Serializable
    private class CachedPart(
        val item: Int,
        val start: Int = -1,
        val end: Int = -1,
        val paraStart: Boolean = true,
        val imageH: Int? = null,
        val imageW: Int? = null,

        val rowS: Int = -1,
        val rowE: Int = -1,
        val cols: List<Int>? = null,
        val rowH: List<Int>? = null,
        val tScale: Float = 1f,
        val hdr: Boolean = false,

        val vScroll: Boolean = false,
    )

    @Serializable
    private class CachedPage(
        val first: Int,
        val firstChar: Int,
        val parts: List<CachedPart>,
    )

    @Serializable
    private class CachedHeader(
        val version: Int = 1,
        val key: String,
        val itemCount: Int,
        val contentSignature: String,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun fileFor(dir: File, bookId: String): File = File(dir, "$bookId.json")


    internal fun contentSignature(items: List<ReaderItem>): String {
        val hash = ContentHasher()
        hash.int(items.size)
        for (item in items) {
            hash.int(item.chapterIndex)
            when (val element = item.element) {
                is ContentElement.Paragraph -> {
                    hash.string("paragraph")
                    hash.string(element.style.name)
                    hash.annotated(element.text)
                    hash.block(element.block)
                }

                is ContentElement.Heading -> {
                    hash.string("heading")
                    hash.int(element.level)
                    hash.annotated(element.styledText)
                    hash.block(element.block)
                }

                is ContentElement.Image -> {
                    hash.string("image")
                    hash.file(element.path)
                    hash.string(element.altText)
                    hash.float(element.widthFrac)
                    hash.float(element.widthEm)
                    hash.float(element.heightEm)
                }

                ContentElement.Divider -> hash.string("divider")

                is ContentElement.Spacer -> {
                    hash.string("spacer")
                    hash.float(element.heightEm)
                }

                is ContentElement.Table -> {
                    hash.string("table")
                    hash.block(element.block)
                    hash.int(element.rows.size)
                    for (row in element.rows) {
                        hash.boolean(row.isHeader)
                        hash.int(row.cells.size)
                        for (cell in row.cells) {
                            hash.annotated(cell.text)
                            hash.int(cell.colSpan)
                            hash.int(cell.rowSpan)
                            hash.boolean(cell.header)
                            hash.block(cell.block)
                        }
                    }
                }
            }
        }
        return hash.finish()
    }

    fun load(
        file: File,
        key: String,
        items: List<ReaderItem>,
        expectedSignature: String? = null,
    ): List<BookPage>? =
        runCatching {
            if (!file.isFile) return null
            val (headerLine, pagesLine) = file.bufferedReader(Charsets.UTF_8).use { reader ->
                val first = reader.readLine() ?: return null
                val header = json.decodeFromString<CachedHeader>(first)
                if (header.version != FORMAT_VERSION ||
                    header.key != key ||
                    header.itemCount != items.size
                ) {
                    return null
                }
                val sig = expectedSignature ?: contentSignature(items)
                if (header.contentSignature != sig) {
                    return null
                }
                val second = reader.readLine() ?: return null
                header to second
            }
            @Suppress("UNUSED_VARIABLE")
            val unusedHeader = headerLine
            val cachedPages = json.decodeFromString<List<CachedPage>>(pagesLine)
            if (cachedPages.isEmpty()) return null
            cachedPages.map { page ->
                if (page.first !in items.indices || page.firstChar < 0 || page.parts.isEmpty()) {
                    return null
                }
                BookPage(
                    parts = page.parts.map { part ->
                        val element = items.getOrNull(part.item)?.element ?: return null
                        if (element is ContentElement.Table) {
                            if (part.start >= 0 || part.end >= 0) return null
                            if (tableIsEmpty(element)) {
                                if (part.rowS != 0 || part.rowE != 0 || part.hdr) return null
                                return@map PagePart(
                                    itemIndex = part.item,
                                    element = element,
                                    rowStart = 0,
                                    rowEnd = 0,
                                    charStart = 0,
                                    charEnd = 0,
                                    allowsVerticalScroll = part.vScroll,
                                )
                            }
                            if (part.rowS !in element.rows.indices) return null
                            if (part.rowE !in (part.rowS + 1)..element.rows.size) return null
                            if (part.hdr && part.rowS == 0) return null
                            val cols = part.cols ?: return null
                            val rowHeights = part.rowH ?: return null
                            if (rowHeights.size != element.rows.size || rowHeights.any { it < 0 }) {
                                return null
                            }
                            val grid = TableGrid.build(element.rows)
                            if (grid.columnCount.coerceAtLeast(1) != cols.size || cols.any { it < 0 }) {
                                return null
                            }
                            if (!part.tScale.isFinite() || part.tScale <= 0f) return null
                            return@map PagePart(
                                itemIndex = part.item,
                                element = element,
                                rowStart = part.rowS,
                                rowEnd = part.rowE,
                                tableLayout = TableLayout(
                                    grid,
                                    cols.toIntArray(),
                                    rowHeights.toIntArray(),
                                    part.tScale,
                                ),
                                headerRepeated = part.hdr,
                                charStart = element.rowCharStart(part.rowS),
                                charEnd = element.rowCharStart(part.rowE),
                                allowsVerticalScroll = part.vScroll,
                            )
                        }
                        if (part.rowS >= 0 || part.rowE >= 0 || part.hdr) return null
                        if ((part.imageH != null && part.imageH <= 0) ||
                            (part.imageW != null && part.imageW <= 0)
                        ) {
                            return null
                        }
                        val text = if (part.start >= 0 || part.end >= 0) {
                            val full = when (element) {
                                is ContentElement.Paragraph -> element.text
                                is ContentElement.Heading -> element.styledText
                                else -> return null
                            }
                            if (part.start < 0 || part.end > full.length || part.start > part.end) {
                                return null
                            }
                            full.subSequence(part.start, part.end)
                        } else {
                            null
                        }
                        PagePart(
                            itemIndex = part.item,
                            element = element,
                            text = text,
                            isParagraphStart = part.paraStart,
                            imageHeightPx = part.imageH,
                            imageWidthPx = part.imageW,
                            charStart = part.start,
                            charEnd = part.end,
                            allowsVerticalScroll = part.vScroll,
                        )
                    },
                    firstItemIndex = page.first,
                    firstCharOffset = page.firstChar,
                )
            }
        }.getOrNull()

    private fun tableIsEmpty(table: ContentElement.Table): Boolean = table.rows.isEmpty()

    fun save(
        file: File,
        key: String,
        items: List<ReaderItem>,
        pages: List<BookPage>,
        contentSignature: String? = null,
    ) {
        runCatching {
            val parent = file.parentFile?.apply { mkdirs() }
            val header = CachedHeader(
                version = FORMAT_VERSION,
                key = key,
                itemCount = items.size,
                contentSignature = contentSignature ?: contentSignature(items),
            )
            val cachedPages = pages.map { page ->
                CachedPage(
                    first = page.firstItemIndex,
                    firstChar = page.firstCharOffset,
                    parts = page.parts.map { part ->
                        CachedPart(
                            item = part.itemIndex,
                            start = if (part.text != null) part.charStart else -1,
                            end = if (part.text != null) part.charEnd else -1,
                            paraStart = part.isParagraphStart,
                            imageH = part.imageHeightPx,
                            imageW = part.imageWidthPx,
                            rowS = part.rowStart,
                            rowE = part.rowEnd,
                            cols = part.tableLayout?.colWidthsPx?.toList(),
                            rowH = part.tableLayout?.rowHeightsPx?.toList(),
                            tScale = part.tableLayout?.fontScale ?: 1f,
                            hdr = part.headerRepeated,
                            vScroll = part.allowsVerticalScroll,
                        )
                    },
                )
            }
            val partial = File.createTempFile("${file.name}.", ".tmp", parent)
            try {
                partial.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(json.encodeToString(CachedHeader.serializer(), header))
                    writer.newLine()
                    writer.write(
                        json.encodeToString(
                            kotlinx.serialization.builtins.ListSerializer(CachedPage.serializer()),
                            cachedPages,
                        ),
                    )
                }
                moveFileAtomically(partial, file)
            } finally {
                partial.delete()
            }
        }
    }

    private class ContentHasher {
        private val digest = MessageDigest.getInstance("SHA-256")
        private val fileDigests = mutableMapOf<String, ByteArray>()

        fun int(value: Int) {
            digest.update((value ushr 24).toByte())
            digest.update((value ushr 16).toByte())
            digest.update((value ushr 8).toByte())
            digest.update(value.toByte())
        }

        fun boolean(value: Boolean) = int(if (value) 1 else 0)

        fun float(value: Float?) {
            if (value == null) {
                int(0)
            } else {
                int(1)
                int(value.toRawBits())
            }
        }

        fun string(value: String?) {
            if (value == null) {
                int(-1)
                return
            }
            val bytes = value.toByteArray(Charsets.UTF_8)
            int(bytes.size)
            digest.update(bytes)
        }

        fun annotated(text: AnnotatedString) {
            string(text.text)
            int(text.spanStyles.size)
            for (range in text.spanStyles) {
                int(range.start)
                int(range.end)
                string(range.item.toString())
            }
            for (tag in ANNOTATION_TAGS) {
                val annotations = text.getStringAnnotations(tag, 0, text.length)
                string(tag)
                int(annotations.size)
                for (range in annotations) {
                    int(range.start)
                    int(range.end)
                    string(range.item)
                    if (tag == INLINE_IMAGE_TAG) file(range.item)
                }
            }
        }

        fun block(block: com.example.mobilereader.data.model.BlockStyle?) {
            string(block?.language)
            string(block?.direction?.name)
            string(block?.align?.name)
            float(block?.fontScale)
            float(block?.lineHeightMult)
            string(block?.bold?.toString())
            string(block?.italic?.toString())
            string(block?.firstLineIndent?.toString())
        }


        fun file(path: String) {
            string(path)
            val fingerprint = fileDigests.getOrPut(path) {
                val file = File(path)
                val local = MessageDigest.getInstance("SHA-256")
                if (!file.isFile) {
                    local.update(0.toByte())
                    return@getOrPut local.digest()
                }
                local.update(1.toByte())
                updateLong(local, file.length())
                updateLong(local, file.lastModified())
                runCatching {
                    RandomAccessFile(file, "r").use { input ->
                        val sample = ByteArray(FILE_SAMPLE_BYTES)
                        val head = input.read(sample)
                        if (head > 0) local.update(sample, 0, head)
                        if (file.length() > FILE_SAMPLE_BYTES) {
                            input.seek((file.length() - FILE_SAMPLE_BYTES).coerceAtLeast(0))
                            val tail = input.read(sample)
                            if (tail > 0) local.update(sample, 0, tail)
                        }
                    }
                }
                local.digest()
            }
            int(fingerprint.size)
            digest.update(fingerprint)
        }

        fun finish(): String = digest.digest().joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }

        private fun updateLong(target: MessageDigest, value: Long) {
            for (shift in 56 downTo 0 step 8) target.update((value ushr shift).toByte())
        }
    }

    private val ANNOTATION_TAGS = listOf(
        FOOTNOTE_TAG,
        LINK_TAG,
        EXTERNAL_LINK_TAG,
        INLINE_IMAGE_TAG,
        INLINE_IMAGE_ALT_TAG,
        INLINE_IMAGE_ID_TAG,
        INLINE_IMAGE_SIZE_TAG,
    )

    private const val FILE_SAMPLE_BYTES = 4 * 1024
}
