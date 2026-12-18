package com.example.mobilereader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mobilereader.R
import com.example.mobilereader.data.AiSettings
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.TranslationSettings
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.BookFormat
import com.example.mobilereader.data.model.Bookmark
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.Quote
import com.example.mobilereader.data.model.ReadingProgress
import com.example.mobilereader.data.model.ReadingStatus
import com.example.mobilereader.data.translation.ContextualTranslationProblem
import com.example.mobilereader.data.translation.ContextualTranslationResponse
import com.example.mobilereader.data.translation.ContextualTranslationResult
import com.example.mobilereader.ui.library.LibraryScreen
import com.example.mobilereader.ui.reader.BookFinishedDialog
import com.example.mobilereader.ui.reader.ContextualTranslationSheetContent
import com.example.mobilereader.ui.reader.ContextualTranslationState
import com.example.mobilereader.ui.reader.ReaderNavigationEntry
import com.example.mobilereader.ui.reader.ReaderItem
import com.example.mobilereader.ui.reader.ReaderNavigationTarget
import com.example.mobilereader.ui.reader.ReaderPanelSection
import com.example.mobilereader.ui.reader.ReaderPanelsContent
import com.example.mobilereader.ui.reader.ReaderSearchOverlay
import com.example.mobilereader.ui.reader.ReaderSettingsControls
import com.example.mobilereader.ui.reader.ReaderState
import com.example.mobilereader.ui.reader.ReaderTopBar
import com.example.mobilereader.ui.reader.RenderPart
import com.example.mobilereader.ui.reader.SearchMatch
import com.example.mobilereader.ui.reader.SearchResults
import com.example.mobilereader.ui.reader.readerColors
import com.example.mobilereader.ui.settings.SettingsScreen
import com.example.mobilereader.ui.settings.SignInScreen
import com.example.mobilereader.ui.theme.MobileReaderTheme

private data class LibrarySampleBook(
    val titleRes: Int,
    val authorRes: Int,
    val coverRes: Int?,
    val progress: Float,
)

private val librarySampleBooks = listOf(
    LibrarySampleBook(R.string.library_book_alice, R.string.library_author_carroll, R.drawable.cover_alice, 0.56f),
    LibrarySampleBook(R.string.library_book_dracula, R.string.library_author_stoker, R.drawable.cover_dracula, 1f),
    LibrarySampleBook(R.string.library_book_little_women, R.string.library_author_alcott, R.drawable.cover_little_women, 0.28f),
    LibrarySampleBook(R.string.library_book_oz, R.string.library_author_baum, null, 0f),
    LibrarySampleBook(R.string.library_book_sherlock, R.string.library_author_doyle, R.drawable.cover_sherlock, 0.39f),
    LibrarySampleBook(R.string.library_book_time_machine, R.string.library_author_wells, R.drawable.cover_time_machine, 0.65f),
)

private val previewReaderBook = Book(
    id = "preview-sherlock",
    title = "The Hound of the Baskervilles",
    author = "Arthur Conan Doyle",
    format = BookFormat.EPUB,
    fileName = "preview.epub",
    addedAtMillis = 1_700_000_000_000L,
    lastOpenedAtMillis = 1_700_086_400_000L,
    progress = ReadingProgress(fraction = 0.42f, pagesLeftInChapter = 9, totalPages = 240),
    bookmarks = listOf(
        Bookmark(
            id = "bookmark-1",
            flatIndex = 1,
            chapterIndex = 0,
            preview = "The road wound across the dark moor. Beyond the hills, a single window glowed.",
            createdAtMillis = 1_700_020_000_000L,
        ),
    ),
    quotes = listOf(
        Quote(
            id = "quote-1",
            text = "Every unfamiliar word seemed to belong to the place itself, as though the landscape had invented its own language.",
            chapterIndex = 0,
            createdAtMillis = 1_700_030_000_000L,
            startItem = 3,
            startChar = 0,
            endItem = 3,
            endChar = 113,
            note = "Gothic atmosphere",
        ),
    ),
    startedAtMillis = 1_700_000_000_000L,
    finishedAtMillis = 1_700_259_200_000L,
    readingSeconds = 5_460L,
    status = ReadingStatus.READING,
    language = "en",
)

