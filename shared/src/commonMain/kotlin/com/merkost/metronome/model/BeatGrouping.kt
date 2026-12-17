package com.merkost.metronome.model

internal class BeatGrouping(vararg lengths: Int) {
    val label = lengths.joinToString(" + ")
    val beats = lengths.flatMap { count -> List(count) { if (it == 0) Beat.HIGH else Beat.LOW } }
}

internal val TimeSignature.groupings: List<BeatGrouping>
    get() = when (this) {
        TimeSignature.FIVE_FOUR -> listOf(BeatGrouping(3, 2), BeatGrouping(2, 3))
        TimeSignature.SIX_EIGHT -> listOf(BeatGrouping(3, 3), BeatGrouping(2, 2, 2))
        TimeSignature.SEVEN_EIGHT -> listOf(BeatGrouping(2, 2, 3), BeatGrouping(2, 3, 2), BeatGrouping(3, 2, 2))
        else -> emptyList()
    }

internal fun beatRowSizes(beats: List<Beat>, capacity: Int): List<Int> {
    if (beats.isEmpty()) return emptyList()
    val perRow = capacity.coerceAtLeast(1)
    if (beats.size <= perRow) return listOf(beats.size)
    val rowCount = (beats.size + perRow - 1) / perRow
    if (rowCount == 2 && beats.size % 2 != 0 && beats[beats.size / 2] == Beat.HIGH) {
        return listOf(beats.size / 2, beats.size / 2 + 1)
    }
    return List(rowCount) { beats.size / rowCount + if (it < beats.size % rowCount) 1 else 0 }
}
