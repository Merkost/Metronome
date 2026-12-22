package com.merkost.metronome.screens

import metronome.shared.generated.resources.gig_options_open
import metronome.shared.generated.resources.gig_edit_setlist
import com.merkost.metronome.components.AppIconButton
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.Pencil
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MicVocal
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.MySecondaryButton
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.asString
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_mode
import metronome.shared.generated.resources.gig_picker_body
import metronome.shared.generated.resources.gig_picker_create
import metronome.shared.generated.resources.gig_picker_empty_body
import metronome.shared.generated.resources.gig_picker_empty_title
import metronome.shared.generated.resources.gig_picker_start
import metronome.shared.generated.resources.gig_song_count
import metronome.shared.generated.resources.gig_song_missing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal sealed interface GigPickerAction {
    data class Start(val set: PracticeSet) : GigPickerAction
    data class Edit(val set: PracticeSet) : GigPickerAction
    data object Create : GigPickerAction
    data object Customize : GigPickerAction
}

@Composable
internal fun GigSetlistSheet(
    sets: List<PracticeSet>,
    presets: List<PracticePreset>,
    confirmation: UiText?,
    onDismiss: (GigPickerAction?) -> Unit,
) {
    var destination by remember { mutableStateOf<GigPickerAction?>(null) }
    AppBottomSheet(title = stringResource(Res.string.gig_mode), onDismiss = { onDismiss(destination) }) { dismiss ->
        val choose: (GigPickerAction) -> Unit = { action ->
            if (destination == null) {
                destination = action
                dismiss()
            }
        }
        GigSetlistContent(sets, presets, choose, confirmation)
    }
}

@Composable
internal fun GigSetlistContent(
    sets: List<PracticeSet>,
    presets: List<PracticePreset>,
    onChoose: (GigPickerAction) -> Unit,
    confirmation: UiText? = null,
) {
    val known = presets.mapTo(mutableSetOf()) { it.id }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        if (confirmation != null || sets.isNotEmpty()) {
            Text(
                confirmation?.asString() ?: stringResource(Res.string.gig_picker_body),
                modifier = if (confirmation != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                style = MaterialTheme.typography.bodyMedium.alignContentToStart(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (sets.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = spacingMedium),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacingSmall),
            ) {
                GigBadge()
                Text(
                    stringResource(Res.string.gig_picker_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(Res.string.gig_picker_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                sets.forEach { set ->
                    val missing = set.steps.indexOfFirst { it.presetId !in known }
                    val titles = set.steps.mapNotNull { step -> presets.firstOrNull { it.id == step.presetId }?.name }
                    GigSetlistRow(set, titles, missing, { onChoose(GigPickerAction.Edit(set)) }) { onChoose(GigPickerAction.Start(set)) }
                }
            }
        }
        MySecondaryButton(
            modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
            onClick = { onChoose(GigPickerAction.Create) },
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight).padding(horizontal = spacingMedium, vertical = spacingSmall),
                horizontalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Lucide.Plus, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(Res.string.gig_picker_create),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        TextButton(
            onClick = { onChoose(GigPickerAction.Customize) },
            modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
        ) {
            Icon(Lucide.SlidersHorizontal, null, Modifier.padding(end = spacingSmall).size(18.dp))
            Text(stringResource(Res.string.gig_options_open), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun GigSetlistRow(set: PracticeSet, titles: List<String>, missing: Int, onEdit: () -> Unit, onClick: () -> Unit) {
    val enabled = missing < 0
    val colors = MaterialTheme.colorScheme
    val songs = pluralStringResource(Res.plurals.gig_song_count, set.steps.size, set.steps.size)
    val preview = titles.take(3).joinToString(", ") + if (titles.size > 3) "…" else ""
    val label = stringResource(Res.string.gig_picker_start, set.name)
    Row(
        Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize + spacingMedium)
            .clip(RoundedCornerShape(cornerRadiusLarge))
            .background(colors.surfaceContainerLow)
            .then(if (enabled) Modifier.pressableSurface(onClick) else Modifier)
            .semantics { contentDescription = label }
            .padding(horizontal = spacingMedium - spacingSmall / 2, vertical = spacingSmall + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingMedium - spacingSmall / 2),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                set.name,
                style = MaterialTheme.typography.titleMedium.alignContentToStart(),
                fontWeight = FontWeight.Bold,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (enabled) listOf(songs, preview).filter { it.isNotBlank() }.joinToString(" · ") else stringResource(Res.string.gig_song_missing, missing + 1),
                style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                color = if (enabled) colors.onSurfaceVariant else colors.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppIconButton(onClick = onEdit, modifier = Modifier.size(minimumTouchTargetSize)) {
            Icon(Lucide.Pencil, stringResource(Res.string.gig_edit_setlist, set.name), Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (enabled) colors.primary else colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Lucide.Play, null, Modifier.size(18.dp), tint = if (enabled) colors.onPrimary else colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun GigBadge(modifier: Modifier = Modifier, small: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val box = if (small) 40.dp else 64.dp
    Row(
        modifier.size(box).clip(CircleShape).background(colors.primaryContainer),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lucide.MicVocal, null, Modifier.size(if (small) 20.dp else 30.dp), tint = colors.onPrimaryContainer)
    }
}
