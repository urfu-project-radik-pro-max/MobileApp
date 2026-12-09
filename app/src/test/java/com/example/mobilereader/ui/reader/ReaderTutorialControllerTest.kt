package com.example.mobilereader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTutorialControllerTest {
    @Test
    fun waitsForStoredFlagBeforeStarting() {
        assertFalse(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = null,
                activeStep = null,
                dismissedForVisit = false,
                paginationReady = true,
            ),
        )
    }

    @Test
    fun startsOnlyWhenPendingReadyAndNotDismissed() {
        assertTrue(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = true,
                activeStep = null,
                dismissedForVisit = false,
                paginationReady = true,
            ),
        )
        assertFalse(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = false,
                activeStep = null,
                dismissedForVisit = false,
                paginationReady = true,
            ),
        )
        assertFalse(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = true,
                activeStep = null,
                dismissedForVisit = true,
                paginationReady = true,
            ),
        )
        assertFalse(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = true,
                activeStep = ReaderTutorialStep.TOP_CONTROLS,
                dismissedForVisit = false,
                paginationReady = true,
            ),
        )
        assertFalse(
            ReaderTutorialController.shouldAutoStart(
                tutorialPending = true,
                activeStep = null,
                dismissedForVisit = false,
                paginationReady = false,
            ),
        )
    }

    @Test
    fun stepOrderAndPanelConfigurationMatchTourSpec() {
        assertEquals(ReaderTutorialStep.TOP_CONTROLS, ReaderTutorialStep.BOTTOM_CONTROLS.next())
        assertEquals(ReaderTutorialStep.READING_SETTINGS, ReaderTutorialStep.TOP_CONTROLS.next())
        assertEquals(ReaderTutorialStep.CONTEXTUAL_TRANSLATION, ReaderTutorialStep.READING_SETTINGS.next())
        assertEquals(ReaderTutorialStep.TRANSLATION_SETTINGS, ReaderTutorialStep.CONTEXTUAL_TRANSLATION.next())
        assertNull(ReaderTutorialStep.TRANSLATION_SETTINGS.next())

        assertTrue(ReaderTutorialStep.BOTTOM_CONTROLS.needsChromeVisible)
        assertFalse(ReaderTutorialStep.BOTTOM_CONTROLS.settingsPanelOpen)

        assertTrue(ReaderTutorialStep.TOP_CONTROLS.needsChromeVisible)
        assertFalse(ReaderTutorialStep.TOP_CONTROLS.settingsPanelOpen)

        assertTrue(ReaderTutorialStep.READING_SETTINGS.needsChromeVisible)
        assertTrue(ReaderTutorialStep.READING_SETTINGS.settingsPanelOpen)
        assertEquals(0, ReaderTutorialStep.READING_SETTINGS.settingsCategoryIndex)

        assertFalse(ReaderTutorialStep.CONTEXTUAL_TRANSLATION.needsChromeVisible)
        assertFalse(ReaderTutorialStep.CONTEXTUAL_TRANSLATION.settingsPanelOpen)
        assertNull(ReaderTutorialStep.CONTEXTUAL_TRANSLATION.settingsCategoryIndex)

        assertTrue(ReaderTutorialStep.TRANSLATION_SETTINGS.needsChromeVisible)
        assertTrue(ReaderTutorialStep.TRANSLATION_SETTINGS.settingsPanelOpen)
        assertEquals(2, ReaderTutorialStep.TRANSLATION_SETTINGS.settingsCategoryIndex)
        assertTrue(ReaderTutorialStep.TRANSLATION_SETTINGS.isFinal)
    }

    @Test
    fun backDismissesExampleSheetFirstThenExitsTourForVisit() {
        assertEquals(
            ReaderTutorialBackAction.DISMISS_EXAMPLE_SHEET,
            ReaderTutorialController.handleBack(
                activeStep = ReaderTutorialStep.CONTEXTUAL_TRANSLATION,
                exampleSheetVisible = true,
            ),
        )
        assertEquals(
            ReaderTutorialBackAction.EXIT_TOUR_FOR_VISIT,
            ReaderTutorialController.handleBack(
                activeStep = ReaderTutorialStep.CONTEXTUAL_TRANSLATION,
                exampleSheetVisible = false,
            ),
        )
        assertEquals(
            ReaderTutorialBackAction.NONE,
            ReaderTutorialController.handleBack(
                activeStep = null,
                exampleSheetVisible = false,
            ),
        )
    }
}
