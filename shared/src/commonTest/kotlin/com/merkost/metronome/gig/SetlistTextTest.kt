package com.merkost.metronome.gig

import com.merkost.metronome.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals

class SetlistTextTest {
    private fun parse(text: String) = parseSetlistText(text).map { Triple(it.title, it.bpm, it.timeSignature) }

    @Test
    fun aTempoAtTheEndOfTheLineIsTheTempo() {
        assertEquals(
            listOf(Triple("Midnight Train", 92, null), Triple("Blue in Green", 66, null)),
            parse("Midnight Train 92\nBlue in Green, 66 bpm"),
        )
    }

    @Test
    fun numberingBulletsAndSeparatorsAreDropped() {
        assertEquals(
            listOf(
                Triple("Midnight Train", 92, null),
                Triple("Blue in Green", 66, null),
                Triple("Chasing Light", 128, null),
                Triple("Last Waltz", 84, null),
            ),
            parse("1. Midnight Train - 92\n2) Blue in Green (66)\n• Chasing Light @ 128\n\t\n- Last Waltz\t84 BPM"),
        )
    }

    @Test
    fun aMeterCanSitAnywhereOnTheLine() {
        assertEquals(
            listOf(
                Triple("Blue in Green", 66, TimeSignature.THREE_FOUR),
                Triple("Last Waltz", 84, TimeSignature.SIX_EIGHT),
            ),
            parse("Blue in Green 66 3/4\nLast Waltz 6/8 - 84"),
        )
    }

    @Test
    fun aTempoMayLeadWhenItNamesBpm() {
        assertEquals(listOf(Triple("Midnight Train", 92, null)), parse("92 bpm - Midnight Train"))
    }

    @Test
    fun aLineWithoutATempoKeepsItsTitle() {
        assertEquals(
            listOf(Triple("Encore", null, null), Triple("99 Luftballons", null, null)),
            parse("Encore\n99 Luftballons"),
        )
    }

    @Test
    fun numbersOutsideTheTempoRangeStayInTheTitle() {
        assertEquals(
            listOf(Triple("Song 1234", null, null), Triple("Rise 20", null, null), Triple("Fast 400", null, null)),
            parse("Song 1234\nRise 20\nFast 400"),
        )
    }

    @Test
    fun blankLinesAndLinesWithoutATitleAreSkipped() {
        assertEquals(listOf(Triple("Encore", null, null)), parse("\n  \n92\n3/4\nEncore\n"))
    }

    @Test
    fun longTitlesAreShortened() {
        assertEquals(80, parseSetlistText("x".repeat(200) + " 100").single().title.length)
    }
}
