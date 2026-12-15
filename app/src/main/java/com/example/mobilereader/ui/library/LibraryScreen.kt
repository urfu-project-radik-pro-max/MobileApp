package com.example.mobilereader.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.mobilereader.R
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.data.model.ReadingStatus
import com.example.mobilereader.ui.AppLanguageDialog
import com.example.mobilereader.ui.applyAppLanguage
import com.example.mobilereader.ui.displayTitle
import com.example.mobilereader.ui.rememberCurrentAppLanguage
import java.io.File
import java.text.NumberFormat

@Composable
internal fun LibraryScreen(
    books: List<Book>,
    @StringRes openingProblemResId: Int?,
    deletingBookId: String?,
    coverFileFor: (Book) -> File?,
    onAddBook: () -> Unit,
    onOpenBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    showTutorialHint: Boolean = false,
    previewCovers: Map<String, Int> = emptyMap(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }
    var pendingDeletionId by rememberSaveable { mutableStateOf<String?>(null) }
    var languageDialogOpen by rememberSaveable { mutableStateOf(false) }
    val untitledLabel = stringResource(R.string.library_untitled_epub)
    val visibleBooks = remember(books, query, filter, untitledLabel) {
        filterBooks(books, query, filter, untitledLabel)
    }
    val currentLanguage = rememberCurrentAppLanguage()
    if (languageDialogOpen) {
        AppLanguageDialog(
            selected = currentLanguage,
            onSelect = { selected ->
                languageDialogOpen = false
                applyAppLanguage(selected)
            },
            onDismiss = { languageDialogOpen = false },
        )
    }
    val pendingDeletion = books.firstOrNull { it.id == pendingDeletionId }
    if (pendingDeletion != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletionId = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = { Text(stringResource(R.string.library_delete_message, pendingDeletion.displayTitle())) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeletionId = null
                    onDeleteBook(pendingDeletion.id)
                }) {
                    Text(stringResource(R.string.library_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletionId = null }) {
                    Text(stringResource(R.string.library_cancel))
                }
            },
        )
    }

    val colors = MaterialTheme.colorScheme
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(
        containerColor = colors.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (!keyboardVisible) {
                ExtendedFloatingActionButton(
                    onClick = onAddBook,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    text = { Text(stringResource(R.string.library_add_book), fontSize = 14.sp) },
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(if (keyboardVisible) 12.dp else 48.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.library_title),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                        .semantics { heading() },
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                )
                IconButton(
                    onClick = { languageDialogOpen = true },
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.library_settings),
                        tint = colors.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            LibrarySearch(query, onQueryChange = { query = it })
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in LibraryFilter.entries) {
                    val label = when (option) {
                        LibraryFilter.ALL -> R.string.library_filter_all
                        LibraryFilter.READING -> R.string.library_filter_reading
                        LibraryFilter.FINISHED -> R.string.library_filter_finished
                    }
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(stringResource(label), fontSize = 12.sp) },
                    )
                }
            }
            if (showTutorialHint) {
                Surface(
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.library_tutorial_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (openingProblemResId != null) {
                Text(
                    text = stringResource(openingProblemResId),
                    modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = if (keyboardVisible) 12.dp else 96.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (visibleBooks.isEmpty()) {
                    item(key = "empty", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        val message = when {
                            books.isEmpty() -> R.string.library_empty
                            query.isNotBlank() -> R.string.library_no_search_results
                            else -> R.string.library_no_filter_results
                        }
                        Text(
                            text = stringResource(message),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                items(visibleBooks, key = { it.id }, contentType = { "book" }) { book ->
                    val cover = remember(book.id, book.coverFileName) { coverFileFor(book) }
                    LibraryBookCard(
                        book = book,
                        cover = cover,
                        previewCover = previewCovers[book.id],
                        canOpen = deletingBookId != book.id,
                        canDelete = deletingBookId == null,
                        onOpen = { onOpenBook(book.id) },
                        onDelete = { pendingDeletionId = book.id },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySearch(query: String, onQueryChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val searchLabel = stringResource(R.string.library_search_placeholder)
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = searchLabel },
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(searchLabel, modifier = Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        trailingIcon = {
            if (query.isEmpty()) {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(21.dp))
            } else {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.library_clear_search))
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.primaryContainer,
            unfocusedContainerColor = colors.primaryContainer,
            focusedTextColor = colors.onPrimaryContainer,
            unfocusedTextColor = colors.onPrimaryContainer,
            focusedPlaceholderColor = colors.onPrimaryContainer,
            unfocusedPlaceholderColor = colors.onPrimaryContainer,
            focusedTrailingIconColor = colors.onPrimaryContainer,
            unfocusedTrailingIconColor = colors.onPrimaryContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun LibraryBookCard(
    book: Book,
    cover: File?,
    previewCover: Int?,
    canOpen: Boolean,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val progress = book.progress.fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val locale = LocalConfiguration.current.locales[0]
    val percentFormat = remember(locale) { NumberFormat.getPercentInstance(locale) }
    val status = stringResource(
        when (book.status) {
            ReadingStatus.NONE -> R.string.library_status_unread
            ReadingStatus.WANT_TO_READ -> R.string.library_status_planned
            ReadingStatus.READING -> R.string.library_filter_reading
            ReadingStatus.FINISHED -> R.string.library_filter_finished
            ReadingStatus.ABANDONED -> R.string.library_status_abandoned
        }
    )
    var menuExpanded by remember { mutableStateOf(false) }
    var coverLoaded by remember(cover) { mutableStateOf(false) }
    var coverFailed by remember(cover) { mutableStateOf(false) }
    Box {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    enabled = canOpen,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.library_open_book),
                    onClick = onOpen,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    previewCover != null -> Image(
                        painterResource(previewCover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                    cover != null && !coverFailed -> {
                        AsyncImage(
                            model = cover,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            onSuccess = { coverLoaded = true },
                            onError = { coverFailed = true },
                        )
                        if (!coverLoaded) NeutralCover()
                    }
                    else -> NeutralCover()
                }
            }
            val displayTitle = book.displayTitle()
            Spacer(Modifier.height(10.dp))
            Text(
                text = displayTitle,
                modifier = Modifier.fillMaxWidth(),
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = book.author?.takeIf { it.isNotBlank() } ?: stringResource(R.string.library_unknown_author),
                color = colors.onSurface,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val formattedProgress = percentFormat.format(progress)
                .replace("\u00A0%", "%")
                .replace("\u202F%", "%")
                .replace(" %", "%")
            Text(
                text = stringResource(R.string.library_status_progress, status, formattedProgress),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp).clearAndSetSemantics {},
                trackColor = colors.surfaceContainerHigh,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            IconButton(
                onClick = { menuExpanded = true },
                enabled = canDelete,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                ),
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.library_book_menu, book.displayTitle()))
            }
            DropdownMenu(expanded = menuExpanded && canDelete, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_delete)) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun NeutralCover() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
        contentDescription = null,
        modifier = Modifier.size(40.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
