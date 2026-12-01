package com.example.mobilereader.ui.library

import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookFormat
import com.example.mobilereader.data.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFilterTest {
    private val reading = book("Остров сокровищ", "Роберт Стивенсон", ReadingStatus.READING)
    private val finished = book("Дракула", "Брэм Стокер", ReadingStatus.FINISHED)
    private val unread = book("Маяк", null, ReadingStatus.NONE)
    private val planned = book("Машина времени", "Герберт Уэллс", ReadingStatus.WANT_TO_READ)
    private val abandoned = book("Лес", null, ReadingStatus.ABANDONED)
    private val books = listOf(reading, finished, unread, planned, abandoned)

    @Test
    fun searchesTitleAndAuthorIgnoringCaseAndOuterWhitespace() {
        assertEquals(listOf(reading), filterBooks(books, "  СОКРОВИЩ ", LibraryFilter.ALL))
        assertEquals(listOf(finished), filterBooks(books, "сТоКеР", LibraryFilter.ALL))
        assertEquals(listOf(unread), filterBooks(books, "маяк", LibraryFilter.ALL))
        assertEquals(emptyList<Book>(), filterBooks(books, "пустыня", LibraryFilter.ALL))
    }

    @Test
    fun statusFiltersUseTheStoredStatusAndCombineWithSearch() {
        assertEquals(books, filterBooks(books, " ", LibraryFilter.ALL))
        assertEquals(listOf(reading), filterBooks(books, "", LibraryFilter.READING))
        assertEquals(listOf(finished), filterBooks(books, "", LibraryFilter.FINISHED))
        assertEquals(listOf(reading), filterBooks(books, "роберт", LibraryFilter.READING))
        assertEquals(emptyList<Book>(), filterBooks(books, "дракула", LibraryFilter.READING))
        assertEquals(emptyList<Book>(), filterBooks(emptyList(), "", LibraryFilter.ALL))
    }

    private fun book(title: String, author: String?, status: ReadingStatus) =
        Book(id = title, title = title, author = author, format = BookFormat.EPUB, addedAtMillis = 0L, status = status)
}
