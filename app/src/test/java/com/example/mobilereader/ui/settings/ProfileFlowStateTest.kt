package com.example.mobilereader.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileFlowStateTest {
    @Test
    fun openingStartsAtSettingsWithRequestedOrigin() {
        assertEquals(
            ProfileFlowState(ProfileEntryOrigin.LIBRARY, ProfileFlowScreen.SETTINGS),
            openProfileSettings(ProfileEntryOrigin.LIBRARY),
        )
        assertEquals(
            ProfileFlowState(ProfileEntryOrigin.READER, ProfileFlowScreen.SETTINGS),
            openProfileSettings(ProfileEntryOrigin.READER),
        )
    }

    @Test
    fun openSignInAndHandleBackPreserveOrigin() {
        val readerSettings = openProfileSettings(ProfileEntryOrigin.READER)
        val readerSignIn = readerSettings.openSignIn()
        assertEquals(
            ProfileFlowState(ProfileEntryOrigin.READER, ProfileFlowScreen.SIGN_IN),
            readerSignIn,
        )
        assertEquals(readerSettings, readerSignIn.handleBack())
        assertNull(readerSettings.handleBack())
    }

    @Test
    fun restoreProfileFlowStateRoundTripsValidValuesAndRejectsInvalid() {
        val restored = restoreProfileFlowState("LIBRARY", "SIGN_IN")
        assertEquals(
            ProfileFlowState(ProfileEntryOrigin.LIBRARY, ProfileFlowScreen.SIGN_IN),
            restored,
        )
        assertNull(restoreProfileFlowState(null, "SETTINGS"))
        assertNull(restoreProfileFlowState("LIBRARY", null))
        assertNull(restoreProfileFlowState("UNKNOWN", "SETTINGS"))
        assertNull(restoreProfileFlowState("READER", "UNKNOWN"))
    }
}
