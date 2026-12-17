package com.merkost.metronome.model

import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val Int.interval: Int
    get() = (60_000.0 / this).roundToInt()

data class MetronomeState(
    val beats: List<Beat> = listOf(
        Beat.HIGH,
        Beat.LOW,
        Beat.LOW,
        Beat.LOW
    ),
    val playing: Boolean = false,
    val rhythm: Int = DEFAULT_BPM,
    val stopWatchState: StopWatchState = StopWatchState(),
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val subdivision: Subdivision = Subdivision.QUARTER,
) {

    val interval: Int
        get() = rhythm.interval

    val beatDuration: Duration
        get() = (60_000.0 / rhythm).milliseconds

    val tempoName: String
        get() = when {
            rhythm in 168..200 -> "Presto"
            rhythm in 120..167 -> "Allegro"
            rhythm in 108..119 -> "Moderato"
            rhythm in 76..107 -> "Andante"
            rhythm in 66..75 -> "Adagio"
            rhythm in 40..65 -> "Largo"
            else -> "Prestissimo"
        }
}
