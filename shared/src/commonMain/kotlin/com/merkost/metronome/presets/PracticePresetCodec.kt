package com.merkost.metronome.presets

import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.model.readStoredRecords

object PracticePresetCodec {
    private const val VERSION = "v1"
    private const val FIELD_COUNT = 12

    fun encode(presets: List<PracticePreset>): String = presets.joinToString("\n") { preset ->
        listOf(
            VERSION,
            escape(preset.id),
            escape(preset.name),
            preset.createdAtEpochMillis.toString(),
            preset.lastUsedAtEpochMillis?.toString().orEmpty(),
            if (preset.isFavourite) "1" else "0",
            preset.sortPosition.toString(),
            preset.bpm.toString(),
            preset.timeSignature.name,
            preset.subdivision.name,
            preset.beats.joinToString(",") { it.name },
            if (preset.countInEnabled) "1" else "0",
        ).joinToString("\t")
    }

    fun decode(raw: String?): List<PracticePreset> = read(raw).readable

    internal fun read(raw: String?) = readStoredRecords(raw, ::decodeRecord, ::unescape)

    internal fun hasUnsupportedRhythm(record: String): Boolean {
        val fields = record.split('\t')
        if (fields.size < FIELD_COUNT || fields[0] != VERSION || unescape(fields[1]).isBlank()) return false
        if (unescape(fields[2]).trim().length !in 1..PracticePreset.MAX_NAME_LENGTH) return false
        if (fields[3].toLongOrNull() == null || fields[6].toIntOrNull() == null) return false
        if (fields[4].isNotEmpty() && fields[4].toLongOrNull() == null) return false
        val bpm = fields[7].toIntOrNull() ?: return false
        val beats = fields[10].split(',')
        if (fields[8].isBlank() || fields[9].isBlank() || beats.any { it.isBlank() }) return false
        val meter = TimeSignature.entries.find { it.name == fields[8] }
        if (meter != null && beats.size != meter.defaultBeats.size) return false
        return bpm !in MIN_BPM..MAX_BPM || meter == null ||
            Subdivision.entries.none { it.name == fields[9] } ||
            beats.any { name -> Beat.entries.none { it.name == name } }
    }

    private fun decodeRecord(record: String): PracticePreset? {
        val fields = record.split('\t')
        if (fields.size < FIELD_COUNT || fields[0] != VERSION) return null
        return runCatching {
            val id = unescape(fields[1])
            val name = unescape(fields[2])
            val timeSignature = TimeSignature.valueOf(fields[8])
            val beats = fields[10].split(',').map(Beat::valueOf)
            val draft = PracticePresetDraft(
                name = name,
                bpm = fields[7].toInt(),
                timeSignature = timeSignature,
                subdivision = Subdivision.valueOf(fields[9]),
                beats = beats,
                countInEnabled = fields[11] == "1",
            )
            if (id.isBlank() || draft.validationError != null) return null
            PracticePreset(
                id = id,
                name = draft.normalizedName,
                createdAtEpochMillis = fields[3].toLong().coerceAtLeast(0L),
                lastUsedAtEpochMillis = fields[4].takeIf(String::isNotEmpty)?.toLong()?.coerceAtLeast(0L),
                isFavourite = fields[5] == "1",
                sortPosition = fields[6].toInt().coerceAtLeast(0),
                bpm = draft.bpm,
                timeSignature = draft.timeSignature,
                subdivision = draft.subdivision,
                beats = draft.beats,
                countInEnabled = draft.countInEnabled,
            )
        }.getOrNull()
    }

    private fun escape(value: String): String = value
        .replace("%", "%25")
        .replace("\t", "%09")
        .replace("\r", "%0D")
        .replace("\n", "%0A")

    private fun unescape(value: String): String = value
        .replace("%0A", "\n")
        .replace("%0D", "\r")
        .replace("%09", "\t")
        .replace("%25", "%")
}
