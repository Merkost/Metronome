package com.merkost.metronome.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minimize
import com.composables.icons.lucide.Timer
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.MyIconButton
import com.merkost.metronome.components.PlayButton
import com.merkost.metronome.components.TimestampMillisecondsFormatter
import com.merkost.metronome.components.beatLabel
import com.merkost.metronome.components.sessionCaption
import com.merkost.metronome.components.sessionProgressLabel
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.countInWord
import com.merkost.metronome.model.trainerRuleCaption
import com.merkost.metronome.practiceSets.PracticeSessionState
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.tempoDisplaySize
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gap_count_in
import metronome.shared.generated.resources.main_beat_number
import metronome.shared.generated.resources.main_click_resting
import metronome.shared.generated.resources.main_listen
import metronome.shared.generated.resources.main_tempo_label
import metronome.shared.generated.resources.main_timer_done
import metronome.shared.generated.resources.music_stand
import metronome.shared.generated.resources.music_stand_elapsed
import metronome.shared.generated.resources.music_stand_exit
import metronome.shared.generated.resources.music_stand_time_left
import metronome.shared.generated.resources.practice_session_next
import metronome.shared.generated.resources.practice_session_previous
import metronome.shared.generated.resources.practice_session_step
import metronome.shared.generated.resources.tempo_with_caption
import metronome.shared.generated.resources.trainer_bpm
import metronome.shared.generated.resources.trainer_step_back
import metronome.shared.generated.resources.trainer_step_next
import metronome.shared.generated.resources.trainer_target_reached
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

internal data class MusicStandState(
    val metronome: MetronomeState,
    val beatIndex: Int = -1,
    val countIn: Int = 0,
    val gap: UiText? = null,
    val resting: Boolean = false,
    val timerMillis: Long? = null,
    val practice: PracticeSessionState = PracticeSessionState(),
    val trainer: GradualTempoConfig? = null,
) {
    val counting get() = metronome.playing && countIn > 0
    val listening get() = metronome.playing && !counting && resting
    val currentBeat get() = beatIndex.takeIf { metronome.playing && !counting && !listening && it in metronome.beats.indices }
    val manualTrainer get() = trainer?.takeIf { it.stepMode == TempoStepMode.MANUAL }
}

@Composable
internal fun MusicStand(
    state: MusicStandState,
    onExit: () -> Unit,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val wide = maxWidth >= 550.dp && maxWidth > maxHeight
        Column(
            Modifier.widthIn(max = if (wide) maxContentWidth * 2 else maxContentWidth)
                .fillMaxSize().padding(horizontal = horizontalPadding, vertical = spacingSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacingSmall),
        ) {
            val remaining = state.timerMillis
            val elapsed = state.metronome.stopWatchState.elapsedTime
            val clock = when {
                remaining == null -> TimestampMillisecondsFormatter.format(elapsed)
                remaining <= 0 -> stringResource(Res.string.main_timer_done)
                else -> TimestampMillisecondsFormatter.countdown(remaining)
            }
            val clockLabel = stringResource(
                if (remaining == null) Res.string.music_stand_elapsed else Res.string.music_stand_time_left,
                clock,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize, max = minimumTouchTargetSize + spacingSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacingSmall),
            ) {
                AppIconButton(onClick = onExit, modifier = Modifier.size(minimumTouchTargetSize)) {
                    Icon(Lucide.Minimize, stringResource(Res.string.music_stand_exit), tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    stringResource(Res.string.music_stand),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.1.em),
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold,
                    autoSize = TextAutoSize.StepBased(10.sp, 22.sp),
                    maxLines = 2,
                )
                Row(
                    Modifier.weight(0.7f).clearAndSetSemantics { contentDescription = clockLabel },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2, Alignment.End),
                ) {
                    if (remaining != null) Icon(Lucide.Timer, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                    Text(
                        clock,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false).heightIn(max = spacingLarge),
                        style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.1.em, fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.End,
                        autoSize = TextAutoSize.StepBased(10.sp, 24.sp),
                        maxLines = 1,
                    )
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(spacingLarge), verticalAlignment = Alignment.CenterVertically) {
                    StandPulse(state, Modifier.weight(1f).fillMaxHeight())
                    StandControls(state, onTogglePlayback, onPrevious, onNext, Modifier.weight(1f))
                }
            } else {
                StandPulse(state, Modifier.weight(1f).fillMaxWidth())
                StandControls(state, onTogglePlayback, onPrevious, onNext, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StandPulse(state: MusicStandState, modifier: Modifier = Modifier) {
    val model = state.metronome
    val index = state.currentBeat
    val value = when {
        state.counting -> countInWord(state.countIn).asString()
        state.listening -> stringResource(Res.string.main_listen)
        index != null -> (index + 1).toString()
        else -> model.rhythm.toString()
    }
    val description = when {
        state.counting -> stringResource(Res.string.gap_count_in, state.countIn)
        state.listening -> stringResource(Res.string.main_click_resting)
        index != null -> listOf(stringResource(Res.string.main_beat_number, index + 1), beatLabel(model.beats[index])).joinToString(", ")
        else -> value
    }
    val meter = if (state.counting || state.listening || index != null) {
        stringResource(Res.string.tempo_with_caption, model.rhythm, model.timeSignature.label)
    } else {
        stringResource(Res.string.main_tempo_label, stringResource(Res.string.trainer_bpm), model.timeSignature.label)
    }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.padding(vertical = spacingSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        StageBeatBars(model.beats, index)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(
                value,
                modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.ExtraBold, lineHeight = 1.em, fontFeatureSettings = "tnum",
                ),
                color = if (state.counting || index?.let { model.beats[it] } == Beat.HIGH) colors.primary else colors.onSurface,
                autoSize = TextAutoSize.StepBased(16.sp, tempoDisplaySize * 7, stepSize = 2.sp),
                maxLines = 1,
            )
        }
        Text(
            meter,
            color = colors.onSurface,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                lineHeight = 1.12.em,
                textDirection = TextDirection.ContentOrLtr,
            ),
            autoSize = TextAutoSize.StepBased(12.sp, 36.sp),
            maxLines = 1,
            modifier = Modifier.heightIn(max = minimumTouchTargetSize),
        )
    }
}

