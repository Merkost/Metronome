package com.merkost.metronome.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BeatGroupingTest {
    @Test
    fun allOfferedPatternsKeepTheNumberOfBeatsAndLeaveOldMetersAlone() {
        for (meter in TimeSignature.entries) {
            for (group in meter.groupings) {
                assertEquals(meter.defaultBeats.size, group.beats.size)
                assertEquals(Beat.HIGH, group.beats.first())
            }
        }
        assertEquals(listOf(0, 3, 6), accents(TimeSignature.SEVEN_EIGHT.defaultBeats))
        assertEquals(listOf(listOf(0, 2, 4), listOf(0, 2, 5), listOf(0, 3, 5)), TimeSignature.SEVEN_EIGHT.groupings.map { accents(it.beats) })
    }

    @Test
    fun beatsStayInOneRowWhenTheyFitAndWrapWithBalancedGroups() {
        val seven = TimeSignature.SEVEN_EIGHT
        assertEquals(listOf(7), beatRowSizes(seven.defaultBeats, 7))
        assertEquals(listOf(3, 4), beatRowSizes(seven.defaultBeats, 5))
        assertEquals(listOf(4, 3), beatRowSizes(seven.groupings.first().beats, 6))
        assertEquals(listOf(3, 4), beatRowSizes(seven.groupings.last().beats, 6))
        for (meter in TimeSignature.entries) {
            for (capacity in 1..7) {
                val rows = beatRowSizes(meter.defaultBeats, capacity)
                assertEquals(meter.defaultBeats.size, rows.sum())
                assertTrue(rows.all { it in 1..capacity })
            }
        }
    }

    private fun accents(beats: List<Beat>) = beats.indices.filter { beats[it] == Beat.HIGH }
}
