package com.example.mobilereader.reader

import androidx.compose.ui.text.AnnotatedString
import com.example.mobilereader.ui.reader.BidiLayoutText
import com.example.mobilereader.ui.reader.MeasuredParagraphLayout
import com.example.mobilereader.ui.reader.fitParagraphSlice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginationParagraphFitTest {

    @Test
    fun `fast path skips slice remeasurement when full paragraph and bottom padding fit`() {
        val text = AnnotatedString("She and myself... what's the difference?")
        var sliceMeasurements = 0
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 2,
                heightPx = 68,
                lineBottom = { line -> if (line == 0) 30f else 68f },
                lineEnd = { line -> if (line == 0) 20 else text.length },
            ),
            availableHeightPx = 80,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = {
                sliceMeasurements++
                999
            },
        )

        assertNotNull(fit)
        assertEquals(0, sliceMeasurements)
        assertEquals(text.length, fit!!.sliceEnd)
        assertEquals(text.length, fit.nextCharOffset)
        assertEquals(68, fit.heightPx)
        assertTrue(fit.completesElement)
    }

    @Test
    fun `rewrapping sliced prefix shrinks endLine to shorter slice`() {
        val text = AnnotatedString("Line one words fit cleanly. Line two what is the difference? Line three.")
        val lineEnds = intArrayOf(28, 60, text.length)
        val lineBottoms = floatArrayOf(30f, 60f, 98f)
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 3,
                heightPx = 98,
                lineBottom = { lineBottoms[it] },
                lineEnd = { lineEnds[it] },
            ),
            availableHeightPx = 65,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { slice ->
                // Simulate LineBreak.Paragraph / Hyphens.Auto re-wrapping the 2-line slice into 3 lines (92px)
                // while the 1-line slice stays 1 line (36px).
                if (slice.length > 35) 92 else 36
            },
        )

        assertNotNull(fit)
        assertEquals(28, fit!!.sliceEnd)
        assertEquals(28, fit.nextCharOffset)
        assertEquals(36, fit.heightPx)
        assertFalse(fit.completesElement)
    }

    @Test
    fun `rewrapping first line returns null when page already has parts`() {
        val text = AnnotatedString("She and myself... what's the difference?")
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 2,
                heightPx = 70,
                lineBottom = { line -> if (line == 0) 30f else 70f },
                lineEnd = { line -> if (line == 0) 36 else text.length },
            ),
            availableHeightPx = 45,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { _ -> 66 }, // Standalone slice wraps differ-ence onto line 2
        )

        assertNull(fit)
    }

    @Test
    fun `standalone slice bottomPadding or lastLineExtra exceeding available height rejects slice`() {
        val text = AnnotatedString("First line\nSecond line\nThird line")
        val lineEnds = intArrayOf(11, 23, text.length)
        val lineBottoms = floatArrayOf(30f, 60f, 96f)
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 3,
                heightPx = 96,
                lineBottom = { lineBottoms[it] },
                lineEnd = { lineEnds[it] },
            ),
            availableHeightPx = 62,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { slice ->
                // Standalone slice includes last-line bottomPadding / lastLineExtra (+8px)
                if (slice.length > 15) 68 else 38
            },
        )

        assertNotNull(fit)
        assertEquals(10, fit!!.sliceEnd)
        assertEquals(11, fit.nextCharOffset)
        assertEquals(38, fit.heightPx)
        assertFalse(fit.completesElement)
    }

    @Test
    fun `complete paragraph overflowing with bottomPadding splits cleanly before last line`() {
        val text = AnnotatedString("First line fits easily.\nSecond line overflows only with bottom padding.")
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 2,
                heightPx = 68,
                lineBottom = { line -> if (line == 0) 30f else 68f },
                lineEnd = { line -> if (line == 0) 24 else text.length },
            ),
            availableHeightPx = 70, // 68px text fits, 68 + 8 = 76px does not
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { _ -> 36 },
        )

        assertNotNull(fit)
        assertEquals(23, fit!!.sliceEnd)
        assertEquals(24, fit.nextCharOffset)
        assertEquals(36, fit.heightPx)
        assertFalse(fit.completesElement)
    }

    @Test
    fun `trailing newlines trimmed on internal split but preserved when completing element`() {
        val text = AnnotatedString("Line one\r\nLine two\n")
        val internalSplit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 2,
                heightPx = 70,
                lineBottom = { line -> if (line == 0) 30f else 70f },
                lineEnd = { line -> if (line == 0) 10 else text.length },
            ),
            availableHeightPx = 50,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { slice ->
                assertFalse(slice.text.endsWith("\n"))
                assertFalse(slice.text.endsWith("\r"))
                36
            },
        )

        assertNotNull(internalSplit)
        assertEquals(8, internalSplit!!.sliceEnd)
        assertEquals(10, internalSplit.nextCharOffset)
        assertFalse(internalSplit.completesElement)

        val completed = fitParagraphSlice(
            fullText = text,
            charOffset = 10,
            bidiText = BidiLayoutText.of(text.subSequence(10, text.length)),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 1,
                heightPx = 36,
                lineBottom = { 36f },
                lineEnd = { text.length - 10 },
            ),
            availableHeightPx = 50,
            bottomPaddingPx = 8,
            canBreakPage = true,
            measureSlice = { 36 },
        )

        assertNotNull(completed)
        assertEquals(text.length, completed!!.sliceEnd)
        assertEquals(text.length, completed.nextCharOffset)
        assertTrue(completed.completesElement)
    }

    @Test
    fun `empty page forces forward progress even when first line exceeds available height`() {
        val text = AnnotatedString("First line is taller than a tiny viewport\nSecond line")
        val fit = fitParagraphSlice(
            fullText = text,
            charOffset = 0,
            bidiText = BidiLayoutText.of(text),
            fullLayout = MeasuredParagraphLayout(
                lineCount = 2,
                heightPx = 120,
                lineBottom = { line -> if (line == 0) 58f else 120f },
                lineEnd = { line -> if (line == 0) 42 else text.length },
            ),
            availableHeightPx = 40,
            bottomPaddingPx = 8,
            canBreakPage = false,
            measureSlice = { _ -> 64 },
        )

        assertNotNull(fit)
        assertEquals(41, fit!!.sliceEnd)
        assertEquals(42, fit.nextCharOffset)
        assertEquals(64, fit.heightPx)
        assertFalse(fit.completesElement)
    }
}
