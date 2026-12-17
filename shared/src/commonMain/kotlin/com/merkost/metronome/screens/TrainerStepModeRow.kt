package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.components.MySecondaryButton
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.trainer_gap_off_fallback
import metronome.shared.generated.resources.trainer_mode_bars
import metronome.shared.generated.resources.trainer_mode_gap_cycle
import metronome.shared.generated.resources.trainer_mode_manual
import metronome.shared.generated.resources.trainer_step_back
import metronome.shared.generated.resources.trainer_step_next
import metronome.shared.generated.resources.trainer_steps_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun TrainerStepModeRow(
    selected: TempoStepMode,
    gapRunning: Boolean,
    barsPerStep: Int,
    onSelect: (TempoStepMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        Text(
            stringResource(Res.string.trainer_steps_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val modes = TempoStepMode.entries
        ChoiceGrid(
            labels = modes.map { mode ->
                stringResource(when (mode) {
                    TempoStepMode.BARS -> Res.string.trainer_mode_bars
                    TempoStepMode.GAP_CYCLE -> Res.string.trainer_mode_gap_cycle
                    TempoStepMode.MANUAL -> Res.string.trainer_mode_manual
                })
            },
            selectedIndex = modes.indexOf(selected),
            onSelect = { onSelect(modes[it]) },
        )
        if (selected == TempoStepMode.GAP_CYCLE && !gapRunning) {
            Text(
                text = pluralStringResource(Res.plurals.trainer_gap_off_fallback, barsPerStep, barsPerStep),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ManualStepControls(
    config: GradualTempoConfig,
    currentBpm: Int,
    onStepForward: () -> Unit,
    onStepBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val complete = config.isComplete(currentBpm)
    val atStart = config.stepsTaken(currentBpm) == 0
    val labels = listOf(stringResource(Res.string.trainer_step_back), stringResource(Res.string.trainer_step_next))
    TrainerActionGrid(labels, modifier, reverseWhenStacked = true) { index, cell ->
        if (index == 0) {
            MySecondaryButton(onClick = onStepBack, enabled = !atStart, shape = CircleShape, modifier = cell) {
                TrainerButtonLabel(labels[index])
            }
        } else {
            Button(
                onClick = onStepForward,
                enabled = !complete,
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = cell,
            ) {
                TrainerButtonLabel(labels[index])
            }
        }
    }
}
