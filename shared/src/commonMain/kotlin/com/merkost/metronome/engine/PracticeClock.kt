package com.merkost.metronome.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.TimeSource

private val origin = TimeSource.Monotonic.markNow()

internal fun monotonicMillis(): Long = origin.elapsedNow().inWholeMilliseconds

internal class PracticeClock(private val now: () -> Long) {
    data class Position(val accumulated: Long = 0L, val startedAt: Long? = null) {
        fun elapsed(at: Long): Long = accumulated + (startedAt?.let { (at - it).coerceAtLeast(0L) } ?: 0L)
    }

    private val position = MutableStateFlow(Position())
    val changes = position.asStateFlow()

    fun setPlaying(playing: Boolean) {
        val current = position.value
        if (playing == (current.startedAt != null)) return
        val instant = now()
        position.value = Position(current.elapsed(instant), instant.takeIf { playing })
    }

    fun elapsed(): Long = position.value.elapsed(now())
}
