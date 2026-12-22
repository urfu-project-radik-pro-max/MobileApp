package com.example.mobilereader.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.mobilereader.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@kotlinx.serialization.Serializable(with = ReaderFontSerializer::class)
enum class ReaderFont { LITERATA, SERIF, SANS }

object ReaderFontSerializer : KSerializer<ReaderFont> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ReaderFont", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): ReaderFont {
        val storedName = decoder.decodeString()
        return ReaderFont.entries.firstOrNull { font -> font.name == storedName }
            ?: ReaderFont.LITERATA
    }

    override fun serialize(encoder: Encoder, value: ReaderFont) {
        encoder.encodeString(value.name)
    }
}

@kotlinx.serialization.Serializable
enum class PageMargins(val dp: Int) {
    DP_6(6),
    DP_10(10),
    DP_14(14),
    DP_17(17),
    DP_20(20),
    DP_24(24),
    DP_28(28),
    DP_34(34),
    DP_40(40),
}


@kotlinx.serialization.Serializable
enum class AppTheme { WHITE, OLED }


@kotlinx.serialization.Serializable
data class ReaderSettings(
    val fontSizeSp: Float = 18f,
    val lineHeight: Float = 1.5f,
    val font: ReaderFont = ReaderFont.LITERATA,

    val pageMargins: PageMargins = PageMargins.DP_20,

    val startChaptersOnNewPage: Boolean = true,

    val showPageCount: Boolean = true,
    val showChapterPagesLeft: Boolean = false,

    val pageTurnAnimationEnabled: Boolean = true,
    val edgeTapPagingEnabled: Boolean = true,
    val brightnessGestureEnabled: Boolean = true,

    @kotlinx.serialization.Transient
    val centerHeadings: Boolean = false,
)


@kotlinx.serialization.Serializable
data class AppSettings(
    val theme: AppTheme = AppTheme.WHITE,
    val dynamicColor: Boolean = false,
    val keepScreenOn: Boolean = true,
    val volumeKeyPaging: Boolean = true,
    val centerHeadings: Boolean = false,
    val autoHideReturnButton: Boolean = true,
    val autoInvertImages: Boolean = true,
)

private val defaultTranslationServerAddress = if (BuildConfig.DEBUG) {
    "http://192.168.2.100:8000/api/contextual-translation"
} else {
    ""
}

data class TranslationSettings(
    val contextPageCount: Int = 2,
    val instruction: String = "",
    val serverAddress: String = defaultTranslationServerAddress,
)

@kotlinx.serialization.Serializable
enum class ExplanationLanguage(val code: String) {
    ENGLISH("en"),
    RUSSIAN("ru"),
}

val AI_CONTEXT_PARAGRAPH_OPTIONS: List<Int> = listOf(1, 3, 5, 7)

data class AiSettings(
    val explanationLanguage: ExplanationLanguage = ExplanationLanguage.RUSSIAN,
    val paragraphsSentToAi: Int = 3,
)


