package com.merkost.metronome.engine

import androidx.lifecycle.viewModelScope
import com.merkost.metronome.model.AppDatastoreImpl
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.GapTrainerConfig
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.platform.AppVersionInfo
import com.merkost.metronome.platform.AppVersionProvider
import com.merkost.metronome.platform.AudioFocusController
import com.merkost.metronome.platform.AudioFocusEvent
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.practiceSets.DataStorePracticeSessionRepository
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSessionController
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.DataStorePracticePresetRepository
import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.review.InAppReviewRequester
import com.merkost.metronome.review.ReviewPromptCoordinator
import com.merkost.metronome.review.ReviewPromptRecord
import com.merkost.metronome.review.ReviewPromptStore
import com.merkost.metronome.viewModels.MetronomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class MetronomePulseIntegrationTest {
    private fun TestScope.cueSecondSong(model: MetronomeViewModel) {
        model.startPracticeSet(routine(PracticeStepTarget.None, PracticeStepTarget.None), gig = true)
        runCurrent()
        model.onPlayPauseClicked(false)
        runCurrent()
        model.nextPracticeStep()
        runCurrent()
        assertEquals(1, model.practiceSessionState.value.session?.cuedStepIndex)
    }

    @Test
    fun aShortInterruptionDuringAGigDropsTheCueAndWaitsForThePlayer() = runTest {
        fixture { state ->
            val model = state.viewModel
            cueSecondSong(model)
            val abandonedBefore = state.focus.abandoned
            state.focus.fire(AudioFocusEvent.LOSS_TRANSIENT)
            runCurrent()
            assertEquals(false, model.metronomeState.value.playing)
            assertEquals(0, model.practiceSessionState.value.session?.currentStepIndex)
            assertNull(model.practiceSessionState.value.session?.cuedStepIndex)
            assertEquals(120, model.metronomeState.value.rhythm)
            assertEquals(abandonedBefore + 1, state.focus.abandoned)
            step(state, 1_000)
            state.focus.fire(AudioFocusEvent.GAIN)
            runCurrent()
            assertEquals(false, model.metronomeState.value.playing)
            model.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(true, model.metronomeState.value.playing)
            assertEquals(120, model.metronomeState.value.rhythm)
        }
    }

    @Test
    fun anAudioFailureDropsTheCueWithoutChangingTheSong() = runTest {
        fixture { state ->
            val model = state.viewModel
            cueSecondSong(model)
            state.player.failureFlow.tryEmit(IllegalStateException("Audio unavailable"))
            runCurrent()
            assertTrue(model.audioUnavailable.value)
            assertEquals(false, model.metronomeState.value.playing)
            assertNull(model.practiceSessionState.value.session?.cuedStepIndex)
            assertEquals(0, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(120, model.metronomeState.value.rhythm)
        }
    }

    @Test
    fun losingFocusAfterGoNowKeepsTheConfirmedChangeButStaysSilent() = runTest {
        fixture { state ->
            val model = state.viewModel
            cueSecondSong(model)
            model.goToCuedStep()
            runCurrent()
            state.focus.fire(AudioFocusEvent.LOSS)
            runCurrent()
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(150, model.metronomeState.value.rhythm)
            assertEquals(false, model.metronomeState.value.playing)
        }
    }

    @Test
    fun aPlayerStopLandsOnTheCuedSongInSilence() = runTest {
        fixture { state ->
            val model = state.viewModel
            cueSecondSong(model)
            model.onStopClicked()
            runCurrent()
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(150, model.metronomeState.value.rhythm)
            assertEquals(false, model.metronomeState.value.playing)
        }
    }

    @Test
    fun anExplicitStopWhileInterruptedCancelsTheAutomaticResume() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val abandonedBefore = state.focus.abandoned
            state.focus.fire(AudioFocusEvent.LOSS_TRANSIENT)
            runCurrent()
            state.viewModel.onStopClicked()
            runCurrent()
            assertEquals(abandonedBefore + 1, state.focus.abandoned)
            state.focus.fire(AudioFocusEvent.GAIN)
            runCurrent()
            assertEquals(false, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun aDeniedGigStartLeavesTheSongSilentUntilThePlayerRetries() = runTest {
        fixture { state ->
            val model = state.viewModel
            model.startPracticeSet(routine(PracticeStepTarget.None, PracticeStepTarget.None), gig = true)
            runCurrent()
            state.focus.granted = false
            model.onPlayPauseClicked(false)
            runCurrent()
            state.focus.granted = true
            state.focus.fire(AudioFocusEvent.GAIN)
            runCurrent()
            assertEquals(false, model.metronomeState.value.playing)
            assertEquals(PracticePlaybackIntent.Paused, model.practiceSessionState.value.session?.playbackIntent)
            assertTrue(state.player.beats.isEmpty())
            model.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, state.player.beats.size)
        }
    }

    @Test
    fun automaticStepsChangeMeterOnTheFirstDownbeatAndPauseAtTheLastGoal() = runTest {
        fixture(warmUpLead = 200.milliseconds) { state ->
            val model = state.viewModel
            model.startPracticeSet(routine(PracticeStepTarget.Bars(8), PracticeStepTarget.Bars(1), PracticeStepTarget.Bars(1)))
            runCurrent()
            assertEquals(false, model.practiceSessionState.value.autoAdvance)
            model.setAutoAdvance(true)
            step(state, 200)
            repeat(31) { step(state, 500) }
            assertEquals(32, state.player.beats.size)
            assertEquals(120, model.metronomeState.value.rhythm)
            assertEquals(7, model.practiceSessionState.value.session?.completedBars)
            step(state, 500)
            assertEquals(33, state.player.beats.size)
            assertEquals(Beat.LOW, state.player.beats.last())
            assertEquals(150, model.metronomeState.value.rhythm)
            assertEquals(TimeSignature.THREE_FOUR, model.metronomeState.value.timeSignature)
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(0L, model.practiceSessionState.value.session?.elapsedMillis)
            repeat(3) { step(state, 400) }
            assertEquals(36, state.player.beats.size)
            assertEquals(100, model.metronomeState.value.rhythm)
            assertEquals(Beat.HIGH, state.player.beats.last())
            repeat(4) { step(state, 600) }
            assertEquals(39, state.player.beats.size)
            assertEquals(false, model.metronomeState.value.playing)
            val last = requireNotNull(model.practiceSessionState.value.session)
            assertEquals(2, last.currentStepIndex)
            assertEquals(1, last.completedBars)
            assertTrue(last.targetReached)
            assertEquals(PracticePlaybackIntent.Paused, last.playbackIntent)
            assertEquals(false, model.practiceSessionState.value.autoAdvance)
            step(state, 2_000)
            assertEquals(39, state.player.beats.size)
        }
    }

    @Test
    fun aTimedGoalUsesTheFirstBoundaryAtExpiryAndAnOpenStepWaits() = runTest {
        fixture { state ->
            val model = state.viewModel
            model.startPracticeSet(routine(PracticeStepTarget.Duration(1), PracticeStepTarget.None, PracticeStepTarget.Bars(2)))
            runCurrent()
            model.setAutoAdvance(true)
            repeat(119) { step(state, 500) }
            assertEquals(0, model.practiceSessionState.value.session?.currentStepIndex)
            step(state, 500)
            assertEquals(121, state.player.beats.size)
            assertEquals(Beat.LOW, state.player.beats.last())
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(0L, model.practiceSessionState.value.session?.elapsedMillis)
            repeat(9) { step(state, 400) }
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(3, model.practiceSessionState.value.session?.completedBars)
            model.nextPracticeStep()
            runCurrent()
            repeat(3) { step(state, 400) }
            assertEquals(2, model.practiceSessionState.value.session?.currentStepIndex)
            assertEquals(100, model.metronomeState.value.rhythm)
        }
    }

    private fun routine(vararg targets: PracticeStepTarget) = PracticeSet(
        "routine", "Scale", 0L, 0L, null, null, 0,
        targets.mapIndexed { index, target -> PracticeSetStep("step-$index", "pulse-$index", target) },
    )

    @Test
    fun stopAtBarEndDoesNotStartAnotherBarWhenTimeRunsOutAfterBeatFour() = runTest {
        fixture(warmUpLead = 200.milliseconds) { state ->
            state.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            assertTrue(state.viewModel.stopWhenTimerEnds.value)
            state.viewModel.startPracticeTimer(1)
            runCurrent()
            step(state, 200)
            repeat(119) { step(state, 500) }
            assertEquals(120, state.player.beats.size)
            step(state, 300)
            assertEquals(0L, state.viewModel.practiceTimerRemaining.value)
            step(state, 200)
            repeat(3) { step(state, 500) }
            assertEquals(120, state.player.beats.size)
            assertEquals(false, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun aWarmTimerEndsOnTheDownbeatWithoutOneMoreSubmission() = runTest {
        fixture { state ->
            state.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            state.viewModel.startPracticeTimer(1)
            runCurrent()
            repeat(120) { step(state, 500) }
            assertEquals(120, state.player.beats.size)
            assertEquals(false, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun fullyRightPanSilencesTheLeftChannelWithoutAScreenCollectingStereo() = runTest {
        fixture(pan = 5) { state ->
            assertEquals(5, state.viewModel.stereoPan.value)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(0f, state.player.lefts.single())
        }
    }

    @Test
    fun panFollowsLiveChangesAcrossTheCountInAndFirstBeat() = runTest {
        fixture(pan = -5, countIn = true) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            state.store.saveStereo(0)
            runCurrent()
            step(state, 500)
            state.store.saveStereo(5)
            runCurrent()
            repeat(3) { step(state, 500) }
            assertEquals(listOf(1f, 1f, 0f, 0f, 0f), state.player.lefts)
            assertEquals(listOf(0f, 1f, 1f, 1f, 1f), state.player.rights)
        }
    }

    @Test
    fun aTimerEndingInASilentBarStopsBeforeTheNextSubdivision() = runTest {
        fixture { state ->
            state.viewModel.onSubdivisionChanged(Subdivision.SIXTEENTH)
            state.viewModel.onStopWhenTimerEndsChanged(true)
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            state.viewModel.startPracticeTimer(1)
            runCurrent()
            repeat(480) { step(state, 125) }
            assertEquals(15 * 4 * 4, state.player.beats.size)
            assertEquals(false, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun finalCountInWordRemainsUntilTheFirstPlayingBeat() = runTest {
        fixture(countIn = true) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val counts = mutableListOf(state.viewModel.countInRemaining.value)
            repeat(3) {
                step(state, 500)
                counts += state.viewModel.countInRemaining.value
            }
            assertEquals(listOf(4, 3, 2, 1), counts)
            step(state, 499)
            assertEquals(1, state.viewModel.countInRemaining.value)
            step(state, 1)
            assertEquals(0, state.viewModel.countInRemaining.value)
            assertEquals(0, state.viewModel.index.value)
        }
    }

    @Test
    fun deferredAudioSubmissionStartsAtCentreAndOlderCallbacksCannotRewindIt() = runTest {
        fixture(deferred = true) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertNull(state.viewModel.beatClock.value.pulse)
            assertEquals(1, state.player.pending.size)
            step(state, 500)
            assertEquals(2, state.player.pending.size)
            state.player.submit(1)
            val latest = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(1L, latest.ordinal)
            assertEquals(Duration.ZERO, latest.startedAt.elapsedNow())
            assertEquals(0f, latest.pendulumDisplacement())
            step(state, 100)
            state.player.submit(0)
            assertEquals(latest, state.viewModel.beatClock.value.pulse)
        }
    }

    @Test
    fun cancellationDuringTimestampCaptureCannotRestoreAPreviousPlaybackSession() = runTest {
        fixture(deferred = true) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val oldGeneration = state.viewModel.beatClock.value.generation
            state.source.beforeMark = {
                state.engine.stop()
                state.engine.start()
            }
            state.player.submit(0)
            assertNull(state.viewModel.beatClock.value.pulse, "A callback that passed its active check before cancellation must still be fenced at publication")
            runCurrent()
            assertTrue(state.viewModel.beatClock.value.generation > oldGeneration)
            state.player.submit(1)
            val current = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(0L, current.ordinal)
            assertEquals(0f, current.pendulumDisplacement())
        }
    }

    @Test
    fun countInFlowsIntoOddBarsWithoutResettingTheSwingDirection() = runTest {
        fixture(countIn = true) { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val ordinals = mutableListOf<Long>()
            repeat(7) { index ->
                if (index > 0) step(state, 500)
                val pulse = assertNotNull(state.viewModel.beatClock.value.pulse)
                ordinals += pulse.ordinal
                assertEquals(0f, pulse.pendulumDisplacement())
            }
            assertEquals(listOf(0L, 1L, 2L, 3L, 4L, 5L, 6L), ordinals)
            assertEquals(listOf(Beat.HIGH, Beat.HIGH, Beat.HIGH, Beat.HIGH, Beat.LOW, Beat.LOW, Beat.HIGH), state.player.beats)
            assertEquals(0, state.viewModel.index.value)
            state.viewModel.onStopClicked()
            runCurrent()
            assertNull(state.viewModel.beatClock.value.pulse)
        }
    }

    @Test
    fun silentGapBarsRetainScheduledPhaseAndSubdivisionsDoNotRetargetTheMainSwing() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            runCurrent()
            step(state, 500)
            step(state, 500)
            val silence = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(2L, silence.ordinal)
            assertEquals(2, state.player.beats.size)
            assertEquals(0f, silence.pendulumDisplacement())
            step(state, 250)
            assertEquals(1f, silence.pendulumDisplacement(), 0.00001f)
            step(state, 250)
            step(state, 500)
            assertEquals(4L, assertNotNull(state.viewModel.beatClock.value.pulse).ordinal)
            assertEquals(3, state.player.beats.size)
            state.viewModel.stopGapTrainer()
            state.viewModel.onSubdivisionChanged(Subdivision.EIGHTH)
            runCurrent()
            step(state, 500)
            val primary = assertNotNull(state.viewModel.beatClock.value.pulse)
            val submitted = state.player.beats.size
            step(state, 250)
            assertEquals(submitted + 1, state.player.beats.size)
            assertEquals(primary, state.viewModel.beatClock.value.pulse)
        }
    }

    @Test
    fun stalePrimariesAreSkippedAndTheNextSubmittedClickHasFreshCentreTiming() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, state.player.beats.size)
            state.source.time += 1000.milliseconds
            advanceTimeBy(500)
            runCurrent()
            assertEquals(2, state.player.beats.size)
            assertEquals(Beat.LOW, state.player.beats.last())
            val pulse = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(2L, pulse.ordinal)
            assertEquals(Duration.ZERO, pulse.startedAt.elapsedNow())
            assertEquals(0f, pulse.pendulumDisplacement())
        }
    }

    @Test
    fun hapticsFollowTheClick() = runTest {
        fixture(haptics = true) { state ->
            var beatsWhenHapticFired = -1
            state.haptic.onBeat = {
                if (beatsWhenHapticFired < 0) beatsWhenHapticFired = state.player.beats.size
            }
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, beatsWhenHapticFired)
        }
    }

    @Test
    fun pauseResumeAndMeterRestartFencePreviouslyQueuedSubmissions() = runTest {
        fixture(deferred = true) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            state.viewModel.onStopClicked()
            runCurrent()
            assertNull(state.viewModel.beatClock.value.pulse)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            state.player.submit(0)
            assertNull(state.viewModel.beatClock.value.pulse)
            state.player.submit(1)
            assertEquals(0L, assertNotNull(state.viewModel.beatClock.value.pulse).ordinal)
            val beforeMeter = state.viewModel.beatClock.value.generation
            step(state, 500)
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            runCurrent()
            assertTrue(state.viewModel.beatClock.value.generation > beforeMeter)
            assertNull(state.viewModel.beatClock.value.pulse)
            step(state, 500)
            state.player.submit(2)
            assertNull(state.viewModel.beatClock.value.pulse)
            state.player.submit(3)
            assertEquals(2L, assertNotNull(state.viewModel.beatClock.value.pulse).ordinal)
        }
    }

    @Test
    fun aLiveTempoChangeUsesTheNextBeatsExactCadenceWithoutRetargetingThisBeat() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val first = assertNotNull(state.viewModel.beatClock.value.pulse)
            step(state, 250)
            state.viewModel.onSliderValueChanged(60f)
            runCurrent()
            assertEquals(first, state.viewModel.beatClock.value.pulse)
            step(state, 250)
            val slower = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(1L, slower.ordinal)
            assertEquals(1000.milliseconds, slower.interval)
            assertEquals(0f, slower.pendulumDisplacement())
            step(state, 500)
            assertEquals(slower, state.viewModel.beatClock.value.pulse)
            assertEquals(-1f, slower.pendulumDisplacement(), 0.00001f)
            step(state, 500)
            assertEquals(2L, assertNotNull(state.viewModel.beatClock.value.pulse).ordinal)
            assertEquals(3, state.player.beats.size)
        }
    }

    @Test
    fun mutedPrimaryBeatsKeepThePendulumClockWithoutSubmittingSound() = runTest {
        fixture { state ->
            state.viewModel.onBallClicked(0, Beat.HIGH)
            state.viewModel.onBallClicked(0, Beat.LOW)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertTrue(state.player.beats.isEmpty())
            val silent = assertNotNull(state.viewModel.beatClock.value.pulse)
            assertEquals(0L, silent.ordinal)
            step(state, 250)
            assertEquals(1f, silent.pendulumDisplacement(), 0.00001f)
            step(state, 250)
            assertEquals(listOf(Beat.LOW), state.player.beats)
            assertEquals(1L, assertNotNull(state.viewModel.beatClock.value.pulse).ordinal)
        }
    }

    @Test
    fun mutedGapBarsKeepTheOutputAwakeOnEveryScheduledBeat() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            runCurrent()
            val atStart = state.player.keepAlives
            step(state, 500)
            assertEquals(atStart, state.player.keepAlives)
            step(state, 500)
            assertEquals(atStart + 1, state.player.keepAlives)
            step(state, 500)
            assertEquals(atStart + 2, state.player.keepAlives)
            step(state, 500)
            assertEquals(atStart + 2, state.player.keepAlives)
            assertEquals(listOf(Beat.HIGH, Beat.LOW, Beat.HIGH), state.player.beats)
        }
    }

    @Test
    fun theFirstClickWaitsForTheWarmUpLeadAndTheSecondFollowsOneFullInterval() = runTest {
        fixture(warmUpLead = 200.milliseconds) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, state.player.keepAlives)
            assertTrue(state.player.beats.isEmpty())
            step(state, 199)
            assertTrue(state.player.beats.isEmpty())
            step(state, 1)
            assertEquals(listOf(Beat.HIGH), state.player.beats)
            step(state, 499)
            assertEquals(listOf(Beat.HIGH), state.player.beats)
            step(state, 1)
            assertEquals(listOf(Beat.HIGH, Beat.LOW), state.player.beats)
        }
    }

    @Test
    fun aMeterRestartDoesNotRepeatTheWarmUpLead() = runTest {
        fixture(warmUpLead = 200.milliseconds) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 200)
            step(state, 500)
            assertEquals(2, state.player.beats.size)
            val keepAlivesAtStart = state.player.keepAlives
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            runCurrent()
            step(state, 500)
            assertEquals(3, state.player.beats.size)
            assertEquals(keepAlivesAtStart, state.player.keepAlives)
        }
    }

    @Test
    fun aMeterChangeRightAfterABeatWaitsForTheNextBeatInsteadOfStackingOnTheLastOne() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 500)
            assertEquals(2, state.player.beats.size)
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            runCurrent()
            assertEquals(2, state.player.beats.size)
            step(state, 499)
            assertEquals(2, state.player.beats.size)
            step(state, 1)
            assertEquals(3, state.player.beats.size)
            assertEquals(Beat.HIGH, state.player.beats.last())
        }
    }

    @Test
    fun aMeterChangeInTheMiddleOfABeatStaysOnTheBeatGrid() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 700)
            assertEquals(2, state.player.beats.size)
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            runCurrent()
            assertEquals(2, state.player.beats.size)
            step(state, 299)
            assertEquals(2, state.player.beats.size)
            step(state, 1)
            assertEquals(3, state.player.beats.size)
            step(state, 499)
            assertEquals(3, state.player.beats.size)
            step(state, 1)
            assertEquals(4, state.player.beats.size)
        }
    }

    @Test
    fun stoppingDuringTheWarmUpLeadPlaysNothing() = runTest {
        fixture(warmUpLead = 200.milliseconds) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 100)
            state.viewModel.onStopClicked()
            runCurrent()
            step(state, 500)
            assertTrue(state.player.beats.isEmpty())
        }
    }

    @Test
    fun countInStartsAfterTheWarmUpLead() = runTest {
        fixture(countIn = true, warmUpLead = 200.milliseconds) { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 199)
            assertTrue(state.player.beats.isEmpty())
            step(state, 1)
            assertEquals(listOf(Beat.HIGH), state.player.beats)
            step(state, 500)
            assertEquals(listOf(Beat.HIGH, Beat.HIGH), state.player.beats)
        }
    }

    @Test
    fun hapticsFireWithThePrimaryClickEvenWhenSubdivisionsFollow() = runTest {
        fixture(haptics = true) { state ->
            var fired = 0
            state.haptic.onBeat = { fired++ }
            state.viewModel.onSubdivisionChanged(Subdivision.EIGHTH)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, fired)
            assertEquals(1, state.player.beats.size)
        }
    }

    @Test
    fun theBarNumberAdvancesAtTheDownbeatAndNotAtTheLastBeat() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(0, state.viewModel.currentBar.value)
            step(state, 500)
            assertEquals(0, state.viewModel.currentBar.value)
            step(state, 500)
            assertEquals(1, state.viewModel.currentBar.value)
        }
    }

    @Test
    fun aGapTrainerStartedMidBarKeepsThatBarAudibleAndStartsTheCycleOnTheNextBar() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            runCurrent()
            assertEquals(1, state.player.beats.size)
            step(state, 500)
            assertEquals(2, state.player.beats.size)
            step(state, 500)
            assertEquals(3, state.player.beats.size)
            step(state, 500)
            assertEquals(4, state.player.beats.size)
            step(state, 500)
            assertEquals(4, state.player.beats.size)
            step(state, 500)
            assertEquals(4, state.player.beats.size)
            step(state, 500)
            assertEquals(5, state.player.beats.size)
        }
    }

    @Test
    fun aLiveGapEditDuringAMuteKeepsThatBarMutedAndRebasesOnTheNextBar() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            runCurrent()
            step(state, 500)
            step(state, 500)
            assertEquals(2, state.player.beats.size)
            step(state, 100)
            state.viewModel.updateGapTrainer(GapTrainerConfig(1, 3))
            step(state, 400)
            assertEquals(2, state.player.beats.size)
            step(state, 500)
            assertEquals(3, state.player.beats.size)
            step(state, 500)
            assertEquals(4, state.player.beats.size)
            repeat(6) { step(state, 500) }
            assertEquals(4, state.player.beats.size)
            step(state, 500)
            assertEquals(5, state.player.beats.size)
        }
    }

    @Test
    fun aGapTrainerStartedWhilePausedStartsTheCycleAtBarZero() = runTest {
        fixture { state ->
            state.viewModel.startGapTrainer(GapTrainerConfig(2, 1))
            assertEquals(0, state.viewModel.gapTrainerStartBar.value)
            runCurrent()
            assertEquals(1, state.player.beats.size)
        }
    }

    @Test
    fun slowTemposKeepTheOutputAwakeHalfwayThroughLongBeatGaps() = runTest {
        fixture { state ->
            state.viewModel.onSliderValueChanged(40f)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val atStart = state.player.keepAlives
            step(state, 749)
            assertEquals(atStart, state.player.keepAlives)
            step(state, 1)
            assertEquals(atStart + 1, state.player.keepAlives)
            step(state, 750)
            assertEquals(atStart + 1, state.player.keepAlives)
            assertEquals(2, state.player.beats.size)
            step(state, 750)
            assertEquals(atStart + 2, state.player.keepAlives)
        }
    }

    @Test
    fun fastTemposDoNotAddMidGapKeepAlives() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val atStart = state.player.keepAlives
            repeat(4) { step(state, 250) }
            assertEquals(atStart, state.player.keepAlives)
        }
    }

    @Test
    fun aMeterChangeBetweenSubdivisionClicksStaysOnTheBeatGrid() = runTest {
        fixture { state ->
            state.viewModel.onSubdivisionChanged(Subdivision.EIGHTH)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, state.player.beats.size)
            step(state, 100)
            state.viewModel.onTimeSignatureChanged(TimeSignature.THREE_FOUR)
            runCurrent()
            assertEquals(1, state.player.beats.size)
            step(state, 399)
            assertEquals(1, state.player.beats.size)
            step(state, 1)
            assertEquals(2, state.player.beats.size)
            assertEquals(Beat.HIGH, state.player.beats.last())
        }
    }

    @Test
    fun aGapTrainerStartedDuringCountInStartsTheCycleAtTheFirstBar() = runTest {
        fixture(countIn = true) { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            state.viewModel.startGapTrainer(GapTrainerConfig(1, 1))
            runCurrent()
            assertEquals(1, state.player.beats.size)
            repeat(3) { step(state, 500) }
            assertEquals(4, state.player.beats.size)
            repeat(2) { step(state, 500) }
            assertEquals(4, state.player.beats.size)
            step(state, 500)
            assertEquals(5, state.player.beats.size)
        }
    }

    @Test
    fun phraseMarkerAccentsOnlyTheFirstBarOfEachPhrase() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPhraseLengthChanged(4)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            repeat(9) { step(state, 500) }
            val high = Beat.HIGH
            val low = Beat.LOW
            assertEquals(listOf(high, low, low, low, low, low, low, low, high, low), state.player.beats)
        }
    }

    @Test
    fun phraseMarkerKeepsTheBeatGrid() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPhraseLengthChanged(4)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            assertEquals(1, state.player.beats.size)
            repeat(9) { index ->
                step(state, 500)
                assertEquals(index + 2, state.player.beats.size)
            }
        }
    }

    @Test
    fun countInIsNotPartOfThePhrase() = runTest {
        fixture(countIn = true) { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPhraseLengthChanged(4)
            runCurrent()
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            repeat(7) { step(state, 500) }
            val high = Beat.HIGH
            val low = Beat.LOW
            assertEquals(listOf(high, high, high, low, low, low, low, low), state.player.beats)
        }
    }

    @Test
    fun phraseOffPlaysTheWrittenPattern() = runTest {
        fixture { state ->
            state.viewModel.onTimeSignatureChanged(TimeSignature.TWO_FOUR)
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            repeat(3) { step(state, 500) }
            assertEquals(listOf(Beat.HIGH, Beat.LOW, Beat.HIGH, Beat.LOW), state.player.beats)
        }
    }

    @Test
    fun duckedFocusDipsTheClickToFortyPercentAndGainRestoresIt() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 500)
            assertEquals(1f, state.player.lefts.last())
            state.focus.fire(AudioFocusEvent.LOSS_TRANSIENT_CAN_DUCK)
            step(state, 500)
            assertEquals(0.4f, state.player.lefts.last())
            state.focus.fire(AudioFocusEvent.GAIN)
            step(state, 500)
            assertEquals(1f, state.player.lefts.last())
            assertEquals(true, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun transientFocusLossPausesTheClickAndGainResumesItWithinTheWindow() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 500)
            val abandonedBefore = state.focus.abandoned
            state.focus.fire(AudioFocusEvent.LOSS_TRANSIENT)
            runCurrent()
            assertEquals(false, state.viewModel.metronomeState.value.playing)
            assertEquals(abandonedBefore, state.focus.abandoned)
            step(state, 10_000)
            state.focus.fire(AudioFocusEvent.GAIN)
            runCurrent()
            assertEquals(true, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun gainAfterTheWindowLeavesTheClickPaused() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val abandonedBefore = state.focus.abandoned
            state.focus.fire(AudioFocusEvent.LOSS_TRANSIENT)
            runCurrent()
            step(state, 31_000)
            assertEquals(abandonedBefore + 1, state.focus.abandoned)
            state.focus.fire(AudioFocusEvent.GAIN)
            runCurrent()
            assertEquals(false, state.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun permanentFocusLossStopsTheClickAndReleasesFocus() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            val abandonedBefore = state.focus.abandoned
            state.focus.fire(AudioFocusEvent.LOSS)
            runCurrent()
            assertEquals(false, state.viewModel.metronomeState.value.playing)
            assertEquals(abandonedBefore + 1, state.focus.abandoned)
        }
    }

    @Test
    fun anAudioFailureWhilePlayingStopsTheBeatAndRaisesTheUnavailableState() = runTest {
        fixture { state ->
            state.viewModel.onPlayPauseClicked(false)
            runCurrent()
            step(state, 500)
            state.player.failureFlow.tryEmit(IllegalStateException("Audio engine is unavailable"))
            runCurrent()
            assertEquals(false, state.viewModel.metronomeState.value.playing)
            assertEquals(true, state.viewModel.audioUnavailable.value)
            val clicks = state.player.beats.size
            step(state, 2_000)
            assertEquals(clicks, state.player.beats.size)
        }
    }

    private fun TestScope.step(state: Fixture, millis: Long) {
        state.source.time += millis.milliseconds
        advanceTimeBy(millis)
        runCurrent()
    }

    private suspend fun TestScope.fixture(deferred: Boolean = false, countIn: Boolean = false, haptics: Boolean = false, warmUpLead: Duration = Duration.ZERO, pan: Int = 0, block: suspend TestScope.(Fixture) -> Unit) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val preferences = InMemoryPreferencesDataStore()
        val store = AppDatastoreImpl(preferences)
        store.saveOnboardingComplete(true)
        store.saveStereo(pan)
        store.saveCountInEnabled(countIn)
        store.saveHapticEnabled(haptics)
        val haptic = TestHaptics()
        val source = InterceptedClock()
        val player = SubmissionPlayer(deferred, warmUpLead)
        val version = object : AppVersionProvider {
            override fun getAppVersion() = AppVersionInfo("1.4.0", 10L)
        }
        val review = ReviewPromptCoordinator(
            object : ReviewPromptStore {
                override suspend fun read() = ReviewPromptRecord()
                override suspend fun markRequested(version: String, atMillis: Long) = Unit
            },
            object : InAppReviewRequester { override fun requestReview() = false },
            version,
            nowMillis = { 0L },
        )
        var nextPreset = 0
        val presets = DataStorePracticePresetRepository(preferences, { "pulse-${nextPreset++}" }, { 0L })
        val four = TimeSignature.FOUR_FOUR
        presets.create(PracticePresetDraft("First", 120, four, Subdivision.QUARTER, four.defaultBeats, false))
        presets.create(PracticePresetDraft("Middle", 150, TimeSignature.THREE_FOUR, Subdivision.QUARTER, listOf(Beat.LOW, Beat.HIGH, Beat.LOW), false))
        presets.create(PracticePresetDraft("Last", 100, four, Subdivision.QUARTER, four.defaultBeats, false))
        val sessions = PracticeSessionController(DataStorePracticeSessionRepository(preferences), { "session" }, { testScheduler.currentTime })
        val viewModel = MetronomeViewModel(store, haptic, review, presets, sessions, nowMillis = { testScheduler.currentTime })
        val focus = FakeFocus()
        val engine = MetronomeEngine(player, viewModel, haptic, focus, coroutineScope = backgroundScope, timeSource = source)
        try {
            runCurrent()
            viewModel.onSliderValueChanged(120f)
            runCurrent()
            engine.start()
            runCurrent()
            block(Fixture(viewModel, engine, source, player, haptic, focus, store))
        } finally {
            engine.release()
            viewModel.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private data class Fixture(val viewModel: MetronomeViewModel, val engine: MetronomeEngine, val source: InterceptedClock, val player: SubmissionPlayer, val haptic: TestHaptics, val focus: FakeFocus, val store: AppDatastoreImpl)

    private class FakeFocus : AudioFocusController {
        private var listener: ((AudioFocusEvent) -> Unit)? = null
        var granted = true
        var abandoned = 0
        override fun setOnFocusLost(onLost: () -> Unit) = Unit
        override fun setOnFocusEvent(listener: (AudioFocusEvent) -> Unit) { this.listener = listener }
        override fun requestFocus() = granted
        override fun abandonFocus() { abandoned++ }
        fun fire(event: AudioFocusEvent) { listener?.invoke(event) }
    }

    private class InterceptedClock : TimeSource.WithComparableMarks {
        val time = TestTimeSource()
        var beforeMark: (() -> Unit)? = null
        override fun markNow(): ComparableTimeMark {
            val hook = beforeMark
            beforeMark = null
            hook?.invoke()
            return time.markNow()
        }
    }

    private class SubmissionPlayer(private val deferred: Boolean, override val warmUpLead: Duration = Duration.ZERO) : MetronomePlayer {
        val failureFlow = kotlinx.coroutines.flow.MutableSharedFlow<Throwable>(extraBufferCapacity = 4)
        override val failures: kotlinx.coroutines.flow.Flow<Throwable> = failureFlow
        val beats = mutableListOf<Beat>()
        val lefts = mutableListOf<Float>()
        val rights = mutableListOf<Float>()
        var keepAlives = 0
        override fun keepAlive() { keepAlives++ }
        val pending = mutableListOf<() -> Unit>()
        override fun initialize(initialSound: ClickSound) = Unit
        override fun play(beat: Beat, stereoLeft: Float, stereoRight: Float) {
            beats += beat
            lefts += stereoLeft
            rights += stereoRight
        }
        override fun play(beat: Beat, stereoLeft: Float, stereoRight: Float, onSubmitted: () -> Unit) {
            val submit = {
                play(beat, stereoLeft, stereoRight)
                onSubmitted()
            }
            if (deferred) pending += submit else submit()
        }
        fun submit(index: Int) = pending[index]()
        override fun stop() = Unit
        override fun release() = Unit
        override fun switchSound(sound: ClickSound) = Unit
    }

    private class TestHaptics : HapticProvider {
        var onBeat: (() -> Unit)? = null
        override fun playBeatHaptic(beat: Beat) { onBeat?.invoke() }
        override fun playConfirmHaptic() = Unit
    }
}
