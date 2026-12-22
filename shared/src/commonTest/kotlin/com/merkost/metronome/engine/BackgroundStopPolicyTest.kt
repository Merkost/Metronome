package com.merkost.metronome.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackgroundStopPolicyTest {
    @Test
    fun onlyLeavingOrdinaryPracticeWithBackgroundPlaybackOffStopsTheClick() {
        val flags = listOf(false, true)
        for (background in flags) for (interactive in flags) for (gig in flags) for (changing in flags) {
            val inputs = listOf(background, interactive, gig, changing)
            assertEquals(
                inputs == listOf(false, true, false, false),
                shouldStopWhenHidden(background, interactive, gig, changing),
                "background=$background interactive=$interactive gig=$gig changing=$changing",
            )
        }
    }

    @Test
    fun aLockedScreenKeepsTheClickPlaying() {
        assertFalse(shouldStopWhenHidden(backgroundPlay = false, screenInteractive = false))
    }

    @Test
    fun leavingTheAppStopsTheClickWhenBackgroundPlayIsOff() {
        assertTrue(shouldStopWhenHidden(backgroundPlay = false, screenInteractive = true))
    }

    @Test
    fun backgroundPlayNeverStops() {
        assertFalse(shouldStopWhenHidden(backgroundPlay = true, screenInteractive = true))
        assertFalse(shouldStopWhenHidden(backgroundPlay = true, screenInteractive = false))
    }
}
