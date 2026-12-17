package com.merkost.metronome.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pointer
import com.merkost.metronome.model.BeatPulse
import com.merkost.metronome.model.StopWatchState
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.defaultPlayButtonSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.controlTextAutoSize
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_hint_pause
import metronome.shared.generated.resources.main_hint_play
import metronome.shared.generated.resources.tap_tempo_label
import metronome.shared.generated.resources.tap_to_set_tempo
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

internal val transportIconSize = 24.dp

@Composable
fun MainButtonsRow(
    modifier: Modifier,
    isPlaying: Boolean,
    stopWatchState: StopWatchState,
    timerGoal: Long?,
    timerRemaining: Long,
    barStart: BeatPulse? = null,
    onPlayPause: (isPlaying: Boolean) -> Unit,
    onTempoTap: () -> Unit,
    onTimerClick: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimerChip(
            modifier = Modifier.weight(1f),
            stopWatchElapsed = stopWatchState.elapsedTime,
            timerGoal = timerGoal,
            timerRemaining = timerRemaining,
            isPlaying = isPlaying,
            onClick = onTimerClick,
        )

        HintTooltip(stringResource(if (isPlaying) Res.string.main_hint_pause else Res.string.main_hint_play)) {
            PlayButton(
                Modifier,
                isPlaying = isPlaying,
                barStart = barStart,
                onClick = { onPlayPause(isPlaying) }
            )
        }

        val haptics = rememberAppHaptics()
        TransportAction(
            description = stringResource(Res.string.tap_to_set_tempo),
            onClick = {
                haptics.tick()
                onTempoTap()
            },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Lucide.Pointer, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(transportIconSize))
            TransportLabel(stringResource(Res.string.tap_tempo_label), maxLines = 2)
        }
    }
}

@Composable
internal fun TransportAction(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    status: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadiusLarge)
    Column(
        modifier = modifier.height(defaultPlayButtonSize).clip(shape)
            .pressableSurface(onClick = onClick, hoverShape = shape)
            .clearAndSetSemantics {
                contentDescription = description
                if (status != null) stateDescription = status
            }
            .padding(vertical = spacingSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterVertically),
        content = content,
    )
}

@Composable
internal fun TransportLabel(text: String, maxLines: Int = 1) {
    val density = LocalDensity.current
    val room = defaultPlayButtonSize - transportIconSize - spacingSmall * 3
    val slot = with(density) { 20.sp.toDp().coerceIn(20.dp, room) }
    val largest = with(density) { 24.dp.toSp().value.coerceIn(8f, 16f).sp }
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().height(slot).wrapContentHeight(),
        maxLines = maxLines,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 1.15.em, fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurface,
        autoSize = controlTextAutoSize(largest),
    )
}

@Preview
@Composable
private fun TransportActionPreview() {
    MaterialTheme {
        TransportAction(stringResource(Res.string.tap_to_set_tempo), {}) {
            TransportLabel(stringResource(Res.string.tap_tempo_label))
        }
    }
}

@Preview
@Composable
private fun MainButtonsPreview() {
    MaterialTheme { MainButtonsRow(Modifier, false, StopWatchState(), null, 0L, onPlayPause = {}, onTempoTap = {}, onTimerClick = {}) }
}
