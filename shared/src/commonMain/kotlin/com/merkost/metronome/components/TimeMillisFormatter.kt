package com.merkost.metronome.components

import androidx.compose.runtime.Composable
import com.merkost.metronome.model.clockText
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.duration_hours_minutes
import metronome.shared.generated.resources.duration_minutes
import metronome.shared.generated.resources.duration_seconds
import org.jetbrains.compose.resources.stringResource

object TimestampMillisecondsFormatter {

    fun countdown(remaining: Long): String =
        clockText(if (remaining > 0L) (remaining - 1L) / 1_000L + 1L else 0L)

    fun format(timestamp: Long): String = clockText(timestamp / 1_000L)

    @Composable
    fun formatHuman(timestamp: Long): String {
        val totalMinutes = timestamp / 60_000
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 -> stringResource(Res.string.duration_hours_minutes, hours, minutes)
            minutes > 0 -> stringResource(Res.string.duration_minutes, minutes)
            timestamp > 0 -> stringResource(Res.string.duration_seconds, (timestamp / 1_000).coerceAtLeast(1L))
            else -> stringResource(Res.string.duration_minutes, 0)
        }
    }
}
