package com.merkost.metronome.gig

import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GigSettingsStoreTest {
    @Test
    fun startsWithStageFriendlyDefaults() = runTest {
        val store = GigSettingsStore(InMemoryPreferencesDataStore())

        assertEquals(GigSettings(keepScreenAwake = true, showUpNext = true, showNotes = true, lockOnStart = false), store.settings.first())
    }

    @Test
    fun savesEachSettingIndependently() = runTest {
        val store = GigSettingsStore(InMemoryPreferencesDataStore())

        store.update { it.copy(keepScreenAwake = false) }
        store.update { it.copy(showUpNext = false) }
        store.update { it.copy(showNotes = false) }
        store.update { it.copy(lockOnStart = true) }

        assertEquals(GigSettings(false, false, false, true), store.settings.first())
    }

    @Test
    fun stageLookAndBehaviourSurviveAReload() = runTest {
        val data = InMemoryPreferencesDataStore()
        val chosen = GigSettings(
            showSetTime = false,
            focus = StageFocus.Song,
            beats = StageBeats.Numbers,
            flash = StageFlash.Beat,
            look = StageLook.Contrast,
            countIn = GigCountIn.Always,
        )

        GigSettingsStore(data).update { chosen }

        assertEquals(chosen, GigSettingsStore(data).settings.first())
    }

    @Test
    fun countInFollowsTheSongUnlessOverridden() {
        assertTrue(GigSettings().countsIn(true))
        assertFalse(GigSettings().countsIn(false))
        assertTrue(GigSettings(countIn = GigCountIn.Always).countsIn(false))
        assertFalse(GigSettings(countIn = GigCountIn.Never).countsIn(true))
    }
}
