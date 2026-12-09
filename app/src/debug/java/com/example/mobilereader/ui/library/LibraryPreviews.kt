package com.example.mobilereader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.mobilereader.R
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookFormat
import com.example.mobilereader.data.model.ReadingProgress
import com.example.mobilereader.data.model.ReadingStatus
import com.example.mobilereader.ui.theme.MobileReaderTheme

private data class PreviewBook(val title: Int, val author: Int, val cover: Int?, val progress: Float)

private val previewBooks = listOf(
    PreviewBook(R.string.library_book_alice, R.string.library_author_carroll, R.drawable.cover_alice, 0.56f),
    PreviewBook(R.string.library_book_dracula, R.string.library_author_stoker, R.drawable.cover_dracula, 1f),
    PreviewBook(R.string.library_book_little_women, R.string.library_author_alcott, R.drawable.cover_little_women, 0.28f),
    PreviewBook(R.string.library_book_oz, R.string.library_author_baum, null, 0f),
    PreviewBook(R.string.library_book_sherlock, R.string.library_author_doyle, R.drawable.cover_sherlock, 0.39f),
    PreviewBook(R.string.library_book_time_machine, R.string.library_author_wells, R.drawable.cover_time_machine, 0.65f),
)

@Preview(name = "Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LibraryScreenLightPreview() = LibraryPreview(AppTheme.WHITE)

@Preview(name = "OLED", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LibraryScreenDarkPreview() = LibraryPreview(AppTheme.OLED)

@Preview(name = "Wide", showBackground = true, widthDp = 800, heightDp = 650)
@Composable
private fun LibraryScreenWidePreview() = LibraryPreview(AppTheme.WHITE)

@Composable
private fun LibraryPreview(theme: AppTheme) {
    val books = previewBooks.mapIndexed { index, book ->
        Book(
            id = index.toString(),
            title = stringResource(book.title),
            author = stringResource(book.author),
            format = BookFormat.EPUB,
            addedAtMillis = 0L,
            progress = ReadingProgress(fraction = book.progress),
            status = when (book.progress) {
                0f -> ReadingStatus.NONE
                1f -> ReadingStatus.FINISHED
                else -> ReadingStatus.READING
            },
        )
    }
    MobileReaderTheme(theme) {
        LibraryScreen(
            books = books,
            openingProblemResId = null,
            deletingBookId = null,
            coverFileFor = { null },
            onAddBook = {},
            onOpenBook = {},
            onDeleteBook = {},
            previewCovers = previewBooks.mapIndexedNotNull { index, book ->
                book.cover?.let { index.toString() to it }
            }.toMap(),
        )
    }
}
