package com.example.mobilereader.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.mobilereader.R
import com.example.mobilereader.data.translation.ContextualTranslationResponse
import com.example.mobilereader.data.translation.ContextualTranslationResult

internal enum class ReaderTutorialStep {
    BOTTOM_CONTROLS,
    TOP_CONTROLS,
    READING_SETTINGS,
    CONTEXTUAL_TRANSLATION,
    TRANSLATION_SETTINGS;

    val stepNumber: Int get() = ordinal + 1
    val totalSteps: Int get() = entries.size
    val isFinal: Boolean get() = this == TRANSLATION_SETTINGS
    val needsChromeVisible: Boolean get() = this != CONTEXTUAL_TRANSLATION
    val settingsPanelOpen: Boolean
        get() = this == READING_SETTINGS || this == TRANSLATION_SETTINGS
    val settingsCategoryIndex: Int?
        get() = when (this) {
            READING_SETTINGS -> 0
            TRANSLATION_SETTINGS -> 2
            else -> null
        }

    fun next(): ReaderTutorialStep? = entries.getOrNull(ordinal + 1)
}

internal enum class ReaderTutorialBackAction {
    NONE,
    DISMISS_EXAMPLE_SHEET,
    EXIT_TOUR_FOR_VISIT,
}

internal object ReaderTutorialController {
    fun shouldAutoStart(
        tutorialPending: Boolean?,
        activeStep: ReaderTutorialStep?,
        dismissedForVisit: Boolean,
        paginationReady: Boolean,
    ): Boolean = tutorialPending == true &&
        activeStep == null &&
        !dismissedForVisit &&
        paginationReady

    fun handleBack(
        activeStep: ReaderTutorialStep?,
        exampleSheetVisible: Boolean,
    ): ReaderTutorialBackAction = when {
        activeStep == null -> ReaderTutorialBackAction.NONE
        exampleSheetVisible -> ReaderTutorialBackAction.DISMISS_EXAMPLE_SHEET
        else -> ReaderTutorialBackAction.EXIT_TOUR_FOR_VISIT
    }
}

@Composable
internal fun tutorialPracticeTranslationState(): ContextualTranslationState.Success =
    ContextualTranslationState.Success(
        selectedText = stringResource(R.string.reader_tutorial_example_phrase),
        result = ContextualTranslationResult.Complete(
            ContextualTranslationResponse(
                translation = stringResource(R.string.reader_tutorial_example_translation),
                explanation = stringResource(R.string.reader_tutorial_example_explanation),
                nuance = stringResource(R.string.reader_tutorial_example_nuance),
            ),
        ),
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderTutorialCalloutOverlay(
    step: ReaderTutorialStep,
    colors: ReaderColors,
    topBarHeight: Dp,
    bottomBarHeight: Dp,
    onShowExample: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxCardHeight = when (step) {
        ReaderTutorialStep.READING_SETTINGS,
        ReaderTutorialStep.TRANSLATION_SETTINGS ->
            (screenHeight - bottomBarHeight - safePadding.calculateTopPadding() - 24.dp)
                .coerceAtLeast(156.dp)
        else -> (screenHeight * 0.45f).coerceAtLeast(180.dp)
    }

    val alignment = when (step) {
        ReaderTutorialStep.BOTTOM_CONTROLS,
        ReaderTutorialStep.CONTEXTUAL_TRANSLATION -> Alignment.BottomCenter
        ReaderTutorialStep.TOP_CONTROLS,
        ReaderTutorialStep.READING_SETTINGS,
        ReaderTutorialStep.TRANSLATION_SETTINGS -> Alignment.TopCenter
    }

    val topPadding = when (step) {
        ReaderTutorialStep.TOP_CONTROLS -> topBarHeight + 8.dp
        ReaderTutorialStep.READING_SETTINGS,
        ReaderTutorialStep.TRANSLATION_SETTINGS -> safePadding.calculateTopPadding() + 12.dp
        ReaderTutorialStep.BOTTOM_CONTROLS,
        ReaderTutorialStep.CONTEXTUAL_TRANSLATION -> safePadding.calculateTopPadding() + 12.dp
    }

    val bottomPadding = when (step) {
        ReaderTutorialStep.BOTTOM_CONTROLS -> bottomBarHeight + 8.dp
        ReaderTutorialStep.CONTEXTUAL_TRANSLATION -> safePadding.calculateBottomPadding() + 12.dp
        ReaderTutorialStep.TOP_CONTROLS,
        ReaderTutorialStep.READING_SETTINGS,
        ReaderTutorialStep.TRANSLATION_SETTINGS -> safePadding.calculateBottomPadding() + 12.dp
    }

    val titleRes = when (step) {
        ReaderTutorialStep.BOTTOM_CONTROLS -> R.string.reader_tutorial_step1_title
        ReaderTutorialStep.TOP_CONTROLS -> R.string.reader_tutorial_step2_title
        ReaderTutorialStep.READING_SETTINGS -> R.string.reader_tutorial_step3_title
        ReaderTutorialStep.CONTEXTUAL_TRANSLATION -> R.string.reader_tutorial_step4_title
        ReaderTutorialStep.TRANSLATION_SETTINGS -> R.string.reader_tutorial_step5_title
    }
    val bodyRes = when (step) {
        ReaderTutorialStep.BOTTOM_CONTROLS -> R.string.reader_tutorial_step1_body
        ReaderTutorialStep.TOP_CONTROLS -> R.string.reader_tutorial_step2_body
        ReaderTutorialStep.READING_SETTINGS -> R.string.reader_tutorial_step3_body
        ReaderTutorialStep.CONTEXTUAL_TRANSLATION -> R.string.reader_tutorial_step4_body
        ReaderTutorialStep.TRANSLATION_SETTINGS -> R.string.reader_tutorial_step5_body
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding,
            ),
    ) {
        Surface(
            color = colors.chrome,
            contentColor = colors.onChrome,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 8.dp,
            border = BorderStroke(1.5.dp, colors.accent),
            modifier = Modifier
                .align(alignment)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = maxCardHeight),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = colors.accent.copy(alpha = 0.14f),
                        contentColor = colors.accent,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.reader_tutorial_step_counter,
                                step.stepNumber,
                                step.totalSteps,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onChrome,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onChrome,
                )

                Spacer(Modifier.height(12.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (step == ReaderTutorialStep.CONTEXTUAL_TRANSLATION) {
                        OutlinedButton(
                            onClick = onShowExample,
                            border = BorderStroke(1.dp, colors.accent),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.accent,
                            ),
                        ) {
                            Text(stringResource(R.string.reader_tutorial_show_example))
                        }
                    }

                    if (!step.isFinal) {
                        TextButton(
                            onClick = onSkip,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = colors.secondaryText,
                            ),
                        ) {
                            Text(stringResource(R.string.reader_tutorial_skip))
                        }
                        Button(
                            onClick = onNext,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                            ),
                        ) {
                            Text(stringResource(R.string.reader_tutorial_next))
                        }
                    } else {
                        Button(
                            onClick = onDone,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                            ),
                        ) {
                            Text(stringResource(R.string.reader_tutorial_done))
                        }
                    }
                }
            }
        }
    }
}
