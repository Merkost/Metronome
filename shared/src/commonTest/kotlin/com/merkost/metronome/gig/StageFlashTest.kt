package com.merkost.metronome.gig

import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StageFlashTest {
    @Test
    fun fullyAccentedBarsNeverGiveFourFlashesInOneSecond() {
        for (meter in TimeSignature.entries) {
            val beats = List(meter.defaultBeats.size) { Beat.HIGH }
            for (bpm in MIN_BPM..MAX_BPM) {
                for (mode in listOf(StageFlash.Beat, StageFlash.Accent)) {
                    val flashes = (0 until beats.size * 4).filter {
                        (mode.strength(beats, it % beats.size, bpm, reducedMotion = false) ?: 0f) > 0f
                    }
                    assertTrue(flashes.isNotEmpty())
                    for (i in 3 until flashes.size) {
                        assertTrue((flashes[i] - flashes[i - 3]) * 60 >= bpm, "$meter $bpm $mode")
                    }
                }
            }
        }
    }

    @Test
    fun flashHonoursAccentsMutedBeatsAndReducedMotion() {
        val beats = listOf(Beat.HIGH, Beat.HIGH, Beat.LOW, Beat.MUTE)
        assertEquals(1f, StageFlash.Accent.strength(beats, 1, 180, false))
        assertEquals(null, StageFlash.Accent.strength(beats, 2, 120, false))
        assertEquals(0.6f, StageFlash.Beat.strength(beats, 2, 120, false))
        assertEquals(null, StageFlash.Beat.strength(beats, 3, 120, false))
        assertEquals(0f, StageFlash.Beat.strength(beats, 0, 120, true))
        assertEquals(0f, StageFlash.Off.strength(beats, 0, 120, false))
    }
}
