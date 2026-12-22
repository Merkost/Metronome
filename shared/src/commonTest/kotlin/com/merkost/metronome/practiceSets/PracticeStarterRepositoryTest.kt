package com.merkost.metronome.practiceSets

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PracticeStarterRepositoryTest {
    private val presetsKey = stringPreferencesKey("PRACTICE_PRESETS")
    private val setsKey = stringPreferencesKey("PRACTICE_SETS")

    @Test
    fun savingASongProtectsUnknownRecordsAndRemapsCollidingIds() = runTest {
        val unreadable = PracticePresetCodec.encode(listOf(preset("song", 301)))
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(presetsKey to unreadable))
        val song = preset("song", 99)
        val draft = PracticeSetDraft("Friday", listOf(PracticeSetStep("step", song.id, PracticeStepTarget.None)))
        val saved = assertIs<PracticeStarterResult.Saved>(repository(store).save(draft, listOf(song), songs = true))
        val raw = store.data.first()[presetsKey]!!
        assertTrue(unreadable in raw.lines())
        val added = PracticePresetCodec.decode(raw).single()
        assertTrue(added.id != "song")
        assertEquals(added.id, saved.practiceSet.steps.single().presetId)
    }

    @Test
    fun previewDoesNotWriteAndSaveCommitsPresetReferencesTogether() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repository = repository(store)
        val draft = repository.draft(emptyList())

        assertTrue(store.data.first().asMap().isEmpty())
        assertEquals(listOf(60, 72, 84), draft.pendingPresets.map { it.bpm })
        assertEquals(Subdivision.EIGHTH, draft.pendingPresets[1].subdivision)
        assertTrue(draft.steps.all { it.target == PracticeStepTarget.Duration(2) })

        val saved = assertIs<PracticeStarterResult.Saved>(repository.save(PracticeSetDraft(draft.name, draft.steps), draft.pendingPresets))
        val snapshot = store.data.first()
        val presets = PracticePresetCodec.decode(snapshot[presetsKey])
        val sets = PracticeSetCodec.decode(snapshot[setsKey])
        assertEquals(3, presets.size)
        assertEquals(saved.practiceSet, sets.single())
        assertEquals(presets.map { it.id }, sets.single().steps.map { it.presetId })
    }

    @Test
    fun draftUsesTheSuppliedNamesAndDefaultsToEnglish() {
        val repository = repository(InMemoryPreferencesDataStore())
        val english = repository.draft(emptyList())
        assertEquals("A steady warm-up", english.name)
        assertEquals(listOf("Easy start", "Build the pulse", "Find your flow"), english.pendingPresets.map { it.name })
        val custom = repository.draft(emptyList(), StarterNames(listOf("Eins", "Zwei", "Drei"), "Ein ruhiges Aufwärmen"))
        assertEquals("Ein ruhiges Aufwärmen", custom.name)
        assertEquals(listOf("Eins", "Zwei", "Drei"), custom.pendingPresets.map { it.name })
    }

    @Test
    fun presetLimitFailureLeavesBothCollectionsUntouched() = runTest {
        val existing = List(PracticePreset.MAX_PRESETS) { preset("existing-$it", 100) }
        val encoded = PracticePresetCodec.encode(existing)
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(presetsKey to encoded))
        val repository = repository(store)
        val draft = repository.draft(existing)

        assertEquals(PracticeStarterResult.PresetLimitReached, repository.save(PracticeSetDraft(draft.name, draft.steps), draft.pendingPresets))
        assertEquals(encoded, store.data.first()[presetsKey])
        assertTrue(PracticeSetCodec.decode(store.data.first()[setsKey]).isEmpty())
    }

    @Test
    fun setLimitFailureDoesNotAddStarterPresets() = runTest {
        val sets = List(PracticeSet.MAX_SETS) { index ->
            PracticeSet("set-$index", "Set $index", 1L, 1L, null, null, index, listOf(PracticeSetStep("step-$index", "preset", PracticeStepTarget.None)))
        }
        val encoded = PracticeSetCodec.encode(sets)
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(setsKey to encoded))
        val repository = repository(store)
        val draft = repository.draft(emptyList())

        assertEquals(PracticeStarterResult.SetLimitReached, repository.save(PracticeSetDraft(draft.name, draft.steps), draft.pendingPresets))
        assertEquals(encoded, store.data.first()[setsKey])
        assertTrue(PracticePresetCodec.decode(store.data.first()[presetsKey]).isEmpty())
    }

    @Test
    fun storageFailureAddsNeitherPresetsNorSet() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repository = repository(store)
        val draft = repository.draft(emptyList())
        store.failUpdates = true

        assertEquals(PracticeStarterResult.StorageFailure, repository.save(PracticeSetDraft(draft.name, draft.steps), draft.pendingPresets))
        store.failUpdates = false
        assertTrue(store.data.first().asMap().isEmpty())
    }

    @Test
    fun editedDraftReusesUserSetupAndDoesNotSaveRemovedStarterSteps() = runTest {
        val existing = preset("my-easy-tempo", 60)
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(presetsKey to PracticePresetCodec.encode(listOf(existing))))
        val repository = repository(store)
        val draft = repository.draft(listOf(existing))
        val edited = PracticeSetDraft("My warm-up", draft.steps.take(2).map { it.copy(target = PracticeStepTarget.Duration(3)) })

        assertEquals(2, draft.pendingPresets.size)
        val result = assertIs<PracticeStarterResult.Saved>(repository.save(edited, draft.pendingPresets))
        val presets = PracticePresetCodec.decode(store.data.first()[presetsKey])
        assertEquals(existing, presets.first())
        assertEquals(listOf(60, 72), presets.map { it.bpm })
        assertEquals("My warm-up", result.practiceSet.name)
        assertTrue(result.practiceSet.steps.all { it.target == PracticeStepTarget.Duration(3) })
    }

    @Test
    fun matchingUsesTheEntireSetupAndCollapsesIdenticalNewSteps() = runTest {
        val original = preset("basic", 112)
        val accented = original.copy(id = "one", beats = listOf(Beat.HIGH, Beat.HIGH, Beat.MUTE, Beat.LOW))
        val withCount = accented.copy(id = "two", countInEnabled = true)
        val odd = original.copy(id = "three", timeSignature = TimeSignature.SEVEN_EIGHT, beats = TimeSignature.SEVEN_EIGHT.defaultBeats)
        val pending = listOf(accented, withCount, odd, accented.copy(id = "four", name = "Another name"), original.copy(id = "five"))
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(presetsKey to PracticePresetCodec.encode(listOf(original))))
        val draft = PracticeSetDraft("Meter changes", pending.map { PracticeSetStep("step-${it.id}", it.id, PracticeStepTarget.None) })
        val saved = assertIs<PracticeStarterResult.Saved>(repository(store).save(draft, pending))
        val all = PracticePresetCodec.decode(store.data.first()[presetsKey])
        assertEquals(4, all.size)
        assertEquals(listOf("one", "two", "three", "one", "basic"), saved.practiceSet.steps.map { it.presetId })
        assertEquals(original, all.first())
        assertEquals(accented.beats, all[1].beats)
        assertTrue(all[2].countInEnabled)
        assertEquals(odd.timeSignature, all[3].timeSignature)
    }

    @Test
    fun editingASavedSetPreservesHistoryAndRejectsStaleOrMissingSourcesAtomically() = runTest {
        val first = preset("original", 60)
        val set = PracticeSet("saved", "Scales", 1, 2, 3, 4, 0, listOf(PracticeSetStep("s", first.id, PracticeStepTarget.None)))
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(
            setsKey to PracticeSetCodec.encode(listOf(set)),
            presetsKey to PracticePresetCodec.encode(listOf(first)),
        ))
        val repository = repository(store)
        val second = preset("second", 110)
        val edit = PracticeSetDraft("Changed", set.steps + PracticeSetStep("s2", second.id, PracticeStepTarget.Bars(4)))
        val before = store.data.first()
        assertEquals(PracticeStarterResult.Conflict, repository.save(edit, listOf(second), set.id, 1L))
        assertEquals(PracticeStarterResult.Conflict, repository.save(edit, listOf(second), "gone", 2L))
        assertEquals(before, store.data.first())
        val result = assertIs<PracticeStarterResult.Saved>(repository.save(edit, listOf(second), set.id, 2L))
        assertEquals(set.copy(name = edit.name, updatedAtEpochMillis = 100, steps = edit.steps), result.practiceSet)
        assertEquals(listOf(result.practiceSet), PracticeSetCodec.decode(store.data.first()[setsKey]))
        assertEquals(listOf(60, 110), PracticePresetCodec.decode(store.data.first()[presetsKey]).map { it.bpm })
    }

    private fun repository(store: InMemoryPreferencesDataStore): PracticeStarterRepository {
        var id = 0
        return PracticeStarterRepository(store, { "starter-${id++}" }, { 100L })
    }

    private fun preset(id: String, bpm: Int) = PracticePreset(
        id = id,
        name = "My setup $id",
        createdAtEpochMillis = 1L,
        lastUsedAtEpochMillis = null,
        isFavourite = true,
        sortPosition = 0,
        bpm = bpm,
        timeSignature = TimeSignature.FOUR_FOUR,
        subdivision = Subdivision.QUARTER,
        beats = TimeSignature.FOUR_FOUR.defaultBeats,
        countInEnabled = false,
    )
}
