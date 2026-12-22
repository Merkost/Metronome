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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PracticeSessionControllerTest {
    @Test
    fun targetReachedNeverStopsOrAdvances() = runTest {
        val controller = recoveredController(session(target = PracticeStepTarget.Bars(2)))

        controller.resume()
        assertEquals(PracticeSessionCommand.StartPlayback, controller.commands.receive())
        controller.onBarCompleted("session-1", 2_000L)
        controller.onBarCompleted("session-1", 4_000L)

        assertTrue(controller.state.value.session!!.targetReached)
        assertEquals(0, controller.state.value.session!!.currentStepIndex)
        assertTrue(controller.commands.tryReceive().isFailure)
    }

    @Test
    fun nextQueuesWhilePlayingAndResetsOnlyAfterAcknowledgement() = runTest {
        val controller = recoveredController(session(stepCount = 2))

        controller.next(isPlaying = true)

        assertEquals(1, controller.state.value.session!!.pendingStepIndex)
        assertEquals(
            PracticeSessionCommand.ApplyStep(1, atBarBoundary = true, "session-1"),
            controller.commands.receive(),
        )
        controller.onStepApplied(1, "session-1")
        assertEquals(1, controller.state.value.session!!.currentStepIndex)
        assertEquals(0L, controller.state.value.session!!.elapsedMillis)
        assertEquals(0, controller.state.value.session!!.completedBars)
    }

    @Test
    fun acknowledgementForAnotherRunCannotAdvanceTheCurrentSet() = runTest {
        val controller = recoveredController(session(stepCount = 2))
        controller.next(isPlaying = true)
        controller.onStepApplied(1, "old-run")
        assertEquals(0, controller.state.value.session?.currentStepIndex)
        assertEquals(1, controller.state.value.session?.pendingStepIndex)
    }

    @Test
    fun pausedNavigationAppliesImmediatelyAndIgnoresRepeatedPendingInput() = runTest {
        val controller = recoveredController(session(stepCount = 3))

        controller.next(isPlaying = false)
        controller.next(isPlaying = false)

        assertEquals(1, controller.state.value.session!!.pendingStepIndex)
        assertEquals(PracticeSessionCommand.ApplyStep(1, false, "session-1"), controller.commands.receive())
        assertTrue(controller.commands.tryReceive().isFailure)
        controller.onStepApplied(1, "session-1")
        controller.previous(isPlaying = false)
        assertEquals(PracticeSessionCommand.ApplyStep(0, false, "session-1"), controller.commands.receive())
    }

    @Test
    fun durationCountsOnlyWhilePlayingAndBarsOnlyAffectBarTargets() = runTest {
        val duration = recoveredController(session(target = PracticeStepTarget.Duration(1)))
        duration.onPlaybackTime(0L)
        duration.resume()
        duration.onPlaybackTime(30_000L)
        duration.pause()
        duration.onPlaybackTime(30_000L)
        duration.resume()
        assertEquals(30_000L, duration.state.value.session!!.elapsedMillis)
        assertFalse(duration.state.value.session!!.targetReached)
        duration.onPlaybackTime(60_000L)
        assertTrue(duration.state.value.session!!.targetReached)

        val bars = recoveredController(session(target = PracticeStepTarget.Bars(1)))
        bars.resume()
        bars.onPlaybackTime(100_000L)
        assertFalse(bars.state.value.session!!.targetReached)
        bars.onBarCompleted("session-1", 100_000L)
        assertTrue(bars.state.value.session!!.targetReached)
    }

    @Test
    fun startsFromResolvedSnapshotsAndRejectsMissingPreset() = runTest {
        val repository = FakeSessionRepository()
        val controller = PracticeSessionController(repository, nextId = { "session-1" }, nowMillis = { 100L })
        val practiceSet = practiceSet(stepCount = 2)

        assertEquals(
            PracticeSessionStartResult.MissingPreset("preset-1"),
            controller.start(practiceSet, listOf(preset(0))),
        )
        assertNull(controller.state.value.session)

        assertIs<PracticeSessionStartResult.Started>(
            controller.start(practiceSet, listOf(preset(0), preset(1))),
        )
        assertEquals(PracticeSessionCommand.ApplyStep(0, false, "session-1"), controller.commands.receive())
        assertEquals(PracticeSessionCommand.StartPlayback, controller.commands.receive())
        assertEquals(PracticePlaybackIntent.Running, controller.state.value.session!!.playbackIntent)
    }

    @Test
    fun gigStartsCarryNotesAndTheGigFlagIntoTheSession() = runTest {
        val controller = PracticeSessionController(FakeSessionRepository(), nextId = { "session-1" }, nowMillis = { 100L })
        val noted = practiceSet(stepCount = 2).let { set ->
            set.copy(steps = set.steps.mapIndexed { index, step -> step.copy(note = "Cue $index") })
        }

        assertIs<PracticeSessionStartResult.Started>(
            controller.start(noted, listOf(preset(0), preset(1)), gig = true),
        )

        val session = controller.state.value.session!!
        assertTrue(session.gig)
        assertEquals(listOf("Cue 0", "Cue 1"), session.steps.map { it.note })
    }

    @Test
    fun ordinaryStartsAreNotGigSessions() = runTest {
        val controller = PracticeSessionController(FakeSessionRepository(), nextId = { "session-1" }, nowMillis = { 100L })

        controller.start(practiceSet(stepCount = 1), listOf(preset(0)))

        assertFalse(controller.state.value.session!!.gig)
    }

    @Test
    fun pauseResumeRestartAndManualEditsAreExplicit() = runTest {
        val controller = recoveredController(session())

        controller.resume()
        assertEquals(PracticeSessionCommand.StartPlayback, controller.commands.receive())
        assertEquals(PracticePlaybackIntent.Running, controller.state.value.session!!.playbackIntent)
        controller.markCurrentStepEdited()
        assertTrue(controller.state.value.session!!.currentStepEdited)
        controller.restartCurrentStep(isPlaying = true)
        assertEquals(PracticeSessionCommand.ApplyStep(0, true, "session-1"), controller.commands.receive())
        controller.onStepApplied(0, "session-1")
        assertFalse(controller.state.value.session!!.currentStepEdited)
        controller.pause()
        assertEquals(PracticeSessionCommand.PausePlayback, controller.commands.receive())
        assertEquals(PracticePlaybackIntent.Paused, controller.state.value.session!!.playbackIntent)
    }

    @Test
    fun recoveryIsPausedAndFinishClearsDurableState() = runTest {
        val repository = FakeSessionRepository(session(playbackIntent = PracticePlaybackIntent.Running))
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })

        controller.recover()

        assertTrue(controller.state.value.isRecovered)
        assertEquals(PracticePlaybackIntent.Paused, controller.state.value.session!!.playbackIntent)
        controller.finish(PracticeSessionFinishReason.Completed)
        assertNull(controller.state.value.session)
        assertNull(repository.value.value)
        assertEquals(PracticeSessionCommand.PausePlayback, controller.commands.receive())
        assertEquals(
            PracticeSessionCommand.SessionFinished("set-1", PracticeSessionFinishReason.Completed),
            controller.commands.receive(),
        )
    }

    @Test
    fun persistenceFailureSurfacesWithoutDiscardingInMemoryProgress() = runTest {
        val repository = FakeSessionRepository(session()).apply { failSaves = true }
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })
        controller.recover()

        controller.markCurrentStepEdited()

        assertTrue(controller.state.value.session!!.currentStepEdited)
        assertTrue(controller.state.value.persistenceWarning)
    }

    @Test
    fun persistenceRetrySavesCurrentProgressAndClearsWarning() = runTest {
        val repository = FakeSessionRepository(session()).apply { failSaves = true }
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })
        controller.recover()
        controller.markCurrentStepEdited()

        repository.failSaves = false

        assertTrue(controller.retryPersistence())
        assertTrue(repository.value.value!!.currentStepEdited)
        assertFalse(controller.state.value.persistenceWarning)
    }

    @Test
    fun failedFinishRetryClearsTheSessionAndCompletesThePendingReplacement() = runTest {
        val repository = FakeSessionRepository(session()).apply { failClears = true }
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })
        controller.recover()

        controller.finish(PracticeSessionFinishReason.Replaced)

        assertEquals(PracticeSessionCommand.PausePlayback, controller.commands.receive())
        assertTrue(controller.state.value.persistenceWarning)
        assertNotNull(controller.state.value.session)
        repository.failClears = false

        assertTrue(controller.retryPersistence())
        assertNull(controller.state.value.session)
        assertFalse(controller.state.value.persistenceWarning)
        assertEquals(
            PracticeSessionCommand.SessionFinished("set-1", PracticeSessionFinishReason.Replaced),
            controller.commands.receive(),
        )
    }

    @Test
    fun cancelledFinishKeepsAPausedCheckpointAndDoesNotRetryTheReplacement() = runTest {
        val repository = FakeSessionRepository(session(stepCount = 2)).apply { failClears = true }
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })
        controller.recover()
        controller.resume()
        controller.setAutoAdvance(true)
        controller.onBarCompleted("session-1", 2_500L)
        controller.next(isPlaying = true)
        controller.finish(PracticeSessionFinishReason.Replaced)
        assertTrue(controller.state.value.finishFailed)
        controller.cancelFailedFinish()
        repository.failClears = false
        assertTrue(controller.retryPersistence())

        val paused = assertNotNull(repository.value.value)
        assertEquals(PracticePlaybackIntent.Paused, paused.playbackIntent)
        assertEquals(1, paused.completedBars)
        assertNull(paused.pendingStepIndex)
        assertFalse(controller.state.value.persistenceWarning)
        controller.resume()
        assertEquals(PracticePlaybackIntent.Running, controller.state.value.session?.playbackIntent)
        assertFalse(controller.state.value.autoAdvance)
        assertTrue(generateSequence { controller.commands.tryReceive().getOrNull() }.none { it is PracticeSessionCommand.SessionFinished })
    }

    @Test
    fun delayedCheckpointCannotRecreateAFinishedSetOrOverwriteItsReplacement() = runTest {
        val repository = FakeSessionRepository(session())
        val controller = PracticeSessionController(repository, nextId = { "session-new" }, nowMillis = { 100L })
        controller.recover()
        controller.resume()
        val first = controller.onBarCompleted("session-1", 1_500L)!!
        controller.finish(PracticeSessionFinishReason.Completed)
        controller.persist(first.session.id)
        assertNull(repository.value.value)

        controller.start(practiceSet(2), listOf(preset(0), preset(1)), playbackMillis = 1_500L)
        controller.persist(first.session.id)
        assertNull(controller.onBarCompleted(first.session.id, 9_000L))
        assertEquals("session-new", repository.value.value?.id)
        assertEquals(0, controller.state.value.session?.completedBars)
    }

    @Test
    fun failedDiscardRetryClearsRecoveryWithoutEmittingSessionFinished() = runTest {
        val repository = FakeSessionRepository(session()).apply { failClears = true }
        val controller = PracticeSessionController(repository, nextId = { "unused" }, nowMillis = { 100L })
        controller.recover()

        controller.discardRecovery()

        assertTrue(controller.state.value.persistenceWarning)
        assertNotNull(controller.state.value.session)
        repository.failClears = false

        assertTrue(controller.retryPersistence())
        assertNull(controller.state.value.session)
        assertFalse(controller.state.value.persistenceWarning)
        assertTrue(controller.commands.tryReceive().isFailure)
    }

    private suspend fun recoveredController(session: ActivePracticeSession): PracticeSessionController {
        val controller = PracticeSessionController(
            repository = FakeSessionRepository(session),
            nextId = { "session-new" },
            nowMillis = { 100L },
        )
        controller.recover()
        return controller
    }

    private fun session(
        stepCount: Int = 1,
        target: PracticeStepTarget = PracticeStepTarget.None,
        playbackIntent: PracticePlaybackIntent = PracticePlaybackIntent.Paused,
    ) = ActivePracticeSession(
        id = "session-1",
        sourceSetId = "set-1",
        setName = "Daily",
        steps = (0 until stepCount).map { index ->
            ResolvedPracticeStep("step-$index", preset(index), if (index == 0) target else PracticeStepTarget.None)
        },
        currentStepIndex = 0,
        pendingStepIndex = null,
        elapsedMillis = 0L,
        completedBars = 0,
        playbackIntent = playbackIntent,
        targetReached = false,
        currentStepEdited = false,
        startedAtEpochMillis = 10L,
        lastCheckpointAtEpochMillis = 10L,
    )

    private fun practiceSet(stepCount: Int) = PracticeSet(
        id = "set-1",
        name = "Daily",
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
        lastStartedAtEpochMillis = null,
        lastCompletedAtEpochMillis = null,
        sortPosition = 0,
        steps = (0 until stepCount).map { index ->
            PracticeSetStep("step-$index", "preset-$index", PracticeStepTarget.None)
        },
    )

    private fun preset(index: Int) = PracticePreset(
        id = "preset-$index",
        name = "Preset $index",
        createdAtEpochMillis = index.toLong(),
        lastUsedAtEpochMillis = null,
        isFavourite = false,
        sortPosition = index,
        bpm = 90 + index,
        timeSignature = TimeSignature.FOUR_FOUR,
        subdivision = Subdivision.QUARTER,
        beats = listOf(Beat.HIGH, Beat.LOW, Beat.LOW, Beat.MUTE),
        countInEnabled = false,
    )

    private class FakeSessionRepository(initial: ActivePracticeSession? = null) : PracticeSessionRepository {
        val value = MutableStateFlow(initial)
        var failSaves = false
        var failClears = false
        override val session: Flow<ActivePracticeSession?> = value

        override suspend fun save(session: ActivePracticeSession): Boolean {
            if (failSaves) return false
            value.value = session
            return true
        }

        override suspend fun clear(): Boolean {
            if (failClears) return false
            value.value = null
            return true
        }
    }
}
