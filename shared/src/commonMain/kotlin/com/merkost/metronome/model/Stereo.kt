package com.merkost.metronome.model

internal fun stereoGains(pan: Int, volume: Float = 1f): Pair<Float, Float> {
    val level = volume.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    val balance = pan.coerceIn(-5, 5)
    val left = level * if (balance > 0) (5 - balance) / 5f else 1f
    val right = level * if (balance < 0) (5 + balance) / 5f else 1f
    return left to right
}
