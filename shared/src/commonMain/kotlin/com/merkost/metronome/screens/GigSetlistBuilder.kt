package com.merkost.metronome.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.composables.icons.lucide.ArrowDown
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppDialog
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.AppTextField
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.components.MySecondaryButton
import com.merkost.metronome.components.NavigationHeader
import com.merkost.metronome.components.ValueStepper
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.model.bpmFromTapIntervals
import com.merkost.metronome.platform.currentTimeMillis
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import com.merkost.metronome.viewModels.PracticeSetEditorState
import com.merkost.metronome.viewModels.songPresets
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.cancel
import metronome.shared.generated.resources.delete
import metronome.shared.generated.resources.discard
import metronome.shared.generated.resources.gig_builder_add_song
import metronome.shared.generated.resources.gig_builder_count_in
import metronome.shared.generated.resources.gig_builder_delete
import metronome.shared.generated.resources.gig_builder_delete_body
import metronome.shared.generated.resources.gig_builder_delete_title
import metronome.shared.generated.resources.gig_builder_done
import metronome.shared.generated.resources.gig_builder_edit
import metronome.shared.generated.resources.gig_builder_empty
import metronome.shared.generated.resources.gig_builder_meter
import metronome.shared.generated.resources.gig_builder_move_down
import metronome.shared.generated.resources.gig_builder_move_up
import metronome.shared.generated.resources.gig_builder_name
import metronome.shared.generated.resources.gig_builder_new
import metronome.shared.generated.resources.gig_builder_note
import metronome.shared.generated.resources.gig_builder_paste
import metronome.shared.generated.resources.gig_paste_title
import metronome.shared.generated.resources.gig_builder_remove
import metronome.shared.generated.resources.gig_builder_song_edit
import metronome.shared.generated.resources.gig_builder_song_new
import metronome.shared.generated.resources.gig_builder_song_title
import metronome.shared.generated.resources.gig_builder_subdivision
import metronome.shared.generated.resources.gig_builder_tap
import metronome.shared.generated.resources.gig_song_count
import metronome.shared.generated.resources.practice_set_unsaved_body
import metronome.shared.generated.resources.practice_set_unsaved_title
import metronome.shared.generated.resources.practice_step_missing
import metronome.shared.generated.resources.save
import metronome.shared.generated.resources.tempo_with_caption
import metronome.shared.generated.resources.trainer_bpm
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal data class SetlistBuilderActions(
    val onName: (String) -> Unit = {},
    val onSaveSong: (stepId: String?, draft: PracticePresetDraft, note: String) -> Unit = { _, _, _ -> },
    val onAddSongs: (List<PracticePresetDraft>, String?) -> Unit = { _, _ -> },
    val onRemoveSong: (String) -> Unit = {},
    val onMoveSong: (String, Int) -> Unit = { _, _ -> },
    val onSave: () -> Unit = {},
    val onDelete: (String) -> Unit = {},
    val onClose: () -> Unit = {},
)

private const val NewSong = ""

