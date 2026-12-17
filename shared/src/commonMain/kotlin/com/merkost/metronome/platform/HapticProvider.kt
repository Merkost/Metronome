package com.merkost.metronome.platform

import com.merkost.metronome.model.Beat

interface HapticProvider {
    val isSupported: Boolean get() = true
    fun playBeatHaptic(beat: Beat)
    fun playConfirmHaptic()
}
