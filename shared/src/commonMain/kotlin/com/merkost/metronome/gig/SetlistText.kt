package com.merkost.metronome.gig

import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.presets.PracticePreset

data class PastedSong(val title: String, val bpm: Int?, val timeSignature: TimeSignature?)

data class PastedSetlist(val name: String?, val songs: List<PastedSong>)

private val Numbering = Regex("""^(?:\d{1,3}\s*[.)]|[-*•·])\s+""")
private val FirstSong = Regex("""^1\s*[.)]\s+""")
private val SharedEnding = Regex(""" [-–—] (\d+) BPM, (\d+/\d+)$""")
private val MeterToken = Regex("""\b\d{1,2}/\d{1,2}\b""")
private val TempoAtEnd = Regex("""(\d{2,3})(?:\s*bpm)?[)\]]?$""", RegexOption.IGNORE_CASE)
private val TempoAtStart = Regex("""^(\d{2,3})\s*bpm\b[\s,;:@\-–—|]*(.+)$""", RegexOption.IGNORE_CASE)
private val Separators = setOf(',', ';', ':', '@', '-', '–', '—', '|')
private val Meters = TimeSignature.entries.associateBy { it.label }

fun formatSetlistText(name: String, songs: List<PracticePreset>): String {
    val heading = name.singleLine().replaceFirst(Numbering, "")
    val rows = songs.mapIndexed { index, song ->
        "${index + 1}. ${song.name.singleLine()} - ${song.bpm} BPM, ${song.timeSignature.label}"
    }
    return listOf(heading, rows.joinToString("\n")).filter(String::isNotBlank).joinToString("\n\n")
}

private fun String.singleLine(): String = buildString {
    var gap = false
    for (char in this@singleLine) {
        if (char.isWhitespace() || char.isISOControl()) {
            gap = isNotEmpty()
        } else {
            if (gap) append(' ')
            append(char)
            gap = false
        }
    }
}

private fun String.limitedTo(limit: Int): String {
    if (length <= limit) return this
    return take(if (this[limit - 1].isHighSurrogate()) limit - 1 else limit).trimEnd()
}

fun parseSetlistText(text: String): PastedSetlist {
    val lines = text.lineSequence().map { it.trim() }.filter(String::isNotEmpty).toList()
    val hasHeading = lines.size > 1 && !Numbering.containsMatchIn(lines.first()) && FirstSong.containsMatchIn(lines[1])
    val name = if (hasHeading) lines.first().limitedTo(PracticeSet.MAX_NAME_LENGTH) else null
    val songs = lines.asSequence().drop(if (hasHeading) 1 else 0).mapNotNull(::parseSetlistLine).toList()
    return PastedSetlist(name, songs)
}

private fun parseSetlistLine(raw: String): PastedSong? {
    var line = raw.replaceFirst(Numbering, "").trim()
    if (line.isEmpty()) return null
    SharedEnding.find(line)?.let { ending ->
        val meter = Meters[ending.groupValues[2]]
        val bpm = ending.groupValues[1].toIntOrNull()
        val title = line.take(ending.range.first).trim()
        if (meter != null && bpm != null && bpm in MIN_BPM..MAX_BPM) {
            return title.takeIf(String::isNotBlank)?.let { PastedSong(it.limitedTo(PracticePreset.MAX_NAME_LENGTH), bpm, meter) }
        }
        val unrecognized = if (meter == null) line else line.substringBeforeLast(", ")
        return PastedSong(unrecognized.limitedTo(PracticePreset.MAX_NAME_LENGTH), null, meter)
    }
    val meter = MeterToken.findAll(line).lastOrNull { it.value in Meters }
    val timeSignature = meter?.let { Meters[it.value] }
    if (meter != null) {
        val start = meter.range.first
        val end = meter.range.last + 1
        val surrounding = line.getOrNull(start - 1) to line.getOrNull(end)
        line = when (surrounding) {
            '(' to ')', '[' to ']', '{' to '}' -> line.removeRange(start - 1, end + 1)
            else -> line.removeRange(start, end)
        }.singleLine()
    }
    line = line.trimEnd { it.isWhitespace() || it in Separators }
    TempoAtStart.matchEntire(line)?.let { start ->
        val bpm = start.groupValues[1].toIntOrNull()
        if (bpm != null && bpm in MIN_BPM..MAX_BPM) return song(start.groupValues[2], bpm, timeSignature)
    }
    TempoAtEnd.find(line)?.let { end ->
        val bpm = end.groupValues[1].toIntOrNull()
        val before = line.getOrNull(end.range.first - 1)
        if (bpm != null && bpm in MIN_BPM..MAX_BPM && before?.isDigit() != true) {
            val title = line.take(end.range.first).trimEnd('(', '[')
            return song(title, bpm, timeSignature)
        }
    }
    return song(line, null, timeSignature)
}

private fun song(title: String, bpm: Int?, timeSignature: TimeSignature?): PastedSong? {
    val clean = title.trim { it.isWhitespace() || it in Separators }
    if (clean.isEmpty()) return null
    return PastedSong(clean.limitedTo(PracticePreset.MAX_NAME_LENGTH), bpm, timeSignature)
}
