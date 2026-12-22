package com.merkost.metronome.practiceSets

import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.PracticePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GigCueTest {
    private var now = 1_000L
    private val repository = Repository()
    private val controller = PracticeSessionController(repository, nextId = { "session" }, nowMillis = { now })

    private val session get() = controller.state.value.session!!

    private fun drain() = generateSequence { controller.commands.tryReceive().getOrNull() }.toList()

    private suspend fun open() {
        controller.start(set, presets, gig = true)
        drain()
    }

    private suspend fun play() {
        open()
        controller.resume()
        drain()
    }

    @Test
    fun choosingASetlistStaysSilent() = runTest {
        controller.start(set, presets, gig = true)

        assertEquals(PracticePlaybackIntent.Paused, session.playbackIntent)
        assertEquals<List<PracticeSessionCommand>>(listOf(PracticeSessionCommand.ApplyStep(0, false, "session")), drain())
        assertEquals(0L, session.setStartedAtEpochMillis)
    }

    @Test
    fun nextWhilePlayingOnlyCues() = runTest {
        play()

        controller.next(isPlaying = true)
        controller.next(isPlaying = true)

        assertEquals(2, session.cuedStepIndex)
        assertNull(session.pendingStepIndex)
        assertEquals(0, session.currentStepIndex)
        assertEquals(emptyList(), drain())

        controller.onBarCompleted("session", playbackMillis = 2_000L)

        assertEquals(0, session.currentStepIndex)
        assertEquals(2, session.cuedStepIndex)
    }

    @Test
    fun steppingBackToTheCurrentSongCancelsTheCue() = runTest {
        play()

        controller.next(isPlaying = true)
        controller.previous(isPlaying = true)

        assertNull(session.cuedStepIndex)
    }

    @Test
    fun cancellingAndPickingTheCurrentSongBothDropTheCue() = runTest {
        play()

        controller.next(isPlaying = true)
        controller.cancelCue()
        assertNull(session.cuedStepIndex)

        controller.select(2, isPlaying = true)
        assertEquals(2, session.cuedStepIndex)
        controller.select(0, isPlaying = true)
        assertNull(session.cuedStepIndex)
    }

    @Test
    fun goNowChangesOnTheNextBar() = runTest {
        play()
        controller.next(isPlaying = true)

        controller.goNow(isPlaying = true)

        assertEquals(1, session.pendingStepIndex)
        assertNull(session.cuedStepIndex)
        assertEquals<List<PracticeSessionCommand>>(listOf(PracticeSessionCommand.ApplyStep(1, true, "session")), drain())
        controller.onBarCompleted("session", playbackMillis = 2_000L)
        assertEquals(1, session.currentStepIndex)
    }

    @Test
    fun stoppingLandsOnTheCuedSong() = runTest {
        play()
        controller.select(2, isPlaying = true)

        controller.pause()

        assertEquals(2, session.pendingStepIndex)
        assertNull(session.cuedStepIndex)
        assertEquals<List<PracticeSessionCommand>>(listOf(PracticeSessionCommand.PausePlayback), drain())
    }

    @Test
    fun anInterruptionDiscardsTheCueAndPersistsTheCurrentSong() = runTest {
        play()
        controller.select(2, isPlaying = true)
        controller.pause(StopReason.Interruption)
        assertEquals(0, session.currentStepIndex)
        assertNull(session.cuedStepIndex)
        assertNull(session.pendingStepIndex)
        assertEquals(PracticePlaybackIntent.Paused, session.playbackIntent)
        assertEquals(session, repository.value.value)
        assertEquals<List<PracticeSessionCommand>>(listOf(PracticeSessionCommand.PausePlayback), drain())
    }

    @Test
    fun anInterruptionPreservesAConfirmedChange() = runTest {
        play()
        controller.next(isPlaying = true)
        controller.goNow(isPlaying = true)
        controller.pause(StopReason.Interruption)
        assertEquals(1, session.pendingStepIndex)
        assertNull(session.cuedStepIndex)
        assertEquals(PracticePlaybackIntent.Paused, session.playbackIntent)
    }

    @Test
    fun songsChangeAtOnceWhileStopped() = runTest {
        open()

        controller.next(isPlaying = false)

        assertEquals(1, session.pendingStepIndex)
        assertEquals<List<PracticeSessionCommand>>(listOf(PracticeSessionCommand.ApplyStep(1, false, "session")), drain())
    }

    @Test
    fun theSetClockStartsWithTheFirstStartAndSurvivesStops() = runTest {
        open()
        now = 5_000L
        controller.resume()
        now = 9_000L
        controller.pause()
        controller.resume()

        assertEquals(5_000L, session.setStartedAtEpochMillis)
        assertEquals(5_000L, PracticeSessionCodec.decode(PracticeSessionCodec.encode(session))!!.setStartedAtEpochMillis)
    }

    @Test
    fun aRecoveredSetContinuesWhereItStoppedOrStartsOver() = runTest {
        play()
        controller.next(isPlaying = false)
        controller.onStepApplied(1, "session")
        val saved = repository.value.value!!

        val later = PracticeSessionController(Repository(saved), nextId = { "other" }, nowMillis = { now })
        later.recover()
        assertTrue(later.state.value.isRecovered)
        assertEquals(saved.lastCheckpointAtEpochMillis, later.state.value.pausedAtEpochMillis)

        later.continueRecovered()
        assertFalse(later.state.value.isRecovered)
        assertEquals(1, later.state.value.session!!.currentStepIndex)
        assertEquals(1_000L, later.state.value.session!!.setStartedAtEpochMillis)

        later.restartSet()
        assertEquals(0, later.state.value.session!!.pendingStepIndex)
        assertEquals(0L, later.state.value.session!!.setStartedAtEpochMillis)
    }

    @Test
    fun continuingAnOldSetResetsItsClock() = runTest {
        play()
        val saved = repository.value.value!!
        now += 24 * 60 * 60 * 1_000L

        val later = PracticeSessionController(Repository(saved), nextId = { "other" }, nowMillis = { now })
        later.recover()
        later.continueRecovered()

        assertEquals(0L, later.state.value.session!!.setStartedAtEpochMillis)
    }

    private val presets = (0..2).map { index ->
        PracticePreset(
            "preset-$index", "Song $index", 0L, null, false, index, 90 + index,
            TimeSignature.FOUR_FOUR, Subdivision.QUARTER, listOf(Beat.HIGH, Beat.LOW, Beat.LOW, Beat.LOW), false,
        )
    }

    private val set = PracticeSet(
        "set", "Friday", 1L, 1L, null, null, 0,
        (0..2).map { PracticeSetStep("step-$it", "preset-$it", PracticeStepTarget.None) },
    )

    private class Repository(initial: ActivePracticeSession? = null) : PracticeSessionRepository {
        val value = MutableStateFlow(initial)
        override val session: Flow<ActivePracticeSession?> = value

        override suspend fun save(session: ActivePracticeSession): Boolean {
            value.value = session
            return true
        }

        override suspend fun clear(): Boolean {
            value.value = null
            return true
        }
    }
}
