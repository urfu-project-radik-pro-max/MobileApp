package com.example.mobilereader

import android.app.Application
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.svg.SvgDecoder
import com.example.mobilereader.data.BookRepository
import com.example.mobilereader.data.ReaderSettings
import com.example.mobilereader.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface LibraryActionEvent {
    data class Imported(val bookId: String) : LibraryActionEvent
    data object ImportFailed : LibraryActionEvent
    data object DeleteFailed : LibraryActionEvent
}

class LibraryActionCoordinator(
    private val bookRepository: BookRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val defaultReaderSettings: suspend () -> ReaderSettings = { ReaderSettings() },
) {
    private val mutableImporting = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = mutableImporting.asStateFlow()

    private val mutableDeletingBookId = MutableStateFlow<String?>(null)
    val deletingBookId: StateFlow<String?> = mutableDeletingBookId.asStateFlow()

    private val mutableEvent = MutableStateFlow<LibraryActionEvent?>(null)
    val event: StateFlow<LibraryActionEvent?> = mutableEvent.asStateFlow()

    private var deletionJob: Job? = null
    private var importJob: Job? = null

    fun startDelete(bookId: String) {
        if (mutableDeletingBookId.value != null || mutableImporting.value) return
        mutableDeletingBookId.value = bookId
        deletionJob = scope.launch {
            try {
                bookRepository.deleteBook(bookId)
            } catch (problem: CancellationException) {
                throw problem
            } catch (problem: Exception) {
                Log.w("MobileReader", "Could not finish deleting book", problem)
                mutableEvent.value = LibraryActionEvent.DeleteFailed
            } finally {
                mutableDeletingBookId.value = null
            }
        }
    }

    fun startImport(selectedUri: Uri) {
        if (mutableImporting.value) return
        mutableImporting.value = true
        importJob = scope.launch {
            try {
                deletionJob?.join()
                val importedBook = bookRepository.importAndActivateEpub(
                    selectedUri = selectedUri,
                    settings = defaultReaderSettings(),
                )
                mutableEvent.value = LibraryActionEvent.Imported(importedBook.id)
            } catch (problem: CancellationException) {
                throw problem
            } catch (problem: Exception) {
                Log.w("MobileReader", "Could not import EPUB", problem)
                mutableEvent.value = LibraryActionEvent.ImportFailed
            } finally {
                mutableImporting.value = false
            }
        }
    }

    fun consumeEvent(handled: LibraryActionEvent) {
        if (mutableEvent.value === handled) {
            mutableEvent.value = null
        }
    }
}

class MobileReaderApp : Application(), SingletonImageLoader.Factory {
    val bookRepository: BookRepository by lazy { BookRepository(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val libraryActions: LibraryActionCoordinator by lazy {
        LibraryActionCoordinator(
            bookRepository = bookRepository,
            defaultReaderSettings = { settingsRepository.settings.first() },
        )
    }

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreate() {
        super.onCreate()
        ComposeFoundationFlags.isNewContextMenuEnabled = false
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
}
