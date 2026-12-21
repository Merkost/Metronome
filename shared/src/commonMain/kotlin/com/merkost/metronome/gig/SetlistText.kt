package com.merkost.metronome.gig

import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.PracticePreset

data class PastedSong(val title: String, val bpm: Int?, val timeSignature: TimeSignature?)

private val Numbering = Regex("""^\s*(?:\d{1,3}\s*[.)]|[-*•·])\s+""")
private val MeterToken = Regex("""\b(\d{1,2})/(\d{1,2})\b""")
private val TempoAtEnd = Regex("""^(.*?)[\s,;:@\-–—|(\[]*(\d{2,3})(?:\s*bpm)?[)\]]?$""", RegexOption.IGNORE_CASE)
private val TempoAtStart = Regex("""^(\d{2,3})\s*bpm\b[\s,;:@\-–—|]*(.+)$""", RegexOption.IGNORE_CASE)
private val Separators = setOf(',', ';', ':', '@', '-', '–', '—', '|', '(', '[')

fun parseSetlistText(text: String): List<PastedSong> = text.lineSequence().mapNotNull(::parseSetlistLine).toList()

private fun parseSetlistLine(raw: String): PastedSong? {
    var line = raw.replace(Numbering, "").trim()
    if (line.isEmpty()) return null
    val meter = MeterToken.findAll(line).lastOrNull { match ->
        TimeSignature.entries.any { it.label == match.value }
    }
    val timeSignature = meter?.let { found -> TimeSignature.entries.first { it.label == found.value } }
    if (meter != null) {
        line = line.removeRange(meter.range).replace(Regex("""\s{2,}"""), " ")
    }
    line = line.trimEnd { it.isWhitespace() || it in Separators }
    TempoAtStart.matchEntire(line)?.let { start ->
        val bpm = start.groupValues[1].toInt()
        if (bpm in MIN_BPM..MAX_BPM) return song(start.groupValues[2], bpm, timeSignature)
    }
    val end = TempoAtEnd.matchEntire(line)
    if (end != null) {
        val bpm = end.groupValues[2].toInt()
        val title = end.groupValues[1]
        if (bpm in MIN_BPM..MAX_BPM && title.lastOrNull()?.isDigit() != true) return song(title, bpm, timeSignature)
    }
    return song(line, null, timeSignature)
}

private fun song(title: String, bpm: Int?, timeSignature: TimeSignature?): PastedSong? {
    val clean = title.trim().trimEnd { it.isWhitespace() || it in Separators }.trimStart { it.isWhitespace() || it in Separators }
    if (clean.isEmpty()) return null
    return PastedSong(clean.take(PracticePreset.MAX_NAME_LENGTH), bpm, timeSignature)
}
