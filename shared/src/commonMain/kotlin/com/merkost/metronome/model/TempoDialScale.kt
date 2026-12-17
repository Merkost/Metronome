package com.merkost.metronome.model

import kotlin.math.roundToInt

internal object TempoDialScale {
    const val START = 150f
    const val SWEEP = 240f
    private const val DEGREES_PER_BPM = SWEEP / (MAX_BPM - MIN_BPM)

    fun angle(bpm: Int): Float = START + (bpm - MIN_BPM) * DEGREES_PER_BPM

    fun bpmAt(angle: Float): Int? {
        val degrees = ((angle - START) % 360f + 360f) % 360f
        if (degrees !in 0f..SWEEP) return null
        return (MIN_BPM + degrees / DEGREES_PER_BPM).roundToInt()
    }

    class Drag(startAngle: Float, startBpm: Int) {
        private var lastAngle = startAngle
        private var value = startBpm.toFloat()

        fun moveTo(angle: Float): Int {
            val delta = (angle - lastAngle + 540f) % 360f - 180f
            lastAngle = angle
            value = (value + delta / DEGREES_PER_BPM).coerceIn(MIN_BPM.toFloat(), MAX_BPM.toFloat())
            return value.roundToInt()
        }
    }
}
