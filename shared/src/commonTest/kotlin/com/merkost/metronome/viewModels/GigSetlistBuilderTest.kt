package com.merkost.metronome.viewModels

import com.merkost.metronome.gig.parseSetlistText
import com.merkost.metronome.screens.toDraft
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.practiceSets.DataStorePracticeSetRepository
import com.merkost.metronome.practiceSets.PracticeSessionController
import com.merkost.metronome.practiceSets.PracticeSessionRepository
import com.merkost.metronome.practiceSets.PracticeStarterRepository
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.presets.DataStorePracticePresetRepository
import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import com.merkost.metronome.presets.PracticePresetDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GigSetlistBuilderTest {
    @Test
    fun aPastedHeadingFillsOnlyAnEmptySetlistNameAndSavesThePreviewedSongs() = runTest {
        val parsed = parseSetlistText("Friday\n1. Route 66 - 120 BPM, 4/4\n2. Blue in Green 66 (3/4)")
        for (name in listOf("", "Saturday")) {
            val app = app()
            app.viewModel.beginCreate(songs = true)
            app.viewModel.setName(name)
            app.viewModel.addSongs(parsed.songs.map { it.toDraft() }, parsed.name)
            app.viewModel.save()
            testScheduler.advanceUntilIdle()
            val set = app.sets.sets.first().single()
            assertEquals(name.ifBlank { "Friday" }, set.name)
            val presets = app.presets.presets.first().associateBy { it.id }
            val songs = set.steps.map { presets.getValue(it.presetId) }
            assertEquals(listOf("Route 66", "Blue in Green"), songs.map { it.name })
            assertEquals(listOf(120, 66), songs.map { it.bpm })
            assertEquals(listOf(TimeSignature.FOUR_FOUR, TimeSignature.THREE_FOUR), songs.map { it.timeSignature })
        }
    }

    @Test
    fun songsAtTheSameTempoKeepTheirTitles() = runTest {
        val app = app()
        app.viewModel.beginCreate(songs = true)
        app.viewModel.setName("Friday")
        app.viewModel.saveSong(null, song("Midnight Train", 92), "Hi-hat")
        app.viewModel.saveSong(null, song("Blue in Green", 92), "")

        app.viewModel.save()
        testScheduler.advanceUntilIdle()

        val set = app.sets.sets.first().single()
        val presets = app.presets.presets.first().associateBy { it.id }
        assertEquals(listOf("Midnight Train", "Blue in Green"), set.steps.map { presets.getValue(it.presetId).name })
        assertEquals(listOf("Hi-hat", ""), set.steps.map { it.note })
    }

    @Test
    fun pastedSongsJoinTheSetlistInOrderAndStopAtTheLimit() = runTest {
        val app = app()
        app.viewModel.beginCreate(songs = true)
        app.viewModel.setName("Friday")
        app.viewModel.saveSong(null, song("Opener", 120), "")
        app.viewModel.addSongs((1..25).map { song("Song $it", 80 + it) })

        app.viewModel.save()
        testScheduler.advanceUntilIdle()

        val set = app.sets.sets.first().single()
        val presets = app.presets.presets.first().associateBy { it.id }
        val titles = set.steps.map { presets.getValue(it.presetId).name }
        assertEquals(com.merkost.metronome.practiceSets.PracticeSet.MAX_STEPS, titles.size)
        assertEquals(listOf("Opener", "Song 1", "Song 2"), titles.take(3))
        assertEquals("Song 19", titles.last())
    }

    @Test
    fun editingASongChangesItWithoutLeavingACopyBehind() = runTest {
        val app = app()
        app.viewModel.beginCreate(songs = true)
        app.viewModel.setName("Friday")
        app.viewModel.saveSong(null, song("Midnight Train", 92), "")
        app.viewModel.save()
        testScheduler.advanceUntilIdle()
        val set = app.sets.sets.first().single()

        app.viewModel.beginEdit(set.id, songs = true)
        app.viewModel.saveSong(set.steps.single().id, song("Midnight Express", 104), "Slower ending")
        app.viewModel.save()
        testScheduler.advanceUntilIdle()

        val preset = app.presets.presets.first().single()
        assertEquals("Midnight Express", preset.name)
        assertEquals(104, preset.bpm)
        assertEquals(preset.id, app.sets.sets.first().single().steps.single().presetId)
    }

    @Test
    fun editingASongSharedWithAnotherSetlistLeavesTheOtherAlone() = runTest {
        val app = app()
        listOf("Friday", "Saturday").forEach { name ->
            app.viewModel.beginCreate(songs = true)
            app.viewModel.setName(name)
            app.viewModel.saveSong(null, song("Midnight Train", 92), "")
            app.viewModel.save()
            testScheduler.advanceUntilIdle()
        }
        val (friday, saturday) = app.sets.sets.first()
        assertEquals(friday.steps.single().presetId, saturday.steps.single().presetId)

        app.viewModel.beginEdit(friday.id, songs = true)
        app.viewModel.saveSong(friday.steps.single().id, song("Midnight Train", 120), "")
        app.viewModel.save()
        testScheduler.advanceUntilIdle()

        val presets = app.presets.presets.first().associateBy { it.id }
        val tempos = app.sets.sets.first().map { presets.getValue(it.steps.single().presetId).bpm }
        assertEquals(listOf(120, 92), tempos)
    }

    private fun song(name: String, bpm: Int) = PracticePresetDraft(
        name, bpm, TimeSignature.FOUR_FOUR, Subdivision.QUARTER, TimeSignature.FOUR_FOUR.defaultBeats, true,
    )

    private class App(
        val viewModel: PracticeSetsViewModel,
        val sets: DataStorePracticeSetRepository,
        val presets: DataStorePracticePresetRepository,
    )

    private fun TestScope.app(): App {
        val data = InMemoryPreferencesDataStore()
        var id = 0
        val nextId = { "id-${id++}" }
        val presets = DataStorePracticePresetRepository(data, nextId) { 100L }
        val sets = DataStorePracticeSetRepository(data, nextId) { 100L }
        val sessions = object : PracticeSessionRepository {
            override val session = flowOf<ActivePracticeSession?>(null)
            override suspend fun save(session: ActivePracticeSession) = true
            override suspend fun clear() = true
        }
        val viewModel = PracticeSetsViewModel(
            repository = sets,
            presetRepository = presets,
            sessionController = PracticeSessionController(sessions, nextId) { 100L },
            nextStepId = nextId,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            starterRepository = PracticeStarterRepository(data, nextId) { 100L },
        )
        return App(viewModel, sets, presets)
    }
}
