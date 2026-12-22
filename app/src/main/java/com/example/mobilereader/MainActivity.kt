package com.example.mobilereader

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mobilereader.data.AiSettings
import com.example.mobilereader.data.AppSettings
import com.example.mobilereader.data.SettingsRepository
import com.example.mobilereader.data.model.Book
import com.example.mobilereader.ui.library.LibraryScreen
import com.example.mobilereader.ui.reader.ReaderScreen
import com.example.mobilereader.ui.settings.ProfileEntryOrigin
import com.example.mobilereader.ui.settings.ProfileFlowScreen
import com.example.mobilereader.ui.settings.ProfileFlowState
import com.example.mobilereader.ui.settings.SettingsScreen
import com.example.mobilereader.ui.settings.SignInScreen
import com.example.mobilereader.ui.settings.handleBack
import com.example.mobilereader.ui.settings.openProfileSettings
import com.example.mobilereader.ui.settings.openSignIn
import com.example.mobilereader.ui.settings.restoreProfileFlowState
import com.example.mobilereader.ui.theme.MobileReaderTheme
import com.example.mobilereader.ui.theme.isDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class VolumeKeyPhase {
    PRESS,
    REPEAT,
    RELEASE,
}

internal sealed interface BookRoute {
    data object Starting : BookRoute
    data object Library : BookRoute
    data object Picking : BookRoute
    data object Importing : BookRoute
    data class Reading(val bookId: String) : BookRoute
}

internal fun initialBookRoute(
    hasSavedState: Boolean,
    savedBookId: String?,
    savedRoute: String?,
    books: List<Book>,
): BookRoute = if (hasSavedState) {
    when {
        savedRoute == "picking" -> BookRoute.Picking
        savedRoute == "importing" -> BookRoute.Library
        savedBookId != null && books.any { it.id == savedBookId } -> BookRoute.Reading(savedBookId)
        else -> BookRoute.Library
    }
} else {
    books.filter { it.fileName != null && it.lastOpenedAtMillis != null }
        .maxByOrNull { it.lastOpenedAtMillis ?: 0L }
        ?.let { BookRoute.Reading(it.id) } ?: BookRoute.Library
}

class MainActivity : AppCompatActivity() {
    var volumeKeyHandler: ((forward: Boolean, phase: VolumeKeyPhase) -> Boolean)? = null

    private enum class VolumePressState {
        CAPTURED,
        PASSTHROUGH,
    }

