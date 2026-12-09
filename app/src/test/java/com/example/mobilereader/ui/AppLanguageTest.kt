package com.example.mobilereader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun parsesLanguageTagsToSupportedOptions() {
        assertEquals(AppLanguage.SYSTEM, appLanguageFromTags(""))
        assertEquals(AppLanguage.SYSTEM, appLanguageFromTags("   "))
        assertEquals(AppLanguage.SYSTEM, appLanguageFromTags("fr-FR"))
        assertEquals(AppLanguage.RUSSIAN, appLanguageFromTags("ru"))
        assertEquals(AppLanguage.RUSSIAN, appLanguageFromTags("ru-RU,en-US"))
        assertEquals(AppLanguage.ENGLISH, appLanguageFromTags("en"))
        assertEquals(AppLanguage.ENGLISH, appLanguageFromTags("en-GB"))
    }

    @Test
    fun buildsExpectedLocaleLists() {
        assertTrue(localeListFor(AppLanguage.SYSTEM).isEmpty)
        assertEquals("ru", localeListFor(AppLanguage.RUSSIAN).toLanguageTags())
        assertEquals("en", localeListFor(AppLanguage.ENGLISH).toLanguageTags())
    }
}
