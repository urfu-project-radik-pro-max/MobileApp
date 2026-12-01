package com.example.mobilereader.ui.library

import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.ReadingStatus

internal enum class LibraryFilter(val status: ReadingStatus?) {
    ALL(null),
    READING(ReadingStatus.READING),
    FINISHED(ReadingStatus.FINISHED),
}

internal fun filterBooks(books: List<Book>, query: String, filter: LibraryFilter): List<Book> {
    val search = query.trim()
    return books.filter { book ->
        (filter.status == null || book.status == filter.status) &&
            (search.isEmpty() ||
                book.title.contains(search, ignoreCase = true) ||
                book.author?.contains(search, ignoreCase = true) == true)
    }
}
