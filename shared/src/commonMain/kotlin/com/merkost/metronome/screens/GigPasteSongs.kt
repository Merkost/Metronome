package com.merkost.metronome.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.AppTextField
import com.merkost.metronome.gig.PastedSong
import com.merkost.metronome.gig.parseSetlistText
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_paste_add
import metronome.shared.generated.resources.gig_paste_field
import metronome.shared.generated.resources.gig_paste_hint
import metronome.shared.generated.resources.gig_paste_limit
import metronome.shared.generated.resources.gig_paste_name
import metronome.shared.generated.resources.gig_paste_no_tempo
import metronome.shared.generated.resources.gig_song_count
import metronome.shared.generated.resources.tempo_with_caption
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal const val PastedDefaultBpm = 100

internal fun PastedSong.toDraft(): PracticePresetDraft {
    val meter = timeSignature ?: TimeSignature.FOUR_FOUR
    return PracticePresetDraft(title, bpm ?: PastedDefaultBpm, meter, Subdivision.QUARTER, meter.defaultBeats, true)
}

@Composable
internal fun PasteSongsContent(
    room: Int,
    onAdd: (List<PracticePresetDraft>, String?) -> Unit,
    modifier: Modifier = Modifier,
    setlistName: String = "",
    initialText: String = "",
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    val parsed = remember(text) { parseSetlistText(text) }
    val name = parsed.name.takeIf { setlistName.isBlank() }
    val songs = parsed.songs.take(room.coerceAtLeast(0))
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(bottom = spacingMedium), verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        Text(
            stringResource(Res.string.gig_paste_hint),
            style = MaterialTheme.typography.bodyMedium.alignContentToStart(),
            color = colors.onSurfaceVariant,
        )
        AppTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
            label = stringResource(Res.string.gig_paste_field),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            singleLine = false,
        )
        if (songs.isNotEmpty()) {
            if (name != null) {
                Text(
                    stringResource(Res.string.gig_paste_name, name),
                    style = MaterialTheme.typography.titleMedium.alignContentToStart(),
                    color = colors.onSurface,
                )
            }
            Text(
                pluralStringResource(Res.plurals.gig_song_count, songs.size, songs.size),
                style = MaterialTheme.typography.titleSmall.alignContentToStart(),
                color = colors.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                songs.forEach { PastedRow(it) }
            }
        }
        if (parsed.songs.size > songs.size) {
            Text(
                stringResource(Res.string.gig_paste_limit, room.coerceAtLeast(0)),
                style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                color = colors.error,
            )
        }
        Button(
            onClick = { onAdd(songs.map { it.toDraft() }, name) },
            enabled = songs.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
            shape = CircleShape,
        ) {
            Text(stringResource(Res.string.gig_paste_add), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PastedRow(song: PastedSong) {
    val colors = MaterialTheme.colorScheme
    val meter = (song.timeSignature ?: TimeSignature.FOUR_FOUR).label
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(cornerRadiusLarge)).background(colors.surfaceContainerLow)
            .padding(horizontal = spacingMedium, vertical = spacingSmall),
    ) {
        Text(
            song.title,
            style = MaterialTheme.typography.titleMedium.alignContentToStart(),
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val bpm = song.bpm
        Text(
            if (bpm != null) stringResource(Res.string.tempo_with_caption, bpm, meter)
            else stringResource(Res.string.gig_paste_no_tempo, PastedDefaultBpm),
            style = MaterialTheme.typography.bodySmall.alignContentToStart(),
            color = if (bpm != null) colors.onSurfaceVariant else colors.error,
        )
    }
}
