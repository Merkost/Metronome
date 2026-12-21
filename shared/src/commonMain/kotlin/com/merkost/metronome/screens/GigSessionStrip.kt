package com.merkost.metronome.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MicVocal
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.SessionProgressTrack
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_back_to_stage
import metronome.shared.generated.resources.gig_cancel_cue
import metronome.shared.generated.resources.gig_cued
import metronome.shared.generated.resources.gig_go_now
import metronome.shared.generated.resources.gig_finish_confirm
import metronome.shared.generated.resources.gig_next_song
import metronome.shared.generated.resources.gig_previous_song
import metronome.shared.generated.resources.gig_song_of
import metronome.shared.generated.resources.gig_switching
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GigSessionStrip(
    session: ActivePracticeSession,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    onGoNow: () -> Unit,
    onCancelCue: () -> Unit,
    onReturn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ready = session.pendingStepIndex == null
    val cued = session.cuedStepIndex != null
    val shown = session.steps.getOrNull(session.pendingStepIndex ?: session.targetStepIndex) ?: session.currentStep
    val ends = session.isLastStep && !cued
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = if (cued) colors.secondaryContainer else colors.surfaceContainerLow,
    ) {
        Column(
            Modifier.padding(spacingSmall),
            verticalArrangement = Arrangement.spacedBy(spacingSmall / 2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(
                    onClick = onPrevious,
                    enabled = ready && session.targetStepIndex > 0,
                    modifier = Modifier.size(minimumTouchTargetSize),
                ) {
                    Icon(if (rtl) Lucide.ArrowRight else Lucide.ArrowLeft, stringResource(Res.string.gig_previous_song))
                }
                Column(
                    Modifier.weight(1f).focusRing()
                        .clickable(onClickLabel = stringResource(Res.string.gig_back_to_stage), role = Role.Button, onClick = onReturn)
                        .heightIn(min = minimumTouchTargetSize),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        when {
                            !ready -> stringResource(Res.string.gig_switching)
                            cued -> stringResource(Res.string.gig_cued)
                            else -> stringResource(Res.string.gig_song_of, session.currentStepIndex + 1, session.steps.size)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        shown.preset.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppIconButton(
                    onClick = if (ends) onFinish else onNext,
                    enabled = ends || (ready && session.targetStepIndex < session.steps.lastIndex),
                    modifier = Modifier.size(minimumTouchTargetSize),
                ) {
                    Icon(
                        if (ends) Lucide.Flag else if (rtl) Lucide.ArrowLeft else Lucide.ArrowRight,
                        stringResource(if (ends) Res.string.gig_finish_confirm else Res.string.gig_next_song),
                    )
                }
            }
            if (session.currentStep.target != PracticeStepTarget.None) {
                SessionProgressTrack(session, Modifier.padding(horizontal = spacingSmall))
            }
            if (cued) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
                    TextButton(onClick = onCancelCue, modifier = Modifier.weight(1f).heightIn(min = minimumTouchTargetSize)) {
                        Text(stringResource(Res.string.gig_cancel_cue), textAlign = TextAlign.Center)
                    }
                    Button(onClick = onGoNow, modifier = Modifier.weight(1f).heightIn(min = minimumTouchTargetSize)) {
                        Text(stringResource(Res.string.gig_go_now), textAlign = TextAlign.Center)
                    }
                }
            }
            TextButton(
                onClick = onReturn,
                modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
            ) {
                Icon(Lucide.MicVocal, null, Modifier.padding(end = spacingSmall).size(18.dp))
                Text(stringResource(Res.string.gig_back_to_stage), textAlign = TextAlign.Center)
            }
        }
    }
}