private val previewReaderElements = listOf(
    ContentElement.Heading("Chapter One", level = 1),
    ContentElement.Paragraph(
        AnnotatedString(
            "The road wound across the dark moor. Beyond the hills, a single window glowed in the gathering mist.",
        ),
    ),
    ContentElement.Paragraph(
        AnnotatedString(
            "She stopped at the gate and listened. The wind moved through the grass, carrying a voice she could not quite understand.",
        ),
    ),
    ContentElement.Paragraph(
        AnnotatedString(
            "Every unfamiliar word seemed to belong to the place itself, as though the landscape had invented its own language.",
        ),
    ),
)

private fun previewReaderReady(): ReaderState.Ready {
    val items = previewReaderElements.map { ReaderItem(0, it) } +
        ReaderItem(1, ContentElement.Heading("Chapter Two", level = 1))
    val chapterTwoIndex = items.lastIndex
    return ReaderState.Ready(
        book = previewReaderBook,
        items = items,
        chapterStarts = listOf(0, chapterTwoIndex),
        chapterTitles = listOf("Chapter One", "Chapter Two"),
        chapterDepths = listOf(0, 0),
        notes = emptyMap(),
        navigation = listOf(
            ReaderNavigationEntry("Chapter One", 0, ReaderNavigationTarget.ReadingOrder(0, 0)),
            ReaderNavigationEntry("Chapter Two", 0, ReaderNavigationTarget.ReadingOrder(chapterTwoIndex, 1)),
        ),
    )
}

@Composable
private fun LibraryPreviewContent() {
    val books = librarySampleBooks.mapIndexed { index, sample ->
        Book(
            id = index.toString(),
            title = stringResource(sample.titleRes),
            author = stringResource(sample.authorRes),
            format = BookFormat.EPUB,
            addedAtMillis = 0L,
            progress = ReadingProgress(fraction = sample.progress),
            status = when (sample.progress) {
                0f -> ReadingStatus.NONE
                1f -> ReadingStatus.FINISHED
                else -> ReadingStatus.READING
            },
        )
    }
    MobileReaderTheme(AppTheme.WHITE) {
        LibraryScreen(
            books = books,
            openingProblemResId = null,
            deletingBookId = null,
            coverFileFor = { null },
            onAddBook = {},
            onOpenBook = {},
            onDeleteBook = {},
            previewCovers = librarySampleBooks.mapIndexedNotNull { index, sample ->
                sample.coverRes?.let { index.toString() to it }
            }.toMap(),
        )
    }
}

