package com.merkost.metronome.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Timer
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.pulseOnAppear
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_timer_done
import metronome.shared.generated.resources.timer_open
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private enum class TimerMode { Elapsed, Countdown, Done }

@Composable
fun TimerChip(
    modifier: Modifier = Modifier,
    stopWatchElapsed: Long,
    timerGoal: Long?,
    timerRemaining: Long,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val mode = when {
        timerGoal == null -> TimerMode.Elapsed
        timerRemaining <= 0L -> TimerMode.Done
        else -> TimerMode.Countdown
    }
    val label = when (mode) {
        TimerMode.Elapsed -> TimestampMillisecondsFormatter.format(stopWatchElapsed)
        TimerMode.Countdown -> TimestampMillisecondsFormatter.countdown(timerRemaining)
        TimerMode.Done -> stringResource(Res.string.main_timer_done)
    }
    TransportAction(
        description = stringResource(Res.string.timer_open),
        onClick = onClick,
        modifier = modifier,
        status = label,
    ) {
        AnimatedContent(mode, transitionSpec = { AppAnimations.fadeScaleTransform }, label = "timerMode") { current ->
            when (current) {
                TimerMode.Elapsed -> Icon(Lucide.Timer, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(transportIconSize))
                TimerMode.Done -> Icon(Lucide.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(transportIconSize).pulseOnAppear())
                TimerMode.Countdown -> ProgressRing(
                    progress = 1f - timerRemaining.toFloat() / (timerGoal ?: 1L).coerceAtLeast(1L),
                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(transportIconSize),
                )
            }
        }
        TransportLabel(label)
    }
}

@Preview
@Composable
private fun TimerChipPreview() {
    MaterialTheme { TimerChip(Modifier.size(110.dp, 85.dp), 0L, 60_000L, 24_000L, true, {}) }
}
