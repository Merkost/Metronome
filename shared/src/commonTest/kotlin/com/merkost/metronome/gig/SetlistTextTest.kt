package com.merkost.metronome.gig

import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.PracticePreset
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetlistTextTest {
    @Test
    fun leadingBracketsBelongToTheTitleAndBalancedMeterBracketsAreRemoved() {
        assertEquals(
            listOf(
                Triple("(I Can't Get No) Satisfaction", 136, null),
                Triple("[Intro] Midnight Train", 92, TimeSignature.FOUR_FOUR),
                Triple("Blue in Green", 66, TimeSignature.THREE_FOUR),
            ),
            parse("(I Can't Get No) Satisfaction 136\n[Intro] Midnight Train 92 [4/4]\nBlue in Green 66 (3/4)"),
        )
    }

    @Test
    fun numberedSharedLinesKeepLiteralPunctuationAndNestedTempoText() {
        assertEquals(
            listOf(
                Triple("100 BPM", 70, TimeSignature.FOUR_FOUR),
                Triple("What:", 66, TimeSignature.THREE_FOUR),
                Triple("Song - 92 BPM, 4/4", 130, TimeSignature.SIX_EIGHT),
            ),
            parse("1. 100 BPM - 70 BPM, 4/4\n2. What: — 66 BPM, 3/4\n3. Song - 92 BPM, 4/4 – 130 BPM, 6/8"),
        )
    }

    @Test
    fun aHeaderDoesNotBecomeASong() {
        assertEquals(
            listOf(Triple("Route 66", 120, TimeSignature.FOUR_FOUR)),
            parse("  Friday night\r\n\r\n1. Route 66 - 120 BPM, 4/4"),
        )
    }

    private fun parse(text: String) = parseSetlistText(text).songs.map { Triple(it.title, it.bpm, it.timeSignature) }

    private fun preset(title: String, tempo: Int = 120, meter: TimeSignature = TimeSignature.FOUR_FOUR) =
        PracticePreset("song", title, 1L, null, false, 0, tempo, meter, Subdivision.QUARTER, meter.defaultBeats, false)

    @Test
    fun sharedTextHasAFixedFormatAndNormalizesWhitespace() {
        val songs = listOf(preset("  Route\t66  "), preset("Blue\nin\u0000 Green", 66, TimeSignature.THREE_FOUR))
        val text = formatSetlistText(" 1. Friday\n night ", songs)
        assertEquals("Friday night\n\n1. Route 66 - 120 BPM, 4/4\n2. Blue in Green - 66 BPM, 3/4", text)
        assertEquals("Friday night", parseSetlistText(text).name)
        assertEquals("Friday night", parseSetlistText(text.replace("\n\n", "\n")).name)
        assertEquals("1. Opener - 120 BPM, 4/4", formatSetlistText("  ", listOf(preset("Opener"))))
        assertEquals("", formatSetlistText("", emptyList()))
    }

    @Test
    fun numberedSongsNeverBecomeTheHeading() {
        val result = parseSetlistText("1. Opener 90\n1. Encore 80")
        assertNull(result.name)
        assertEquals(listOf("Opener", "Encore"), result.songs.map { it.title })
        assertNull(parseSetlistText("• Opener 90\n1. Encore 80").name)
        assertEquals("x".repeat(80), parseSetlistText("x".repeat(90) + "\n1. Waltz 80").name)
    }

    @Test
    fun unsupportedSharedValuesStayVisibleAndNeverBorrowATitleTempo() {
        val result = parseSetlistText("1. 100 BPM - 120 BPM, 9/8\n2. Waltz - 300 BPM, 3/4")
        assertEquals(listOf(null, null), result.songs.map { it.bpm })
        assertEquals(listOf("100 BPM - 120 BPM, 9/8", "Waltz - 300 BPM"), result.songs.map { it.title })
        assertEquals(listOf(null, TimeSignature.THREE_FOUR), result.songs.map { it.timeSignature })
    }

    @Test
    fun aFullSetAndSeededTitlesRoundTripAcrossAllMeters() {
        val titles = listOf(
            "Route 66", "3/4 Waltz", "100 BPM", "7. Interlude", "(Don't Fear) The Reaper", "What:",
            "Song - 92 BPM, 4/4", "Ночь", "夜曲", "twenty".repeat(13), "x".repeat(80), "[A]", "• 4/4", "-",
        )
        val random = Random(176)
        val alphabet = "AE abc []():•—-12.3/45|;!?BPM,É夜"
        repeat(50) { batch ->
            val songs = List(20) { i ->
                val title = if (batch == 0 && i < titles.size) titles[i] else {
                    buildString { repeat(random.nextInt(1, 81)) { append(alphabet.random(random)) } }
                        .trim().replace(Regex(" +"), " ").ifEmpty { "Song" }
                }
                preset(title, if (i % 2 == 0) 40 else 220, TimeSignature.entries[i % TimeSignature.entries.size])
            }
            val result = parseSetlistText(formatSetlistText("Friday", songs))
            assertEquals("Friday", result.name)
            assertEquals(songs.map { PastedSong(it.name, it.bpm, it.timeSignature) }, result.songs)
        }
    }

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
    fun aTitleMayEndInANumberBeforeTheTempo() {
        assertEquals(
            listOf(Triple("Route 66", 120, null), Triple("Summer of 69", 139, null), Triple("Area 100", 100, null)),
            parse("Route 66 120\nSummer of 69 - 139 bpm\nArea 100 100"),
        )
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
        assertEquals(80, parseSetlistText("x".repeat(200) + " 100").songs.single().title.length)
    }
}