private val Context.settingsDataStore by preferencesDataStore(
    name = "reader_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

internal object PageMarginsSettingsStore {
    private val key = stringPreferencesKey("page_margins")

    fun read(preferences: Preferences): PageMargins =
        preferences[key]?.let { name -> PageMargins.entries.firstOrNull { it.name == name } }
            ?: PageMargins.DP_20

    fun write(preferences: MutablePreferences, margins: PageMargins) {
        preferences[key] = margins.name
    }
}

internal object ReaderGestureSettingsStore {
    private val edgeTapPagingEnabled = booleanPreferencesKey("edge_tap_paging_enabled")
    private val brightnessGestureEnabled = booleanPreferencesKey("brightness_gesture_enabled")

    fun readEdgeTapPagingEnabled(preferences: Preferences): Boolean {
        return preferences[edgeTapPagingEnabled] ?: true
    }

    fun readBrightnessGestureEnabled(preferences: Preferences): Boolean {
        return preferences[brightnessGestureEnabled] ?: true
    }

    fun write(preferences: MutablePreferences, settings: ReaderSettings) {
        preferences[edgeTapPagingEnabled] = settings.edgeTapPagingEnabled
        preferences[brightnessGestureEnabled] = settings.brightnessGestureEnabled
    }
}

internal object ReaderTutorialSettingsStore {
    private val readerTutorialPending = booleanPreferencesKey("readerTutorialPending")

    fun readPending(preferences: Preferences): Boolean =
        preferences[readerTutorialPending] ?: true

    fun writePending(preferences: MutablePreferences, pending: Boolean) {
        preferences[readerTutorialPending] = pending
    }
}

internal object AiSettingsStore {
    private val explanationLanguage = stringPreferencesKey("ai_explanation_language")
    private val paragraphsSentToAi = intPreferencesKey("ai_paragraphs_sent_to_ai")

    fun normalizeParagraphCount(count: Int): Int =
        if (count in AI_CONTEXT_PARAGRAPH_OPTIONS) count else 3

    fun read(preferences: Preferences): AiSettings {
        val storedLang = preferences[explanationLanguage]
        val language = storedLang
            ?.let { name -> ExplanationLanguage.entries.firstOrNull { it.name == name } }
            ?: ExplanationLanguage.RUSSIAN
        val paragraphs = normalizeParagraphCount(preferences[paragraphsSentToAi] ?: 3)
        return AiSettings(
            explanationLanguage = language,
            paragraphsSentToAi = paragraphs,
        )
    }

    fun write(preferences: MutablePreferences, settings: AiSettings) {
        preferences[explanationLanguage] = settings.explanationLanguage.name
        preferences[paragraphsSentToAi] = normalizeParagraphCount(settings.paragraphsSentToAi)
    }
}

class SettingsRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val onAppearanceSaved: (AppTheme, Boolean) -> Unit,
) {
    constructor(context: Context) : this(
        dataStore = context.settingsDataStore,
        onAppearanceSaved = { theme, dynamicColor ->
            rememberBootAppearance(context, theme, dynamicColor)
        },
    )

    private object Keys {
        val fontSize = floatPreferencesKey("font_size_sp")
        val lineHeight = floatPreferencesKey("line_height")
        val font = stringPreferencesKey("font")
        val chapterNewPage = booleanPreferencesKey("chapter_new_page")
        val showPageCount = booleanPreferencesKey("show_page_count")
        val chapterPagesLeft = booleanPreferencesKey("chapter_pages_left")
        val pageTurnAnimationEnabled = booleanPreferencesKey("page_turn_animation_enabled")

        val appTheme = stringPreferencesKey("app_theme_v2")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val volumeKeyPaging = booleanPreferencesKey("volume_key_paging")
        val centerHeadings = booleanPreferencesKey("center_headings")
        val autoHideReturnButton = booleanPreferencesKey("auto_hide_return_button")
        val autoInvertImages = booleanPreferencesKey("auto_invert_images")
        val translationContextPageCount = intPreferencesKey("translation_context_page_count")
        val translationInstruction = stringPreferencesKey("translation_instruction")
        val translationServerAddress = stringPreferencesKey("translation_server_address")
    }


    private val safeData: Flow<Preferences> =
        dataStore.data.catch { error ->
            if (error is IOException || error is CorruptionException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val settings: Flow<ReaderSettings> =
        safeData.map { it.readReaderSettings() }.distinctUntilChanged()

    val appSettings: Flow<AppSettings> =
        safeData.map { it.readAppSettings() }.distinctUntilChanged()

    val translationSettings: Flow<TranslationSettings> =
        safeData.map { preferences ->
            TranslationSettings(
                contextPageCount = (preferences[Keys.translationContextPageCount] ?: 2).coerceIn(1, 5),
                instruction = preferences[Keys.translationInstruction].orEmpty(),
                serverAddress = preferences[Keys.translationServerAddress] ?: defaultTranslationServerAddress,
            )
        }.distinctUntilChanged()

    val readerTutorialPending: Flow<Boolean> =
        safeData.map(ReaderTutorialSettingsStore::readPending).distinctUntilChanged()

    val aiSettings: Flow<AiSettings> =
        safeData.map(AiSettingsStore::read).distinctUntilChanged()

    suspend fun setReaderTutorialPending(pending: Boolean) {
        dataStore.edit { preferences ->
            ReaderTutorialSettingsStore.writePending(preferences, pending)
        }
    }

    suspend fun updateAiSettings(transform: (AiSettings) -> AiSettings) {
        dataStore.edit { preferences ->
            val current = AiSettingsStore.read(preferences)
            val updated = transform(current)
            AiSettingsStore.write(preferences, updated)
        }
    }

    suspend fun updateTranslationSettings(transform: (TranslationSettings) -> TranslationSettings) {
        dataStore.edit { preferences ->
            val current = TranslationSettings(
                contextPageCount = (preferences[Keys.translationContextPageCount] ?: 2).coerceIn(1, 5),
                instruction = preferences[Keys.translationInstruction].orEmpty(),
                serverAddress = preferences[Keys.translationServerAddress] ?: defaultTranslationServerAddress,
            )
            val updated = transform(current)
            preferences[Keys.translationContextPageCount] = updated.contextPageCount.coerceIn(1, 5)
            preferences[Keys.translationInstruction] = updated.instruction.take(2000)
            preferences[Keys.translationServerAddress] = updated.serverAddress.trim()
        }
    }

    suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.readReaderSettings())
            prefs[Keys.fontSize] = updated.fontSizeSp
            prefs[Keys.lineHeight] = updated.lineHeight
            prefs[Keys.font] = updated.font.name
            PageMarginsSettingsStore.write(prefs, updated.pageMargins)
            prefs[Keys.chapterNewPage] = updated.startChaptersOnNewPage
            prefs[Keys.showPageCount] = updated.showPageCount
            prefs[Keys.chapterPagesLeft] = updated.showChapterPagesLeft
            prefs[Keys.pageTurnAnimationEnabled] = updated.pageTurnAnimationEnabled
            ReaderGestureSettingsStore.write(prefs, updated)
        }
    }

    suspend fun updateApp(transform: (AppSettings) -> AppSettings) {
        var saved: AppSettings? = null
        dataStore.edit { prefs ->
            val updated = transform(prefs.readAppSettings())
            saved = updated
            prefs[Keys.appTheme] = updated.theme.name
            prefs[Keys.dynamicColor] = updated.dynamicColor
            prefs[Keys.keepScreenOn] = updated.keepScreenOn
            prefs[Keys.volumeKeyPaging] = updated.volumeKeyPaging
            prefs[Keys.centerHeadings] = updated.centerHeadings
            prefs[Keys.autoHideReturnButton] = updated.autoHideReturnButton
            prefs[Keys.autoInvertImages] = updated.autoInvertImages
        }
        saved?.let { onAppearanceSaved(it.theme, it.dynamicColor) }
    }

    private fun Preferences.readReaderSettings(): ReaderSettings {
        val defaults = ReaderSettings()
        return ReaderSettings(
            fontSizeSp = this[Keys.fontSize] ?: defaults.fontSizeSp,
            lineHeight = this[Keys.lineHeight] ?: defaults.lineHeight,
            font = enumOrDefault(this[Keys.font], defaults.font),
            pageMargins = PageMarginsSettingsStore.read(this),
            startChaptersOnNewPage = this[Keys.chapterNewPage] ?: defaults.startChaptersOnNewPage,
            showPageCount = this[Keys.showPageCount] ?: defaults.showPageCount,
            showChapterPagesLeft = this[Keys.chapterPagesLeft] ?: defaults.showChapterPagesLeft,
            pageTurnAnimationEnabled = this[Keys.pageTurnAnimationEnabled]
                ?: defaults.pageTurnAnimationEnabled,
            edgeTapPagingEnabled = ReaderGestureSettingsStore.readEdgeTapPagingEnabled(this),
            brightnessGestureEnabled = ReaderGestureSettingsStore.readBrightnessGestureEnabled(this),
        )
    }

    private fun Preferences.readAppSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = enumOrDefault(this[Keys.appTheme], defaults.theme),
            dynamicColor = this[Keys.dynamicColor] ?: defaults.dynamicColor,
            keepScreenOn = this[Keys.keepScreenOn] ?: defaults.keepScreenOn,
            volumeKeyPaging = this[Keys.volumeKeyPaging] ?: defaults.volumeKeyPaging,
            centerHeadings = this[Keys.centerHeadings] ?: defaults.centerHeadings,
            autoHideReturnButton = this[Keys.autoHideReturnButton] ?: defaults.autoHideReturnButton,
            autoInvertImages = this[Keys.autoInvertImages] ?: defaults.autoInvertImages,
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    companion object {
        private const val BOOT_PREFS = "boot_hints"
        private const val KEY_THEME = "app_theme"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"


        fun bootTheme(context: Context): AppTheme {
            val name = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_THEME, null)
            return name?.let { runCatching { AppTheme.valueOf(it) }.getOrNull() } ?: AppTheme.WHITE
        }

        fun bootDynamicColor(context: Context): Boolean =
            context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_DYNAMIC_COLOR, AppSettings().dynamicColor)

        fun rememberBootAppearance(
            context: Context,
            theme: AppTheme,
            dynamicColor: Boolean,
        ) {
            if (bootTheme(context) == theme && bootDynamicColor(context) == dynamicColor) return
            context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME, theme.name)
                .putBoolean(KEY_DYNAMIC_COLOR, dynamicColor)
                .apply()
        }
    }
}
