package com.merkost.metronome.model

data class StopWatchState(
    val startTime: Long = 0,
    val elapsedTime: Long = 0
)

internal fun clockText(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val minutes = seconds / 60
    val hours = minutes / 60
    val tail = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0L) {
        "$hours:${(minutes % 60).toString().padStart(2, '0')}:$tail"
    } else {
        "$minutes:$tail"
    }
}
