package com.merkost.metronome.engine

import com.merkost.metronome.platform.AudioFocusController
import com.merkost.metronome.platform.AudioFocusEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile

internal inline fun requestPlaybackFocus(
    audioFocus: AudioFocusController,
    onDenied: () -> Unit,
): Boolean {
    val granted = audioFocus.requestFocus()
    if (!granted) onDenied()
    return granted
}

internal const val DUCKED_CLICK_GAIN = 0.4f
internal const val FOCUS_RESUME_WINDOW_MS = 30_000L

internal class PlaybackFocusCoordinator(
    private val isPlaying: () -> Boolean,
    private val mayResume: () -> Boolean,
    private val stop: () -> Unit,
    private val resume: () -> Unit,
    private val setDuckGain: (Float) -> Unit,
    private val nowMillis: () -> Long,
) {
    private val pausedAtMillis = MutableStateFlow<Long?>(null)
    @Volatile private var ducked = false

    val waitingToResume: Boolean get() = pausedAtMillis.value != null

    fun cancelResume() {
        pausedAtMillis.value = null
    }

    suspend fun awaitResumeDecision() {
        val pausedAt = pausedAtMillis.value ?: return
        val remaining = FOCUS_RESUME_WINDOW_MS + 1 - (nowMillis() - pausedAt)
        withTimeoutOrNull(remaining) { pausedAtMillis.first { it != pausedAt } }
        pausedAtMillis.compareAndSet(pausedAt, null)
    }

    fun onEvent(event: AudioFocusEvent) {
        when (event) {
            AudioFocusEvent.LOSS -> {
                cancelResume()
                if (isPlaying()) stop()
                restoreGain()
            }
            AudioFocusEvent.LOSS_TRANSIENT -> {
                restoreGain()
                if (isPlaying()) {
                    pausedAtMillis.value = if (mayResume()) nowMillis() else null
                    stop()
                }
            }
            AudioFocusEvent.LOSS_TRANSIENT_CAN_DUCK -> {
                if (isPlaying() && !ducked) {
                    ducked = true
                    setDuckGain(DUCKED_CLICK_GAIN)
                }
            }
            AudioFocusEvent.GAIN -> {
                restoreGain()
                val pausedAt = pausedAtMillis.value ?: return
                if (pausedAtMillis.compareAndSet(pausedAt, null) && mayResume() &&
                    nowMillis() - pausedAt in 0..FOCUS_RESUME_WINDOW_MS
                ) resume()
            }
        }
    }

    fun onPlayingChanged(playing: Boolean) {
        if (playing) cancelResume()
    }

    private fun restoreGain() {
        if (ducked) {
            ducked = false
            setDuckGain(1f)
        }
    }
}