private const val TapResetMillis = 2_000L

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GigSetlistBuilder(
    editor: PracticeSetEditorState,
    presets: List<PracticePreset>,
    actions: SetlistBuilderActions,
    modifier: Modifier = Modifier,
) {
    var songId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    val songs = songPresets(presets, editor).associateBy { it.id }
    val leave = {
        if (editor.hasUnsavedChanges) confirmDiscard = true else actions.onClose()
    }
    BackHandler { if (songId != null) songId = null else leave() }
    Box(modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        val open = songId
        if (open != null) {
            val step = editor.steps.firstOrNull { it.id == open }
            val previous = songs[editor.steps.lastOrNull()?.presetId]
            SongEditor(
                preset = songs[step?.presetId],
                note = step?.note.orEmpty(),
                previous = previous,
                isNew = step == null,
                onBack = { songId = null },
                onDone = { draft, note ->
                    actions.onSaveSong(step?.id, draft, note)
                    songId = null
                },
                onRemove = step?.let { removed ->
                    {
                        actions.onRemoveSong(removed.id)
                        songId = null
                    }
                },
            )
        } else {
            Column(Modifier.widthIn(max = maxContentWidth).fillMaxSize()) {
                NavigationHeader(
                    title = stringResource(if (editor.sourceId == null) Res.string.gig_builder_new else Res.string.gig_builder_edit),
                    onBack = leave,
                    enabled = !editor.isSaving,
                ) {
                    Button(
                        onClick = actions.onSave,
                        enabled = !editor.isSaving,
                        modifier = Modifier.heightIn(min = minimumTouchTargetSize),
                    ) {
                        Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold)
                    }
                }
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = spacingSmall),
                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    AppTextField(
                        value = editor.name,
                        onValueChange = { if (it.length <= PracticeSet.MAX_NAME_LENGTH) actions.onName(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gig_builder_name),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                    if (editor.steps.isEmpty()) {
                        Text(
                            stringResource(Res.string.gig_builder_empty),
                            modifier = Modifier.fillMaxWidth().padding(vertical = spacingLarge),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            pluralStringResource(Res.plurals.gig_song_count, editor.steps.size, editor.steps.size),
                            modifier = Modifier.padding(top = spacingSmall),
                            style = MaterialTheme.typography.titleSmall.alignContentToStart(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    editor.steps.forEachIndexed { index, step ->
                        SongRow(
                            number = index + 1,
                            preset = songs[step.presetId],
                            note = step.note,
                            onOpen = { songId = step.id },
                            onUp = if (index > 0) { { actions.onMoveSong(step.id, index - 1) } } else null,
                            onDown = if (index < editor.steps.lastIndex) { { actions.onMoveSong(step.id, index + 1) } } else null,
                        )
                    }
                    Button(
                        onClick = { songId = NewSong },
                        enabled = editor.steps.size < PracticeSet.MAX_STEPS,
                        modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
                        shape = CircleShape,
                    ) {
                        Icon(Lucide.Plus, null, Modifier.padding(end = spacingSmall).size(20.dp))
                        Text(stringResource(Res.string.gig_builder_add_song), fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = { pasting = true },
                        enabled = editor.steps.size < PracticeSet.MAX_STEPS,
                        modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
                    ) {
                        Icon(Lucide.ClipboardPaste, null, Modifier.padding(end = spacingSmall).size(18.dp))
                        Text(stringResource(Res.string.gig_builder_paste))
                    }
                    if (editor.sourceId != null) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
                        ) {
                            Text(stringResource(Res.string.gig_builder_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    if (pasting) {
        AppBottomSheet(title = stringResource(Res.string.gig_paste_title), onDismiss = { pasting = false }) { dismiss ->
            PasteSongsContent(
                room = PracticeSet.MAX_STEPS - editor.steps.size,
                setlistName = editor.name,
                onAdd = { drafts, name ->
                    actions.onAddSongs(drafts, name)
                    dismiss()
                },
            )
        }
    }
    if (confirmDiscard) {
        AppDialog(
            title = stringResource(Res.string.practice_set_unsaved_title),
            text = stringResource(Res.string.practice_set_unsaved_body),
            confirmLabel = stringResource(Res.string.discard),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                confirmDiscard = false
                actions.onClose()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
    if (confirmDelete) {
        AppDialog(
            title = stringResource(Res.string.gig_builder_delete_title, editor.name),
            text = stringResource(Res.string.gig_builder_delete_body),
            confirmLabel = stringResource(Res.string.delete),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                confirmDelete = false
                editor.sourceId?.let(actions.onDelete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun SongRow(
    number: Int,
    preset: PracticePreset?,
    note: String,
    onOpen: () -> Unit,
    onUp: (() -> Unit)?,
    onDown: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerRadiusLarge)
    val name = preset?.name ?: stringResource(Res.string.practice_step_missing)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainerLow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = minimumTouchTargetSize + spacingMedium)
                .focusRing(shape)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(start = spacingMedium, top = spacingSmall, bottom = spacingSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingMedium - spacingSmall / 2),
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium.alignContentToStart(),
                    fontWeight = FontWeight.Bold,
                    color = if (preset == null) colors.error else colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = listOf(
                    preset?.let { stringResource(Res.string.tempo_with_caption, it.bpm, it.timeSignature.label) }.orEmpty(),
                    note,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        AppIconButton(onClick = { onUp?.invoke() }, enabled = onUp != null, modifier = Modifier.size(minimumTouchTargetSize)) {
            Icon(Lucide.ArrowUp, stringResource(Res.string.gig_builder_move_up, name), Modifier.size(18.dp))
        }
        AppIconButton(onClick = { onDown?.invoke() }, enabled = onDown != null, modifier = Modifier.size(minimumTouchTargetSize)) {
            Icon(Lucide.ArrowDown, stringResource(Res.string.gig_builder_move_down, name), Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SongEditor(
    preset: PracticePreset?,
    note: String,
    previous: PracticePreset?,
    isNew: Boolean,
    onBack: () -> Unit,
    onDone: (PracticePresetDraft, String) -> Unit,
    onRemove: (() -> Unit)?,
) {
    val template = preset ?: previous
    var title by rememberSaveable { mutableStateOf(preset?.name.orEmpty()) }
    var bpm by rememberSaveable { mutableStateOf(template?.bpm ?: 100) }
    var meter by rememberSaveable { mutableStateOf(template?.timeSignature ?: TimeSignature.FOUR_FOUR) }
    var subdivision by rememberSaveable { mutableStateOf(template?.subdivision ?: Subdivision.QUARTER) }
    var countIn by rememberSaveable { mutableStateOf(template?.countInEnabled ?: true) }
    var cue by rememberSaveable { mutableStateOf(note) }
    var enterTempo by remember { mutableStateOf(false) }
    val taps = remember { mutableStateListOf<Long>() }
    val ready = title.isNotBlank()
    val done = {
        val beats = preset?.beats?.takeIf { preset.timeSignature == meter } ?: meter.defaultBeats
        onDone(PracticePresetDraft(title.trim(), bpm, meter, subdivision, beats, countIn), cue.trim())
    }
    Column(Modifier.widthIn(max = maxContentWidth).fillMaxSize()) {
        NavigationHeader(
            title = stringResource(if (isNew) Res.string.gig_builder_song_new else Res.string.gig_builder_song_edit),
            onBack = onBack,
        ) {
            Button(onClick = done, enabled = ready, modifier = Modifier.heightIn(min = minimumTouchTargetSize)) {
                Text(stringResource(Res.string.gig_builder_done), fontWeight = FontWeight.Bold)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = spacingSmall),
            verticalArrangement = Arrangement.spacedBy(spacingMedium),
        ) {
            AppTextField(
                value = title,
                onValueChange = { if (it.length <= PracticePreset.MAX_NAME_LENGTH) title = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.gig_builder_song_title),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                ValueStepper(
                    value = bpm,
                    onValueChange = { bpm = it },
                    range = MIN_BPM..MAX_BPM,
                    label = stringResource(Res.string.trainer_bpm),
                    onEnterTempo = { enterTempo = true },
                )
                MySecondaryButton(
                    modifier = Modifier.widthIn(min = 160.dp),
                    onClick = {
                        val now = currentTimeMillis()
                        if (taps.isNotEmpty() && now - taps.last() > TapResetMillis) taps.clear()
                        taps.add(now)
                        if (taps.size > 8) taps.removeAt(0)
                        if (taps.size > 2) {
                            bpmFromTapIntervals(taps.zipWithNext { a, b -> b - a })?.let { bpm = it.coerceIn(MIN_BPM, MAX_BPM) }
                        }
                    },
                ) {
                    Box(Modifier.widthIn(min = 160.dp).heightIn(min = sheetButtonHeight), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(Res.string.gig_builder_tap),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            SongChoice(stringResource(Res.string.gig_builder_meter)) {
                ChoiceGrid(TimeSignature.entries.map { it.label }, meter.ordinal, { meter = TimeSignature.entries[it] }, maxColumns = 3)
            }
            SongChoice(stringResource(Res.string.gig_builder_subdivision)) {
                ChoiceGrid(Subdivision.entries.map { stringResource(it.labelRes) }, subdivision.ordinal, { subdivision = Subdivision.entries[it] }, maxColumns = 2)
            }
            SettingsSwitch(stringResource(Res.string.gig_builder_count_in), countIn, { countIn = it })
            AppTextField(
                value = cue,
                onValueChange = { if (it.length <= PracticeSet.MAX_NOTE_LENGTH) cue = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.gig_builder_note),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = false,
            )
            if (onRemove != null) {
                TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize)) {
                    Icon(Lucide.Trash2, null, Modifier.padding(end = spacingSmall).size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Text(stringResource(Res.string.gig_builder_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (enterTempo) {
        ExactTempoSheet(currentBpm = bpm, onApply = { bpm = it }, onDismiss = { enterTempo = false })
    }
}

@Composable
private fun SongChoice(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.alignContentToStart(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}
