package com.merkost.metronome.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TempoDialScaleTest {
    @Test
    fun theTrackCoversEveryIntegerInClockwiseOrder() {
        for (bpm in MIN_BPM..MAX_BPM) {
            val angle = TempoDialScale.angle(bpm)
            assertEquals(bpm, TempoDialScale.bpmAt(angle % 360f))
            assertEquals(bpm, TempoDialScale.bpmAt(angle - 360f))
        }
        assertEquals(MIN_BPM, TempoDialScale.bpmAt(150f))
        assertEquals(130, TempoDialScale.bpmAt(-90f))
        assertEquals(MAX_BPM, TempoDialScale.bpmAt(30f))
        assertNull(TempoDialScale.bpmAt(90f))
        assertNull(TempoDialScale.bpmAt(Float.NaN))
    }

    @Test
    fun crossingThePositiveXAxisIsSmoothInBothDirections() {
        val drag = TempoDialScale.Drag(startAngle = -1f, startBpm = 197)
        assertEquals(199, drag.moveTo(2f))
        assertEquals(197, drag.moveTo(359f))
        assertEquals(195, drag.moveTo(-4f))
    }

    @Test
    fun theDeadZoneCannotWrapFromFastToSlowAndReversingRespondsImmediately() {
        val drag = TempoDialScale.Drag(startAngle = 30f, startBpm = MAX_BPM)
        assertEquals(MAX_BPM, drag.moveTo(105f))
        assertEquals(217, drag.moveTo(101f))
        assertEquals(160, drag.moveTo(25f))
        assertEquals(40, drag.moveTo(-135f))
        assertEquals(40, drag.moveTo(-145f))
        assertEquals(43, drag.moveTo(-141f))
    }
}