@Preview(name = "Library", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LibraryPreview() = LibraryPreviewContent()

@Preview(name = "Library · Wide", showBackground = true, widthDp = 800, heightDp = 650)
@Composable
private fun LibraryWidePreview() = LibraryPreviewContent()

@Preview(name = "Reader", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun ReaderPagePreview() {
    val theme = AppTheme.WHITE
    MobileReaderTheme(theme) {
        val colors = readerColors(theme)
        val settings = ReaderSettings()
        val appSettings = AppSettings(theme = theme)
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            val contentWidth = maxWidth - 40.dp
            Column {
                ReaderTopBar(
                    visible = true,
                    title = previewReaderBook.title,
                    author = previewReaderBook.author,
                    colors = colors,
                    searchVisible = false,
                    searchQuery = "",
                    onQueryChange = {},
                    onSearch = {},
                    menuExpanded = false,
                    onMenuExpandedChange = {},
                    onSectionSelected = {},
                    onBack = {},
                    onCloseSearch = {},
                )
                Column(Modifier.padding(horizontal = 20.dp, vertical = 32.dp)) {
                    previewReaderElements.forEach { element ->
                        RenderPart(
                            element = element,
                            textOverride = null,
                            isParagraphStart = true,
                            imageHeightPx = null,
                            settings = settings,
                            appSettings = appSettings,
                            fontSize = settings.fontSizeSp,
                            colors = colors,
                            contentWidth = contentWidth,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPanelPreviewContent(section: ReaderPanelSection) {
    MobileReaderTheme(AppTheme.WHITE) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
        ) {
            ReaderPanelsContent(
                colorScheme = MaterialTheme.colorScheme,
                ready = previewReaderReady(),
                book = previewReaderBook,
                currentChapter = 0,
                chapterStartPages = listOf(0, 10),
                section = section,
                onChapterClick = {},
                onBookmarkClick = {},
                onRemoveBookmark = {},
                onCopyQuote = {},
                onQuoteClick = {},
                onRemoveQuote = {},
            )
        }
    }
}

@Preview(name = "Reader Panel · Contents", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun ReaderPanelContentsPreview() = ReaderPanelPreviewContent(ReaderPanelSection.CONTENTS)

@Preview(name = "Reader Panel · Bookmarks", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun ReaderPanelBookmarksPreview() = ReaderPanelPreviewContent(ReaderPanelSection.BOOKMARKS)

@Preview(name = "Reader Panel · Quotes", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun ReaderPanelQuotesPreview() = ReaderPanelPreviewContent(ReaderPanelSection.QUOTES)

@Preview(name = "Reader · Search", showBackground = true, widthDp = 412, heightDp = 650)
@Composable
private fun ReaderSearchPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        ReaderSearchOverlay(
            visible = true,
            query = "moor",
            colors = readerColors(AppTheme.WHITE),
            chapterTitles = listOf("Chapter One", "Chapter Two"),
            results = SearchResults(
                query = "moor",
                matches = listOf(
                    SearchMatch(
                        itemIndex = 1,
                        chapterIndex = 0,
                        charStart = 26,
                        before = "The road wound across the dark ",
                        match = "moor",
                        after = ".",
                    ),
                ),
                totalCount = 1,
            ),
            pages = null,
            onResultClick = {},
            onGoToPage = {},
            onClose = {},
        )
    }
}

@Composable
private fun ReaderSettingsPreviewContent(categoryIndex: Int) {
    MobileReaderTheme(AppTheme.WHITE) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
        ) {
            ReaderSettingsControls(
                selectedCategoryIndex = categoryIndex,
                onCategorySelected = {},
                settings = ReaderSettings(),
                appSettings = AppSettings(),
                colors = readerColors(AppTheme.WHITE),
                brightness = null,
                onUpdate = {},
                onUpdateApp = {},
                onBrightnessChange = {},
                translationSettings = TranslationSettings(),
                onSaveTranslationSettings = {},
            )
        }
    }
}

@Preview(name = "Reader Settings · Appearance", showBackground = true, widthDp = 412, heightDp = 650)
@Composable
private fun ReaderSettingsAppearancePreview() = ReaderSettingsPreviewContent(0)

@Preview(name = "Reader Settings · Pages", showBackground = true, widthDp = 412, heightDp = 650)
@Composable
private fun ReaderSettingsPagesPreview() = ReaderSettingsPreviewContent(1)

@Preview(name = "Reader Settings · Translation", showBackground = true, widthDp = 412, heightDp = 650)
@Composable
private fun ReaderSettingsTranslationPreview() = ReaderSettingsPreviewContent(2)

@Composable
private fun ContextualTranslationPreviewContent(
    state: ContextualTranslationState,
) {
    MobileReaderTheme(AppTheme.WHITE) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ContextualTranslationSheetContent(
                state = state,
                onRetry = {},
            )
        }
    }
}

@Preview(name = "Contextual Translation · Success", showBackground = true, widthDp = 412, heightDp = 520)
@Composable
private fun ContextualTranslationSuccessPreview() = ContextualTranslationPreviewContent(
    state = ContextualTranslationState.Success(
        selectedText = "across the dark moor",
        result = ContextualTranslationResult.Complete(
            ContextualTranslationResponse(
                translation = "через тёмную пустошь",
                explanation = "Here 'moor' refers to an open, desolate stretch of highland common in English Gothic fiction.",
                nuance = "Conveys bleak isolation rather than a neutral plain.",
            ),
        ),
    ),
)

@Preview(name = "Settings · Library", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SettingsLibraryPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        SettingsScreen(
            theme = AppTheme.WHITE,
            aiSettings = AiSettings(),
            showAppLanguageRow = true,
            onToggleTheme = {},
            onExplanationLanguageChange = {},
            onParagraphsSentToAiChange = {},
            onSignOut = {},
        )
    }
}

@Preview(name = "Settings · Reader", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SettingsReaderPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        SettingsScreen(
            theme = AppTheme.WHITE,
            aiSettings = AiSettings(),
            showAppLanguageRow = false,
            onToggleTheme = {},
            onExplanationLanguageChange = {},
            onParagraphsSentToAiChange = {},
            onSignOut = {},
        )
    }
}

@Preview(name = "Sign In", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SignInPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        SignInScreen()
    }
}
