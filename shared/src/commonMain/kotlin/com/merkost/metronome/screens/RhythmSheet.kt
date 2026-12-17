package com.merkost.metronome.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.beatRestColor
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.components.ExpandableSection
import com.merkost.metronome.components.MetronomeBalls
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.model.groupings
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.BallSize
import com.merkost.metronome.ui.BallSizeCompact
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.count_in_this_step
import metronome.shared.generated.resources.rhythm_beat_pattern
import metronome.shared.generated.resources.rhythm_beat_pattern_hint
import metronome.shared.generated.resources.rhythm_count_in
import metronome.shared.generated.resources.rhythm_count_in_hint
import metronome.shared.generated.resources.rhythm_grouping
import metronome.shared.generated.resources.rhythm_legend_accent
import metronome.shared.generated.resources.rhythm_legend_muted
import metronome.shared.generated.resources.rhythm_legend_normal
import metronome.shared.generated.resources.rhythm_reset
import metronome.shared.generated.resources.rhythm_subdivision
import metronome.shared.generated.resources.rhythm_subdivision_hint
import metronome.shared.generated.resources.rhythm_time_signature
import metronome.shared.generated.resources.rhythm_title
import metronome.shared.generated.resources.trainer_phrase
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun RhythmSheet(
    state: MetronomeState,
    selectedIndex: Int,
    countInEnabled: Boolean,
    onCountInChanged: (Boolean) -> Unit,
    onTimeSignatureChanged: (TimeSignature) -> Unit,
    onSubdivisionChanged: (Subdivision) -> Unit,
    onBeatChanged: (Int, Beat) -> Unit,
    onPatternChanged: (List<Beat>) -> Unit,
    inPracticeSession: Boolean,
    phraseLength: Int,
    onPhraseLengthChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(title = stringResource(Res.string.rhythm_title), onDismiss = onDismiss) {
        RhythmContent(
            state, selectedIndex, countInEnabled, onCountInChanged, onTimeSignatureChanged,
            onSubdivisionChanged, onBeatChanged, onPatternChanged, inPracticeSession, phraseLength, onPhraseLengthChanged,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RhythmContent(
    state: MetronomeState,
    selectedIndex: Int,
    countInEnabled: Boolean,
    onCountInChanged: (Boolean) -> Unit,
    onTimeSignatureChanged: (TimeSignature) -> Unit,
    onSubdivisionChanged: (Subdivision) -> Unit,
    onBeatChanged: (Int, Beat) -> Unit,
    onPatternChanged: (List<Beat>) -> Unit,
    inPracticeSession: Boolean = false,
    phraseLength: Int = 0,
    onPhraseLengthChanged: (Int) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacingMedium + spacingSmall)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            Text(stringResource(Res.string.rhythm_time_signature), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            ChoiceGrid(
                labels = TimeSignature.entries.map { it.label },
                selectedIndex = state.timeSignature.ordinal,
                onSelect = { onTimeSignatureChanged(TimeSignature.entries[it]) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            Column {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.rhythm_beat_pattern),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    TextButton(
                        onClick = { onPatternChanged(state.timeSignature.defaultBeats) },
                        enabled = state.beats != state.timeSignature.defaultBeats,
                        modifier = Modifier.heightIn(min = minimumTouchTargetSize),
                    ) { Text(stringResource(Res.string.rhythm_reset)) }
                }
                Text(stringResource(Res.string.rhythm_beat_pattern_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MetronomeBalls(selectedIndex, state.beats, state.playing, AppAnimations.Emphasized, arrangementSpacing = spacingSmall, ballSize = if (state.beats.size > 5) BallSizeCompact else BallSize, modifier = Modifier.fillMaxWidth().animateContentSize(AppAnimations.emphasized()), onBallClicked = onBeatChanged, numbered = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacingMedium), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                BeatLegend(Beat.HIGH, stringResource(Res.string.rhythm_legend_accent))
                BeatLegend(Beat.LOW, stringResource(Res.string.rhythm_legend_normal))
                BeatLegend(Beat.MUTE, stringResource(Res.string.rhythm_legend_muted))
            }
            val groups = state.timeSignature.groupings
            if (groups.isNotEmpty()) {
                Text(
                    stringResource(Res.string.rhythm_grouping),
                    modifier = Modifier.padding(top = spacingSmall).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChoiceGrid(
                    labels = groups.map { it.label },
                    selectedIndex = groups.indexOfFirst { it.beats == state.beats },
                    onSelect = { onPatternChanged(groups[it].beats) },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            Text(stringResource(Res.string.rhythm_subdivision), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            Text(stringResource(Res.string.rhythm_subdivision_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceGrid(
                labels = Subdivision.entries.map { stringResource(it.labelRes) },
                selectedIndex = state.subdivision.ordinal,
                onSelect = { onSubdivisionChanged(Subdivision.entries[it]) },
            ) { index, color ->
                PulseSymbol(Subdivision.entries[index].clicksPerBeat, color)
            }
        }
        SettingsSwitch(
            stringResource(Res.string.rhythm_count_in),
            countInEnabled,
            onCountInChanged,
            stringResource(if (inPracticeSession) Res.string.count_in_this_step else Res.string.rhythm_count_in_hint),
        )
        var expanded by rememberSaveable { mutableStateOf(false) }
        ExpandableSection(
            icon = { Icon(Lucide.Flag, null, modifier = Modifier.size(20.dp)) },
            title = stringResource(Res.string.trainer_phrase),
            summary = phraseSummary(phraseLength),
            summaryActive = phraseLength != 0,
            expanded = expanded,
            onToggle = { expanded = !expanded },
        ) {
            PhraseSectionContent(phraseLength, onPhraseLengthChanged)
        }
    }
}

@Composable
private fun PulseSymbol(clicksPerBeat: Int, color: Color) {
    Canvas(Modifier.size(width = 44.dp, height = 16.dp)) {
        val count = clicksPerBeat * 2
        repeat(count) { i ->
            val main = i % clicksPerBeat == 0
            val x = size.width * (i + 0.5f) / count
            val half = size.height * if (main) 0.4f else 0.17f
            drawLine(
                color = if (main) color else color.copy(alpha = 0.72f),
                start = Offset(x, center.y - half),
                end = Offset(x, center.y + half),
                strokeWidth = if (main) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun BeatLegend(beat: Beat, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2)) {
        val glyph = Modifier.size(12.dp).clip(CircleShape).clearAndSetSemantics {}
        Box(if (beat == Beat.MUTE) glyph.border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape) else glyph.background(if (beat == Beat.HIGH) MaterialTheme.colorScheme.primary else beatRestColor()), contentAlignment = Alignment.Center) {
            if (beat == Beat.MUTE) Icon(Lucide.X, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(8.dp))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview
@Composable
private fun RhythmSheetPreview() {
    MaterialTheme { RhythmSheet(MetronomeState(), -1, false, {}, {}, {}, { _, _ -> }, {}, inPracticeSession = false, phraseLength = 0, onPhraseLengthChanged = {}, onDismiss = {}) }
}

@Preview
@Composable
private fun RhythmContentPreview() {
    MaterialTheme { RhythmContent(MetronomeState(), -1, false, {}, {}, {}, { _, _ -> }, {}) }
}

@Preview
@Composable
private fun PulseSymbolPreview() {
    MaterialTheme { PulseSymbol(3, MaterialTheme.colorScheme.primary) }
}

@Preview
@Composable
private fun BeatLegendPreview() {
    MaterialTheme { BeatLegend(Beat.HIGH, "Accent") }
}
