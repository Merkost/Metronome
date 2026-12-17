package com.merkost.metronome.presets

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

data class PendingPreset(
    val preset: PracticePreset,
    val sessionId: String? = null,
    val stepIndex: Int? = null,
)

data class ActivePresetState(
    val active: PracticePreset? = null,
    val queued: PendingPreset? = null,
    val isEdited: Boolean = false,
) {
    val pending: PracticePreset? = queued?.preset
}

class ActivePresetTracker {
    private val mutableState = MutableStateFlow(ActivePresetState())
    val state: StateFlow<ActivePresetState> = mutableState.asStateFlow()

    fun pending(preset: PracticePreset, sessionId: String? = null, stepIndex: Int? = null) {
        mutableState.update { it.copy(queued = PendingPreset(preset, sessionId, stepIndex)) }
    }

    fun request(preset: PracticePreset, isPlaying: Boolean, sessionId: String? = null): PracticePreset? {
        return if (isPlaying) {
            pending(preset, sessionId)
            null
        } else {
            applied(preset)
            preset
        }
    }

    fun discardPending() {
        mutableState.update { it.copy(queued = null) }
    }

    fun takePending(sessionId: String?, stepIndex: Int?): PendingPreset? {
        fun PendingPreset.matches() = this.sessionId == sessionId && this.stepIndex == stepIndex
        val previous = mutableState.getAndUpdate { current ->
            val change = current.queued ?: return@getAndUpdate current
            if (change.matches()) ActivePresetState(active = change.preset) else current.copy(queued = null)
        }
        return previous.queued?.takeIf { it.matches() }
    }

    fun consumePendingAtBarBoundary(): PracticePreset? = takePending(null, null)?.preset

    fun applied(preset: PracticePreset) {
        mutableState.value = ActivePresetState(active = preset)
    }

    fun stored(preset: PracticePreset) {
        mutableState.update { it.copy(active = preset, isEdited = false) }
    }

    fun changed() {
        mutableState.update { current ->
            if (current.active == null) current else current.copy(isEdited = true)
        }
    }

    fun removed(id: String) {
        mutableState.update { current ->
            current.copy(
                active = current.active?.takeUnless { it.id == id },
                queued = current.queued?.takeUnless { it.stepIndex == null && it.preset.id == id },
                isEdited = if (current.active?.id == id) false else current.isEdited,
            )
        }
    }
}
