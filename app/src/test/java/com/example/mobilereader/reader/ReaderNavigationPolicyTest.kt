package com.example.mobilereader.reader

import com.example.mobilereader.ui.reader.ReaderNavigationPolicy
import com.example.mobilereader.ui.reader.BookPage
import com.example.mobilereader.ui.reader.ReaderReturnLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderNavigationPolicyTest {

    @Test
    fun `partial pagination starts with the chapter containing saved position`() {
        val starts = listOf(0, 10, 25)
        assertEquals(10 to 25, ReaderNavigationPolicy.partialChapterRange(starts, 40, 14, true))
        assertEquals(25 to 40, ReaderNavigationPolicy.partialChapterRange(starts, 40, 39, true))
        assertNull(ReaderNavigationPolicy.partialChapterRange(starts, 40, 14, false))
        assertNull(ReaderNavigationPolicy.partialChapterRange(listOf(0), 40, 14, true))
    }

    @Test
    fun `return page distinguishes successive pages inside the same paragraph`() {
        val pages = listOf(
            BookPage(emptyList(), 0),
            BookPage(emptyList(), 4, 0),
            BookPage(emptyList(), 4, 120),
            BookPage(emptyList(), 4, 240),
            BookPage(emptyList(), 8),
        )
        fun pageNumber(item: Int, char: Int? = null) = ReaderNavigationPolicy.pageIndexForLocation(
            pages, ReaderReturnLocation.Main(item, char),
        )?.plus(1)

        assertEquals(1, pageNumber(0))
        assertEquals(2, pageNumber(4))
        assertEquals(2, pageNumber(4, 119))
        assertEquals(3, pageNumber(4, 120))
        assertEquals(4, pageNumber(4, 250))
        assertEquals(4, pageNumber(7))
        assertEquals(5, pageNumber(8))
    }

    @Test
    fun `return page follows new pagination while the source anchor stays unchanged`() {
        val origin = ReaderReturnLocation.Main(4, 180)
        val before = listOf(BookPage(emptyList(), 0), BookPage(emptyList(), 4, 120))
        val after = listOf(
            BookPage(emptyList(), 0), BookPage(emptyList(), 4, 60), BookPage(emptyList(), 4, 150),
        )

        assertEquals(1, ReaderNavigationPolicy.pageIndexForLocation(before, origin))
        assertEquals(2, ReaderNavigationPolicy.pageIndexForLocation(after, origin))
        assertTrue(ReaderNavigationPolicy.preservePositionOnSettle(true, 2, 2))
        assertFalse(ReaderNavigationPolicy.preservePositionOnSettle(false, 2, 2))
        assertFalse(ReaderNavigationPolicy.preservePositionOnSettle(true, 3, 2))
        assertEquals(150, after[2].firstCharOffset)
        assertEquals(180, origin.charOffset)
        assertNull(ReaderNavigationPolicy.pageIndexForLocation(emptyList(), origin))
    }

    @Test
    fun `page indicator waits for a complete matching page map`() {
        val pages = listOf(BookPage(emptyList(), 0), BookPage(emptyList(), 4, 120))
        val reported = 1 to 2

        assertNull(ReaderNavigationPolicy.completePagePosition(reported, null))
        assertNull(ReaderNavigationPolicy.completePagePosition(reported, pages.take(1)))
        assertEquals(reported, ReaderNavigationPolicy.completePagePosition(reported, pages))
    }

    @Test
    fun `partial pagination accepts only target in its represented chapter`() {
        val starts = listOf(0, 10, 25)

        assertTrue(ReaderNavigationPolicy.partialHolderContainsTarget(starts, 40, 12, 10))
        assertTrue(ReaderNavigationPolicy.partialHolderContainsTarget(starts, 40, 12, 24))
        assertFalse(ReaderNavigationPolicy.partialHolderContainsTarget(starts, 40, 12, 9))
        assertFalse(ReaderNavigationPolicy.partialHolderContainsTarget(starts, 40, 12, 25))
        assertTrue(ReaderNavigationPolicy.partialHolderContainsTarget(starts, 40, 30, 39))
    }

    @Test
    fun `empty partial holder never consumes a pending destination`() {
        assertFalse(ReaderNavigationPolicy.partialHolderContainsTarget(emptyList(), 0, null, 0))
    }

    @Test
    fun `book fraction waits for complete pagination coordinates`() {
        assertFalse(ReaderNavigationPolicy.canConsumeBookFractionSeek(partialPagination = true))
        assertTrue(ReaderNavigationPolicy.canConsumeBookFractionSeek(partialPagination = false))
    }

    @Test
    fun `pending book fraction stays raw until full pagination maps it`() {
        val pending = ReaderNavigationPolicy.pendingBookFractionSeek(
            currentFraction = 0.2f,
            requestedFraction = 0.75f,
        ) ?: error("a real whole-book jump must remain pending")

        assertEquals(0.75f, pending, 0f)
        assertEquals(75, ReaderNavigationPolicy.progressTargetIndex(pending, 0, 100))
        assertNull(ReaderNavigationPolicy.pendingBookFractionSeek(0.75f, 0.7504f))
    }

    @Test
    fun `pending seek comparison never uses an element index`() {
        val pending = ReaderNavigationPolicy.pendingBookFractionSeek(
            currentFraction = Float.NaN,
            requestedFraction = 0.75f,
        )

        assertEquals(0.75f, pending!!, 0f)
        assertNull(ReaderNavigationPolicy.pendingBookFractionSeek(pending, 0.75f))
    }

    @Test
    fun `progress fractions are compared by their discrete destination`() {
        assertEquals(12, ReaderNavigationPolicy.progressTargetIndex(0.24f, 10, 20))
        assertEquals(12, ReaderNavigationPolicy.progressTargetIndex(0.249f, 10, 20))
        assertEquals(13, ReaderNavigationPolicy.progressTargetIndex(0.25f, 10, 20))
        assertEquals(10, ReaderNavigationPolicy.progressTargetIndex(Float.NaN, 10, 20))
    }

    @Test
    fun `chapter start pages select first page when opening element spans multiple pages`() {
        val pages = listOf(
            BookPage(emptyList(), firstItemIndex = 0, firstCharOffset = 0),
            BookPage(emptyList(), firstItemIndex = 4, firstCharOffset = 0),
            BookPage(emptyList(), firstItemIndex = 4, firstCharOffset = 150),
            BookPage(emptyList(), firstItemIndex = 4, firstCharOffset = 310),
            BookPage(emptyList(), firstItemIndex = 8, firstCharOffset = 0),
        )

        val chapterStarts = ReaderNavigationPolicy.chapterStartPages(pages, listOf(0, 4, 8))
        assertEquals(listOf(0, 1, 4), chapterStarts)
    }

    @Test
    fun `last book page requires complete pagination and final index`() {
        assertTrue(ReaderNavigationPolicy.isLastBookPage(pageIndex = 4, pageCount = 5, partialPagination = false))
        assertTrue(ReaderNavigationPolicy.isLastBookPage(pageIndex = 0, pageCount = 1, partialPagination = false))
        assertFalse(ReaderNavigationPolicy.isLastBookPage(pageIndex = 3, pageCount = 5, partialPagination = false))
        assertFalse(ReaderNavigationPolicy.isLastBookPage(pageIndex = 4, pageCount = 5, partialPagination = true))
        assertFalse(ReaderNavigationPolicy.isLastBookPage(pageIndex = 0, pageCount = 0, partialPagination = false))
    }

    @Test
    fun `past last book page triggers only when stepping forward past complete end`() {
        assertTrue(
            ReaderNavigationPolicy.isPastLastBookPage(
                currentPage = 4,
                delta = 1,
                pageCount = 5,
                partialPagination = false,
            ),
        )
        assertFalse(
            ReaderNavigationPolicy.isPastLastBookPage(
                currentPage = 4,
                delta = -1,
                pageCount = 5,
                partialPagination = false,
            ),
        )
        assertFalse(
            ReaderNavigationPolicy.isPastLastBookPage(
                currentPage = 3,
                delta = 1,
                pageCount = 5,
                partialPagination = false,
            ),
        )
        assertFalse(
            ReaderNavigationPolicy.isPastLastBookPage(
                currentPage = 4,
                delta = 1,
                pageCount = 5,
                partialPagination = true,
            ),
        )
    }
}
