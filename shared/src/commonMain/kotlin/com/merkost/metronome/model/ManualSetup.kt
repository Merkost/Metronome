package com.merkost.metronome.model

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ManualSetup(
    val bpm: Int = DEFAULT_BPM,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val subdivision: Subdivision = Subdivision.QUARTER,
    val patterns: Map<TimeSignature, List<Beat>> = emptyMap(),
) {
    fun beatsFor(meter: TimeSignature): List<Beat> = patterns[meter] ?: meter.defaultBeats

    fun withPattern(meter: TimeSignature, beats: List<Beat>): ManualSetup = copy(
        timeSignature = meter,
        patterns = if (beats == meter.defaultBeats) patterns - meter else patterns + (meter to beats),
    )
}

internal class ManualSetupStore(private val datastore: AppDatastore) {
    private val current = MutableStateFlow(ManualSetup())
    private val changes = Channel<Unit>(Channel.CONFLATED)
    private val writes = Mutex()
    private var saved = current.value

    fun restore(setup: ManualSetup) {
        saved = setup
        current.value = setup
    }

    fun beatsFor(meter: TimeSignature) = current.value.beatsFor(meter)

    fun change(edit: (ManualSetup) -> ManualSetup) {
        current.update(edit)
        changes.trySend(Unit)
    }

    suspend fun flush() = writes.withLock {
        val latest = current.value
        if (saved != latest) {
            datastore.saveManualSetup(latest)
            saved = latest
        }
    }

    suspend fun collect(save: suspend () -> Unit) {
        for (change in changes) {
            save()
            delay(150)
        }
    }
}
