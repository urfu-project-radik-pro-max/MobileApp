package com.example.mobilereader.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AiSettingsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun defaultsAreRussianAndThreeParagraphs() {
        val defaults = AiSettingsStore.read(emptyPreferences())
        assertEquals(ExplanationLanguage.RUSSIAN, defaults.explanationLanguage)
        assertEquals(3, defaults.paragraphsSentToAi)
        assertEquals(listOf(1, 3, 5, 7), AI_CONTEXT_PARAGRAPH_OPTIONS)
    }

    @Test
    fun persistsAllLanguagesAndParagraphOptions() {
        val preferences = mutablePreferencesOf()
        for (language in ExplanationLanguage.entries) {
            for (count in AI_CONTEXT_PARAGRAPH_OPTIONS) {
                AiSettingsStore.write(
                    preferences,
                    AiSettings(explanationLanguage = language, paragraphsSentToAi = count),
                )
                val restored = AiSettingsStore.read(preferences)
                assertEquals(language, restored.explanationLanguage)
                assertEquals(count, restored.paragraphsSentToAi)
            }
        }
    }

    @Test
    fun invalidStoredValuesNormalizeToDefaults() {
        val preferences = mutablePreferencesOf(
            stringPreferencesKey("ai_explanation_language") to "FRENCH",
            intPreferencesKey("ai_paragraphs_sent_to_ai") to 99,
        )
        val restored = AiSettingsStore.read(preferences)
        assertEquals(ExplanationLanguage.RUSSIAN, restored.explanationLanguage)
        assertEquals(3, restored.paragraphsSentToAi)
    }

    @Test
    fun repositoryUpdateAiSettingsDoesNotAlterTranslationContextPageCount() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("settings.preferences_pb") },
        )
        val repository = SettingsRepository(
            dataStore = dataStore,
            onAppearanceSaved = { _, _ -> },
        )

        repository.updateTranslationSettings { it.copy(contextPageCount = 4) }
        repository.updateAiSettings {
            it.copy(
                explanationLanguage = ExplanationLanguage.ENGLISH,
                paragraphsSentToAi = 7,
            )
        }

        val ai = repository.aiSettings.first()
        val translation = repository.translationSettings.first()
        assertEquals(ExplanationLanguage.ENGLISH, ai.explanationLanguage)
        assertEquals(7, ai.paragraphsSentToAi)
        assertEquals(4, translation.contextPageCount)
    }
}
