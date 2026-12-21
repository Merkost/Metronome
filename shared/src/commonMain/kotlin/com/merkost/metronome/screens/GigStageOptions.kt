package com.merkost.metronome.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.AppSegmentedControl
import com.merkost.metronome.gig.GigCountIn
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.gig.StageBeats
import com.merkost.metronome.gig.StageFlash
import com.merkost.metronome.gig.StageFocus
import com.merkost.metronome.gig.StageLook
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.ui.theme.StageTheme
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_beats_bars
import metronome.shared.generated.resources.gig_beats_numbers
import metronome.shared.generated.resources.gig_count_in_always
import metronome.shared.generated.resources.gig_count_in_never
import metronome.shared.generated.resources.gig_count_in_song
import metronome.shared.generated.resources.gig_flash_accent
import metronome.shared.generated.resources.gig_flash_beat
import metronome.shared.generated.resources.gig_flash_off
import metronome.shared.generated.resources.gig_focus_song
import metronome.shared.generated.resources.gig_focus_tempo
import metronome.shared.generated.resources.gig_look_contrast
import metronome.shared.generated.resources.gig_look_dark
import metronome.shared.generated.resources.gig_look_theme
import metronome.shared.generated.resources.gig_option_beats
import metronome.shared.generated.resources.gig_option_count_in
import metronome.shared.generated.resources.gig_option_flash
import metronome.shared.generated.resources.gig_option_focus
import metronome.shared.generated.resources.gig_option_look
import metronome.shared.generated.resources.gig_option_set_time
import metronome.shared.generated.resources.gig_option_set_time_subtitle
import metronome.shared.generated.resources.gig_preview_song
import metronome.shared.generated.resources.settings_gig_awake
import metronome.shared.generated.resources.settings_gig_awake_subtitle
import metronome.shared.generated.resources.settings_gig_lock
import metronome.shared.generated.resources.settings_gig_lock_subtitle
import metronome.shared.generated.resources.settings_gig_notes
import metronome.shared.generated.resources.settings_gig_notes_subtitle
import metronome.shared.generated.resources.settings_gig_up_next
import metronome.shared.generated.resources.settings_gig_up_next_subtitle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GigStageOptionsContent(
    settings: GigSettings,
    palette: AppColorScheme,
    mobile: Boolean,
    onChange: (GigSettings) -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = true,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        if (preview) StagePreview(settings, palette)
        StageChoice(
            stringResource(Res.string.gig_option_focus),
            listOf(stringResource(Res.string.gig_focus_tempo), stringResource(Res.string.gig_focus_song)),
            settings.focus.ordinal,
        ) { onChange(settings.copy(focus = StageFocus.entries[it])) }
        StageChoice(
            stringResource(Res.string.gig_option_beats),
            listOf(stringResource(Res.string.gig_beats_bars), stringResource(Res.string.gig_beats_numbers)),
            settings.beats.ordinal,
        ) { onChange(settings.copy(beats = StageBeats.entries[it])) }
        StageChoice(
            stringResource(Res.string.gig_option_flash),
            listOf(
                stringResource(Res.string.gig_flash_off),
                stringResource(Res.string.gig_flash_accent),
                stringResource(Res.string.gig_flash_beat),
            ),
            settings.flash.ordinal,
        ) { onChange(settings.copy(flash = StageFlash.entries[it])) }
        StageChoice(
            stringResource(Res.string.gig_option_look),
            listOf(
                stringResource(Res.string.gig_look_theme),
                stringResource(Res.string.gig_look_dark),
                stringResource(Res.string.gig_look_contrast),
            ),
            settings.look.ordinal,
        ) { onChange(settings.copy(look = StageLook.entries[it])) }
        StageChoice(
            stringResource(Res.string.gig_option_count_in),
            listOf(
                stringResource(Res.string.gig_count_in_song),
                stringResource(Res.string.gig_count_in_always),
                stringResource(Res.string.gig_count_in_never),
            ),
            settings.countIn.ordinal,
        ) { onChange(settings.copy(countIn = GigCountIn.entries[it])) }
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            SettingsSwitch(stringResource(Res.string.settings_gig_up_next), settings.showUpNext, { onChange(settings.copy(showUpNext = it)) }, stringResource(Res.string.settings_gig_up_next_subtitle))
            SettingsSwitch(stringResource(Res.string.settings_gig_notes), settings.showNotes, { onChange(settings.copy(showNotes = it)) }, stringResource(Res.string.settings_gig_notes_subtitle))
            SettingsSwitch(stringResource(Res.string.gig_option_set_time), settings.showSetTime, { onChange(settings.copy(showSetTime = it)) }, stringResource(Res.string.gig_option_set_time_subtitle))
            SettingsSwitch(stringResource(Res.string.settings_gig_lock), settings.lockOnStart, { onChange(settings.copy(lockOnStart = it)) }, stringResource(Res.string.settings_gig_lock_subtitle))
            if (mobile) {
                SettingsSwitch(stringResource(Res.string.settings_gig_awake), settings.keepScreenAwake, { onChange(settings.copy(keepScreenAwake = it)) }, stringResource(Res.string.settings_gig_awake_subtitle))
            }
        }
    }
}

@Composable
private fun StageChoice(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.alignContentToStart(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        AppSegmentedControl(options, selected, onSelect)
    }
}

@Composable
private fun StagePreview(settings: GigSettings, palette: AppColorScheme) {
    val song = stringResource(Res.string.gig_preview_song)
    StageTheme(settings.look, palette) {
        val colors = MaterialTheme.colorScheme
        val songFirst = settings.focus == StageFocus.Song
        Surface(
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
            shape = RoundedCornerShape(cornerRadiusLarge),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Column(
                Modifier.padding(spacingMedium),
                verticalArrangement = Arrangement.spacedBy(spacingSmall),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    song,
                    style = if (songFirst) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(cornerRadiusMedium))
                        .background(colors.primaryContainer).padding(spacingSmall),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
                        StageBeatRow(TimeSignature.FOUR_FOUR.defaultBeats, 0, settings.beats, compact = true)
                    }
                    Text(
                        "92",
                        style = if (songFirst) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
internal fun StageBeatRow(
    beats: List<com.merkost.metronome.model.Beat>,
    currentIndex: Int?,
    style: StageBeats,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (style == StageBeats.Bars) {
        StageBeatBars(beats, currentIndex, modifier)
        return
    }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(if (compact) 24.dp else 48.dp),
        horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2),
    ) {
        beats.forEachIndexed { index, beat ->
            val current = index == currentIndex
            Box(
                Modifier.weight(1f).height(if (compact) 24.dp else 48.dp)
                    .clip(RoundedCornerShape(cornerRadiusMedium))
                    .background(
                        if (current) colors.primary
                        else colors.onSurface.copy(alpha = if (beat == com.merkost.metronome.model.Beat.HIGH) 0.16f else 0.07f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${index + 1}",
                    style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleLarge)
                        .copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (current) colors.onPrimary
                    else colors.onSurface.copy(alpha = if (beat == com.merkost.metronome.model.Beat.MUTE) 0.4f else 1f),
                )
            }
        }
    }
}
