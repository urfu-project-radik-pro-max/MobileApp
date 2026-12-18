package com.example.mobilereader.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import com.example.mobilereader.data.model.BIDI_TAG
import com.example.mobilereader.data.model.InlineBidiMode


class BidiLayoutText private constructor(
    val source: AnnotatedString,
    val display: AnnotatedString,
    private val sourceStarts: IntArray?,
    private val sourceEnds: IntArray?,
    private val displayOffsets: IntArray?,
) {
    val hasControls: Boolean get() = source !== display


    fun layoutStart(sourceOffset: Int): Int {
        val clamped = sourceOffset.coerceIn(0, source.length)
        return sourceStarts?.get(clamped) ?: clamped
    }


    fun layoutEnd(sourceOffset: Int): Int {
        val clamped = sourceOffset.coerceIn(0, source.length)
        return sourceEnds?.get(clamped) ?: clamped
    }


    fun sourceOffset(layoutOffset: Int): Int {
        val clamped = layoutOffset.coerceIn(0, display.length)
        return displayOffsets?.get(clamped) ?: clamped
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is BidiLayoutText && source == other.source)

    override fun hashCode(): Int = source.hashCode()

    companion object {
        fun of(source: AnnotatedString): BidiLayoutText {
            val rawRanges = source.getStringAnnotations(BIDI_TAG, 0, source.length)
            if (rawRanges.isEmpty()) return identity(source)

            val scopes = rawRanges.mapIndexedNotNull { order, range ->
                val mode = runCatching { InlineBidiMode.valueOf(range.item) }.getOrNull()
                    ?: return@mapIndexedNotNull null
                val start = range.start.coerceIn(0, source.length)
                val end = range.end.coerceIn(start, source.length)
                if (start == end) null else Scope(start, end, mode, order)
            }.distinctBy { listOf(it.start, it.end, it.mode) }
            if (scopes.isEmpty()) return identity(source)

            val opens = scopes.groupBy { it.start }
            val closes = scopes.groupBy { it.end }
            val sourceStarts = IntArray(source.length + 1)
            val sourceEnds = IntArray(source.length + 1)
            val displayToSource = ArrayList<Int>(source.length + scopes.size * 2 + 1)
            val text = StringBuilder(source.length + scopes.size * 2)
            displayToSource += 0

            fun appendControls(value: String, sourceBoundary: Int) {
                for (char in value) {
                    text.append(char)
                    displayToSource += sourceBoundary
                }
            }

            for (sourceOffset in 0..source.length) {


                sourceEnds[sourceOffset] = text.length
                closes[sourceOffset]
                    ?.sortedWith(compareByDescending<Scope> { it.start }.thenByDescending { it.order })
                    ?.forEach { appendControls(it.mode.close, sourceOffset) }
                opens[sourceOffset]
                    ?.sortedWith(compareByDescending<Scope> { it.end }.thenBy { it.order })
                    ?.forEach { appendControls(it.mode.open, sourceOffset) }
                sourceStarts[sourceOffset] = text.length
                if (sourceOffset < source.length) {
                    text.append(source[sourceOffset])
                    displayToSource += sourceOffset + 1
                }
            }

            val display = copyAnnotations(
                source = source,
                displayText = text.toString(),
                starts = sourceStarts,
                ends = sourceEnds,
            )
            return BidiLayoutText(
                source,
                display,
                sourceStarts,
                sourceEnds,
                displayToSource.toIntArray(),
            )
        }

        private fun identity(source: AnnotatedString): BidiLayoutText =
            BidiLayoutText(source, source, null, null, null)


        private fun copyAnnotations(
            source: AnnotatedString,
            displayText: String,
            starts: IntArray,
            ends: IntArray,
        ): AnnotatedString {
            val builder = AnnotatedString.Builder(displayText)
            fun mappedRange(start: Int, end: Int): Pair<Int, Int> {
                val safeStart = start.coerceIn(0, source.length)
                val safeEnd = end.coerceIn(safeStart, source.length)
                if (safeStart == safeEnd) {
                    val at = starts[safeStart]
                    return at to at
                }
                val mappedStart = starts[safeStart]
                val mappedEnd = ends[safeEnd]
                return if (mappedStart <= mappedEnd) mappedStart to mappedEnd else mappedStart to mappedStart
            }

            for (range in source.spanStyles) {
                val (start, end) = mappedRange(range.start, range.end)
                builder.addStyle(range.item, start, end)
            }
            for (range in source.paragraphStyles) {
                val (start, end) = mappedRange(range.start, range.end)
                builder.addStyle(range.item, start, end)
            }
            for (range in source.getStringAnnotations(0, source.length)) {
                if (range.tag == BIDI_TAG) continue
                val (start, end) = mappedRange(range.start, range.end)
                builder.addStringAnnotation(
                    range.tag,
                    range.item,
                    start,
                    end,
                )
            }
            for (range in source.getTtsAnnotations(0, source.length)) {
                val (start, end) = mappedRange(range.start, range.end)
                builder.addTtsAnnotation(
                    range.item,
                    start,
                    end,
                )
            }
            for (range in source.getLinkAnnotations(0, source.length)) {
                val (start, end) = mappedRange(range.start, range.end)
                when (val link = range.item) {
                    is LinkAnnotation.Url -> builder.addLink(link, start, end)
                    is LinkAnnotation.Clickable -> builder.addLink(link, start, end)
                }
            }
            return builder.toAnnotatedString()
        }
    }

    private class Scope(
        val start: Int,
        val end: Int,
        val mode: InlineBidiMode,
        val order: Int,
    )
}

private val InlineBidiMode.open: String
    get() = when (this) {
        InlineBidiMode.ISOLATE_AUTO, InlineBidiMode.PLAINTEXT -> "\u2068"
        InlineBidiMode.ISOLATE_LTR -> "\u2066"
        InlineBidiMode.ISOLATE_RTL -> "\u2067"
        InlineBidiMode.EMBED_LTR -> "\u202A"
        InlineBidiMode.EMBED_RTL -> "\u202B"
        InlineBidiMode.OVERRIDE_LTR -> "\u202D"
        InlineBidiMode.OVERRIDE_RTL -> "\u202E"
        InlineBidiMode.ISOLATE_OVERRIDE_LTR -> "\u2066\u202D"
        InlineBidiMode.ISOLATE_OVERRIDE_RTL -> "\u2067\u202E"
    }

private val InlineBidiMode.close: String
    get() = when (this) {
        InlineBidiMode.ISOLATE_AUTO,
        InlineBidiMode.ISOLATE_LTR,
        InlineBidiMode.ISOLATE_RTL,
        InlineBidiMode.PLAINTEXT -> "\u2069"
        InlineBidiMode.EMBED_LTR,
        InlineBidiMode.EMBED_RTL,
        InlineBidiMode.OVERRIDE_LTR,
        InlineBidiMode.OVERRIDE_RTL -> "\u202C"
        InlineBidiMode.ISOLATE_OVERRIDE_LTR,
        InlineBidiMode.ISOLATE_OVERRIDE_RTL -> "\u202C\u2069"
    }
