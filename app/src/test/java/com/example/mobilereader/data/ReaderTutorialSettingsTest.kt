package com.example.mobilereader.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTutorialSettingsTest {
    @Test
    fun missingKeyDefaultsToPendingTrue() {
        assertTrue(ReaderTutorialSettingsStore.readPending(emptyPreferences()))
    }

    @Test
    fun persistsUnderReaderTutorialPendingKey() {
        val preferences = mutablePreferencesOf()
        val expectedKey = booleanPreferencesKey("readerTutorialPending")

        ReaderTutorialSettingsStore.writePending(preferences, false)

        assertEquals(false, preferences[expectedKey])
        assertFalse(ReaderTutorialSettingsStore.readPending(preferences))

        ReaderTutorialSettingsStore.writePending(preferences, true)

        assertEquals(true, preferences[expectedKey])
        assertTrue(ReaderTutorialSettingsStore.readPending(preferences))
    }
}