    private var volumeUpPressState: VolumePressState? = null
    private var volumeDownPressState: VolumePressState? = null
    private val readerApplication by lazy { application as MobileReaderApp }
    private val bookRepository get() = readerApplication.bookRepository
    private val libraryActions get() = readerApplication.libraryActions
    private var bookRoute by mutableStateOf<BookRoute>(BookRoute.Starting)
    private var profileFlow by mutableStateOf<ProfileFlowState?>(null)
    private var restoredPickerPending = false
    @get:StringRes
    private var openingProblemResId by mutableStateOf<Int?>(null)
    private val openBookPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { selectedUri ->
            restoredPickerPending = false
            if (selectedUri == null) {
                bookRoute = BookRoute.Library
            } else {
                bookRoute = BookRoute.Importing
                importSelectedBook(selectedUri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val bootTheme = SettingsRepository.bootTheme(this)
        val bootDynamicColor = SettingsRepository.bootDynamicColor(this)
        if (bootTheme.isDark()) {
            window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            window.statusBarColor = android.graphics.Color.BLACK
            window.navigationBarColor = android.graphics.Color.BLACK
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openingProblemResId = savedInstanceState?.getInt("libraryProblemResId", 0)?.takeIf { it != 0 }
        profileFlow = restoreProfileFlowState(
            originName = savedInstanceState?.getString("profileFlowOrigin"),
            screenName = savedInstanceState?.getString("profileFlowScreen"),
        )
        if (libraryActions.importing.value) {
            bookRoute = BookRoute.Importing
        }
        lifecycleScope.launch {
            val savedRoute = savedInstanceState?.getString("bookRoute")
            try {
                bookRepository.initialize()
                if (libraryActions.importing.value) {
                    bookRoute = BookRoute.Importing
                } else if (bookRoute == BookRoute.Starting) {
                    bookRoute = initialBookRoute(
                        hasSavedState = savedInstanceState != null && savedRoute != "starting",
                        savedBookId = savedInstanceState?.getString("selectedBookId"),
                        savedRoute = savedRoute,
                        books = bookRepository.books.value,
                    )
                    restoredPickerPending = bookRoute == BookRoute.Picking
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) clearStalePicker()
                }
            } catch (problem: CancellationException) {
                throw problem
            } catch (problem: Exception) {
                showLibraryCheckError(problem)
                if (!libraryActions.importing.value) {
                    bookRoute = BookRoute.Library
                }
            }
        }
        setContent {
            val appSettings by readerApplication.settingsRepository.appSettings
                .collectAsStateWithLifecycle(
                    initialValue = AppSettings(
                        theme = bootTheme,
                        dynamicColor = bootDynamicColor,
                    ),
                )
            val readerTutorialPending by readerApplication.settingsRepository.readerTutorialPending
                .collectAsStateWithLifecycle(initialValue = null)
            val aiSettings by readerApplication.settingsRepository.aiSettings
                .collectAsStateWithLifecycle(initialValue = AiSettings())
            val deletingBookId by libraryActions.deletingBookId.collectAsStateWithLifecycle()
            val actionEvent by libraryActions.event.collectAsStateWithLifecycle()
            LaunchedEffect(actionEvent) {
                val pending = actionEvent ?: return@LaunchedEffect
                when (pending) {
                    is LibraryActionEvent.Imported -> {
                        bookRepository.initialize()
                        openStoredBook(pending.bookId)
                    }
                    LibraryActionEvent.ImportFailed -> {
                        openingProblemResId = R.string.library_import_error
                        bookRoute = BookRoute.Library
                    }
                    LibraryActionEvent.DeleteFailed -> {
                        openingProblemResId = R.string.library_delete_error
                    }
                }
                libraryActions.consumeEvent(pending)
            }
            LaunchedEffect(appSettings.theme, appSettings.dynamicColor) {
                SettingsRepository.rememberBootAppearance(
                    this@MainActivity,
                    appSettings.theme,
                    appSettings.dynamicColor,
                )
            }
            val libraryState = rememberSaveableStateHolder()
            MobileReaderTheme(
                appSettings.theme,
                appSettings.dynamicColor
            ) {
                val colorScheme = MaterialTheme.colorScheme
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !appSettings.theme.isDark()
                    controller.isAppearanceLightNavigationBars = !appSettings.theme.isDark()
                    window.statusBarColor = colorScheme.background.toArgb()
                    window.navigationBarColor = colorScheme.background.toArgb()
                }
                LaunchedEffect(profileFlow != null, appSettings.theme, colorScheme) {
                    if (profileFlow != null) {
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                        controller.show(WindowInsetsCompat.Type.systemBars())
                        controller.isAppearanceLightStatusBars = !appSettings.theme.isDark()
                        controller.isAppearanceLightNavigationBars = !appSettings.theme.isDark()
                        window.statusBarColor = colorScheme.background.toArgb()
                        window.navigationBarColor = colorScheme.background.toArgb()
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    when (val route = bookRoute) {
                        is BookRoute.Reading -> {
                            val returnToLibrary = { bookRoute = BookRoute.Library }
                            BackHandler(enabled = profileFlow == null, onBack = returnToLibrary)
                            ReaderScreen(
                                bookId = route.bookId,
                                onBack = returnToLibrary,
                                onMissing = {
                                    openingProblemResId = R.string.library_book_missing
                                    returnToLibrary()
                                },
                                onDeleteBook = {
                                    returnToLibrary()
                                    deleteBook(route.bookId)
                                },
                                onOpenProfileSettings = {
                                    profileFlow = openProfileSettings(ProfileEntryOrigin.READER)
                                },
                                systemBarsActive = profileFlow == null,
                            )
                        }
                        BookRoute.Starting, BookRoute.Picking, BookRoute.Importing -> BookLoadingScreen()
                        BookRoute.Library -> libraryState.SaveableStateProvider("library") {
                            LaunchedEffect(Unit) {
                                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                    try {
                                        bookRepository.refreshSources()
                                    } catch (problem: CancellationException) {
                                        throw problem
                                    } catch (problem: Exception) {
                                        showLibraryCheckError(problem)
                                    }
                                }
                            }
                            val books by bookRepository.books.collectAsStateWithLifecycle()
                            LibraryScreen(
                                books = books,
                                openingProblemResId = openingProblemResId,
                                deletingBookId = deletingBookId,
                                showTutorialHint = readerTutorialPending == true,
                                coverFileFor = bookRepository::coverFileFor,
                                onAddBook = ::pickBook,
                                onOpenBook = ::openStoredBook,
                                onDeleteBook = ::deleteBook,
                                onOpenSettings = {
                                    profileFlow = openProfileSettings(ProfileEntryOrigin.LIBRARY)
                                },
                            )
                        }
                    }

                    val activeProfileFlow = profileFlow
                    if (activeProfileFlow != null) {
                        BackHandler {
                            profileFlow = activeProfileFlow.handleBack()
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {},
                        ) {
                            when (activeProfileFlow.screen) {
                                ProfileFlowScreen.SETTINGS -> SettingsScreen(
                                    theme = appSettings.theme,
                                    aiSettings = aiSettings,
                                    showAppLanguageRow = activeProfileFlow.origin == ProfileEntryOrigin.LIBRARY,
                                    onToggleTheme = { targetTheme ->
                                        lifecycleScope.launch {
                                            readerApplication.settingsRepository.updateApp {
                                                it.copy(theme = targetTheme)
                                            }
                                        }
                                    },
                                    onExplanationLanguageChange = { language ->
                                        lifecycleScope.launch {
                                            readerApplication.settingsRepository.updateAiSettings {
                                                it.copy(explanationLanguage = language)
                                            }
                                        }
                                    },
                                    onParagraphsSentToAiChange = { count ->
                                        lifecycleScope.launch {
                                            readerApplication.settingsRepository.updateAiSettings {
                                                it.copy(paragraphsSentToAi = count)
                                            }
                                        }
                                    },
                                    onSignOut = {
                                        profileFlow = activeProfileFlow.openSignIn()
                                    },
                                )
                                ProfileFlowScreen.SIGN_IN -> SignInScreen()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("libraryProblemResId", openingProblemResId ?: 0)
        outState.putString("selectedBookId", (bookRoute as? BookRoute.Reading)?.bookId)
        outState.putString("profileFlowOrigin", profileFlow?.origin?.name)
        outState.putString("profileFlowScreen", profileFlow?.screen?.name)
        outState.putString("bookRoute", when (bookRoute) {
            BookRoute.Starting -> "starting"
            BookRoute.Library -> "library"
            BookRoute.Picking -> "picking"
            BookRoute.Importing -> "importing"
            is BookRoute.Reading -> "reading"
        })
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        clearStalePicker()
    }

    private fun clearStalePicker() {
        if (restoredPickerPending) {
            window.decorView.post {
                if (restoredPickerPending && bookRoute == BookRoute.Picking) {
                    restoredPickerPending = false
                    bookRoute = BookRoute.Library
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (profileFlow != null) {
            return super.onKeyDown(keyCode, event)
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            val forward = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
            val pressState = if (forward) {
                volumeDownPressState
            } else {
                volumeUpPressState
            }
            val isInitialDown = event == null || event.repeatCount == 0

            if (isInitialDown) {
                if (pressState == VolumePressState.CAPTURED) {
                    volumeKeyHandler?.invoke(forward, VolumeKeyPhase.RELEASE)
                }
                val newPressState = if (
                    volumeKeyHandler?.invoke(forward, VolumeKeyPhase.PRESS) == true
                ) {
                    VolumePressState.CAPTURED
                } else {
                    VolumePressState.PASSTHROUGH
                }
                if (forward) {
                    volumeDownPressState = newPressState
                } else {
                    volumeUpPressState = newPressState
                }
                if (newPressState == VolumePressState.CAPTURED) {
                    return true
                }
            } else if (pressState == VolumePressState.CAPTURED) {
                volumeKeyHandler?.invoke(forward, VolumeKeyPhase.REPEAT)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (profileFlow != null) {
            return super.onKeyUp(keyCode, event)
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            val pressState = if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                val previousState = volumeDownPressState
                volumeDownPressState = null
                previousState
            } else {
                val previousState = volumeUpPressState
                volumeUpPressState = null
                previousState
            }
            if (pressState == VolumePressState.CAPTURED) {
                volumeKeyHandler?.invoke(
                    keyCode == KeyEvent.KEYCODE_VOLUME_DOWN,
                    VolumeKeyPhase.RELEASE,
                )
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun pickBook() {
        if (bookRoute != BookRoute.Library) return
        openingProblemResId = null
        bookRoute = BookRoute.Picking
        try {
            openBookPicker.launch(arrayOf("application/epub+zip", "application/octet-stream", "application/zip"))
        } catch (problem: Exception) {
            Log.w("MobileReader", "Could not open the document picker", problem)
            openingProblemResId = R.string.library_picker_error
            bookRoute = BookRoute.Library
        }
    }

    private fun showLibraryCheckError(problem: Exception) {
        Log.w("MobileReader", "Could not check the library", problem)
        if (openingProblemResId == null) openingProblemResId = R.string.library_check_error
    }

    private fun openStoredBook(bookId: String) {
        if (libraryActions.deletingBookId.value == bookId) return
        if (bookRepository.bookById(bookId) == null) {
            openingProblemResId = R.string.library_book_missing
            bookRoute = BookRoute.Library
            return
        }
        openingProblemResId = null
        bookRoute = BookRoute.Reading(bookId)
    }

    private fun deleteBook(bookId: String) {
        openingProblemResId = null
        libraryActions.startDelete(bookId)
    }

    private fun importSelectedBook(selectedUri: Uri) {
        openingProblemResId = null
        libraryActions.startImport(selectedUri)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator()
    }
}