@Composable
internal fun StageBeatBars(beats: List<Beat>, currentIndex: Int?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(spacingLarge),
        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        beats.forEachIndexed { position, beat ->
            val current = position == currentIndex
            val height = when {
                current -> spacingLarge
                beat == Beat.HIGH -> spacingMedium
                else -> spacingSmall
            }
            val color = if (current) colors.primary else colors.onSurface.copy(alpha = if (beat == Beat.HIGH) 0.42f else 0.22f)
            Spacer(Modifier.weight(1f).height(height).then(
                if (beat == Beat.MUTE) Modifier.border(2.dp, color, CircleShape)
                else Modifier.background(color, CircleShape)
            ))
        }
    }
}

@Composable
private fun StandControls(
    state: MusicStandState,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = state.practice.session
    val trainer = state.manualTrainer
    val hasSteps = session != null || trainer != null
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bpm = state.metronome.rhythm
    val details = if (session != null) {
        val step = stringResource(Res.string.practice_session_step, session.currentStepIndex + 1, session.steps.size)
        listOf(
            listOf(step, sessionProgressLabel(session)).joinToString(" · "),
            sessionCaption(session, state.practice.isRecovered, state.practice.autoAdvance, finalLabel = session.setName),
        )
    } else {
        listOfNotNull(
            state.trainer?.let {
                if (it.isComplete(bpm)) stringResource(Res.string.trainer_target_reached) else trainerRuleCaption(it).asString()
            },
            state.gap?.asString(),
        )
    }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        if (details.isNotEmpty()) {
            Text(
                details.joinToString("\n"),
                modifier = Modifier.heightIn(max = 80.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 1.2.em),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                autoSize = TextAutoSize.StepBased(10.sp, 20.sp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = spacingSmall),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val stepReady = session?.pendingStepIndex == null && !state.practice.finishing
            if (hasSteps) {
                MyIconButton(
                    if (rtl) Lucide.ArrowRight else Lucide.ArrowLeft,
                    stringResource(if (session != null) Res.string.practice_session_previous else Res.string.trainer_step_back),
                    size = minimumTouchTargetSize + spacingSmall,
                    enabled = stepReady && (if (session != null) session.targetStepIndex > 0 else (trainer?.stepsTaken(bpm) ?: 0) > 0),
                    onClick = onPrevious,
                )
            }
            PlayButton(isPlaying = state.metronome.playing, onClick = onTogglePlayback)
            if (hasSteps) {
                MyIconButton(
                    if (rtl) Lucide.ArrowLeft else Lucide.ArrowRight,
                    stringResource(if (session != null) Res.string.practice_session_next else Res.string.trainer_step_next),
                    size = minimumTouchTargetSize + spacingSmall,
                    enabled = stepReady && (if (session != null) !session.isLastStep else trainer?.isComplete(bpm) == false),
                    onClick = onNext,
                )
            }
        }
    }
}

@Preview
@Composable
private fun MusicStandPreview() {
    MaterialTheme { MusicStand(MusicStandState(MetronomeState(playing = true), beatIndex = 0), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun StandPulsePreview() {
    MaterialTheme { StandPulse(MusicStandState(MetronomeState(playing = true), beatIndex = 2), Modifier.size(320.dp)) }
}

@Preview
@Composable
private fun StandControlsPreview() {
    MaterialTheme { StandControls(MusicStandState(MetronomeState()), {}, {}, {}) }
}
