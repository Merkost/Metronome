package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppChip
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.presets.ActivePresetState
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.ui.FilledStar
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.applies_next_bar
import metronome.shared.generated.resources.favourites
import metronome.shared.generated.resources.main_tempo_label
import metronome.shared.generated.resources.manage_presets
import metronome.shared.generated.resources.practice_tempo_sequence
import metronome.shared.generated.resources.recent
import metronome.shared.generated.resources.save_current_setup
import metronome.shared.generated.resources.trainer_sheet_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val quickTempos = listOf(50, 70, 80, 110, 140, 180)
private val quickTempoNames = quickTempos.map { MetronomeState(rhythm = it).tempoName }

internal data class TempoChoices(
    val bpm: Int,
    val favourites: List<PracticePreset> = emptyList(),
    val recents: List<PracticePreset> = emptyList(),
    val active: ActivePresetState = ActivePresetState(),
)

@Composable
internal fun TempoSheet(
    choices: TempoChoices,
    onTempo: (Int) -> Unit,
    onApply: (PracticePreset) -> Unit,
    onSave: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    var afterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    AppBottomSheet(
        title = stringResource(
            Res.string.main_tempo_label,
            stringResource(Res.string.trainer_sheet_title),
            stringResource(Res.string.practice_tempo_sequence, choices.bpm.toString()),
        ),
        onDismiss = {
            onDismiss()
            afterClose?.invoke()
        },
    ) { dismiss ->
        TempoChoicesContent(
            choices,
            onTempo = {
                onTempo(it)
                dismiss()
            },
            onApply = {
                onApply(it)
                dismiss()
            },
            onSave = {
                afterClose = onSave
                dismiss()
            },
            onManage = {
                afterClose = onManage
                dismiss()
            },
        )
    }
}

@Composable
internal fun TempoChoicesContent(
    choices: TempoChoices,
    onTempo: (Int) -> Unit,
    onApply: (PracticePreset) -> Unit,
    onSave: () -> Unit,
    onManage: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        ChoiceGrid(
            labels = quickTempoNames,
            selectedIndex = quickTempos.indexOf(choices.bpm),
            maxColumns = 3,
            description = {
                stringResource(
                    Res.string.main_tempo_label, quickTempoNames[it],
                    stringResource(Res.string.practice_tempo_sequence, quickTempos[it].toString()),
                )
            },
            onSelect = { onTempo(quickTempos[it]) },
        ) { index, foreground ->
            Text(
                quickTempos[index].toString(),
                color = foreground,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        choices.active.pending?.let { pending ->
            Text(
                "${pending.name} · ${stringResource(Res.string.applies_next_bar)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val onlyRecent = choices.recents.filterNot { recent -> choices.favourites.any { it.id == recent.id } }
        if (choices.favourites.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                PracticeHeading(stringResource(Res.string.favourites))
                PresetChipRow(choices.favourites, choices.active.active?.id, onApply)
            }
        }
        if (onlyRecent.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                PracticeHeading(stringResource(Res.string.recent))
                PresetChipRow(onlyRecent, choices.active.active?.id, onApply)
            }
        }
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PracticeHubRow(Lucide.Plus, stringResource(Res.string.save_current_setup), onClick = onSave)
            PracticeHubRow(Lucide.Bookmark, stringResource(Res.string.manage_presets), onClick = onManage)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetChipRow(
    presets: List<PracticePreset>,
    activeId: String?,
    onApply: (PracticePreset) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
        verticalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        presets.forEach { preset ->
            AppChip(
                selected = preset.id == activeId,
                onClick = { onApply(preset) },
                label = preset.name,
                leadingIcon = if (preset.isFavourite) FilledStar else null,
            )
        }
    }
}

@Preview
@Composable
private fun TempoChoicesContentPreview() {
    MaterialTheme { TempoChoicesContent(TempoChoices(110), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun TempoSheetPreview() {
    MaterialTheme { TempoSheet(TempoChoices(80), {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun PresetChipRowPreview() {
    MaterialTheme { PresetChipRow(emptyList(), null, {}) }
}
