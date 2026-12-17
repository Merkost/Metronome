package com.merkost.metronome.model

const val MAX_BPM = 220
const val MIN_BPM = 40
const val DEFAULT_BPM = 80
internal const val TEMPO_STEPS = MAX_BPM - MIN_BPM - 1
internal val TEMPO_RANGE = MIN_BPM.toFloat()..MAX_BPM.toFloat()
