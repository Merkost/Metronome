package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RotateCcw
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppDialog
import com.merkost.metronome.components.SessionProgressTrack
import com.merkost.metronome.components.sessionProgressLabel
import com.merkost.metronome.components.stepTargetLabel
import com.merkost.metronome.model.asString
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.practiceSets.ResolvedPracticeStep
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun PracticeSessionSheet(
    session: ActivePracticeSession,
    isRecovered: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
    autoAdvance: Boolean = false,
    onAutoAdvance: (Boolean) -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    var confirmFinish by remember { mutableStateOf(false) }
    AppBottomSheet(
        title = session.setName,
        onDismiss = onDismiss,
        onBack = onBack,
    ) {
        PracticeSessionContent(
            session, isRecovered, onPrevious, onTogglePlayback, onNext, onRestart,
            onRequestFinish = { confirmFinish = true },
            autoAdvance = autoAdvance,
            onAutoAdvance = onAutoAdvance,
        )
    }
    if (confirmFinish) {
        FinishSessionDialog(
            session = session,
            onFinish = {
                confirmFinish = false
                onFinish()
                onDismiss()
            },
            onDismiss = { confirmFinish = false },
        )
    }
}

@Composable
internal fun FinishSessionDialog(session: ActivePracticeSession, onFinish: () -> Unit, onDismiss: () -> Unit) {
    val stillPracticing = session.currentStep.target != PracticeStepTarget.None && !session.targetReached
    AppDialog(
        title = stringResource(if (session.gig) Res.string.gig_finish_title else Res.string.practice_session_finish_title),
        text = stringResource(if (stillPracticing && !session.gig) Res.string.practice_finish_early else Res.string.practice_session_finish_body),
        confirmLabel = stringResource(finishLabel(session)),
        dismissLabel = stringResource(Res.string.cancel),
        onConfirm = onFinish,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun PracticeSessionContent(
    session: ActivePracticeSession,
    isRecovered: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit,
    onRequestFinish: () -> Unit,
    autoAdvance: Boolean = false,
    onAutoAdvance: (Boolean) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        AnimatedVisibility(
            visible = isRecovered,
            enter = AppAnimations.expandEnter,
            exit = AppAnimations.shrinkExit,
        ) {
            Text(
                stringResource(Res.string.practice_session_recovered),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Surface(
            shape = RoundedCornerShape(cornerRadiusLarge),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(spacingMedium),
                verticalArrangement = Arrangement.spacedBy(spacingSmall),
            ) {
                AnimatedContent(
                    targetState = session.currentStepIndex,
                    transitionSpec = {
                        AppAnimations.slideStepTransform(towardsNext = targetState >= initialState)
                    },
                    label = "practiceSessionStep",
                ) { stepIndex ->
                    val step = session.steps.getOrNull(stepIndex) ?: session.currentStep
                    Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                        Text(
                            stringResource(
                                Res.string.practice_session_step,
                                stepIndex + 1,
                                session.steps.size,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            step.preset.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        val summary = step.preset.rhythmSummary.asString()
                        if (summary != step.preset.name) {
                            Text(
                                summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                SessionProgressTrack(session)
                Text(
                    when {
                        session.pendingStepIndex != null -> stringResource(Res.string.practice_session_pending)
                        session.cuedStepIndex != null -> listOf(
                            stringResource(Res.string.gig_cued),
                            session.steps[session.targetStepIndex].preset.name,
                        ).joinToString(" · ")
                        else -> sessionProgressLabel(session)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                AnimatedVisibility(
                    visible = session.currentStepEdited,
                    enter = AppAnimations.expandEnter,
                    exit = AppAnimations.shrinkExit,
                ) {
                    OutlinedButton(
                        onClick = onRestart,
                        enabled = session.pendingStepIndex == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
                    ) {
                        Icon(Lucide.RotateCcw, contentDescription = null)
                        Spacer(Modifier.width(spacingSmall))
                        Text(stringResource(Res.string.practice_session_restart))
                    }
                }
            }
        }
        if (session.steps.any { it.target != PracticeStepTarget.None }) {
            SettingsSwitch(
                title = stringResource(Res.string.practice_auto_advance),
                checked = autoAdvance,
                onCheckedChange = onAutoAdvance,
                subtitle = stringResource(Res.string.practice_auto_hint),
            )
        }
        Button(
            onClick = onTogglePlayback,
            modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
        ) {
            Icon(
                if (session.playbackIntent == PracticePlaybackIntent.Running) Lucide.Pause else Lucide.Play,
                contentDescription = null,
            )
            Spacer(Modifier.width(spacingSmall))
            Text(stringResource(if (session.playbackIntent == PracticePlaybackIntent.Running) Res.string.pause else Res.string.resume))
        }
        val navigationButtons: @Composable (Modifier) -> Unit = { buttonModifier ->
            TextButton(
                onClick = onPrevious,
                enabled = session.targetStepIndex > 0 && session.pendingStepIndex == null,
                modifier = buttonModifier.heightIn(min = sheetButtonHeight),
            ) {
                Icon(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ArrowRight else Lucide.ArrowLeft, contentDescription = null)
                Spacer(Modifier.width(spacingSmall))
                Text(stringResource(Res.string.practice_session_previous))
            }
            TextButton(
                onClick = if (session.isLastStep) onRequestFinish else onNext,
                enabled = session.isLastStep || session.pendingStepIndex == null,
                modifier = buttonModifier.heightIn(min = sheetButtonHeight),
            ) {
                Text(stringResource(if (session.isLastStep) finishLabel(session) else Res.string.practice_session_next))
                if (!session.isLastStep) {
                    Spacer(Modifier.width(spacingSmall))
                    Icon(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ArrowLeft else Lucide.ArrowRight, contentDescription = null)
                }
            }
        }
        if (LocalDensity.current.fontScale >= 1.3f) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                navigationButtons(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
                navigationButtons(Modifier.weight(1f))
            }
        }
        if (!session.isLastStep) {
            HorizontalDivider()
            Text(
                stringResource(Res.string.practice_session_up_next),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            session.steps.drop(session.currentStepIndex + 1).forEachIndexed { offset, step ->
                UpcomingStep(index = session.currentStepIndex + offset + 2, step = step)
            }
            HorizontalDivider()
            TextButton(onClick = onRequestFinish, modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight)) {
                Text(stringResource(finishLabel(session)))
            }
        }
    }
}

private fun finishLabel(session: ActivePracticeSession) =
    if (session.gig) Res.string.gig_finish_confirm else Res.string.practice_session_finish

@Composable
private fun UpcomingStep(index: Int, step: ResolvedPracticeStep) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.practice_step_number, index),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(step.preset.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val summary = step.preset.rhythmSummary.asString()
        if (summary != step.preset.name) {
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            stepTargetLabel(step.target),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun PracticeSessionSheetPreview() {
    MaterialTheme {
        PracticeSessionSheet(
            session = ActivePracticeSession(
                id = "session",
                sourceSetId = "set",
                setName = "Daily foundations",
                steps = listOf(
                    ResolvedPracticeStep("step", previewSessionPreset(), PracticeStepTarget.Bars(8)),
                ),
                currentStepIndex = 0,
                pendingStepIndex = null,
                elapsedMillis = 0L,
                completedBars = 4,
                playbackIntent = PracticePlaybackIntent.Paused,
                targetReached = false,
                currentStepEdited = true,
                startedAtEpochMillis = 0L,
                lastCheckpointAtEpochMillis = 0L,
            ),
            isRecovered = true,
            onPrevious = {},
            onTogglePlayback = {},
            onNext = {},
            onRestart = {},
            onFinish = {},
            onDismiss = {},
        )
    }
}

private fun previewSessionPreset() = PracticePreset(
    id = "preset",
    name = "Slow accents",
    createdAtEpochMillis = 0L,
    lastUsedAtEpochMillis = null,
    isFavourite = false,
    sortPosition = 0,
    bpm = 72,
    timeSignature = com.merkost.metronome.model.TimeSignature.FOUR_FOUR,
    subdivision = com.merkost.metronome.model.Subdivision.QUARTER,
    beats = com.merkost.metronome.model.TimeSignature.FOUR_FOUR.defaultBeats,
    countInEnabled = false,
)
