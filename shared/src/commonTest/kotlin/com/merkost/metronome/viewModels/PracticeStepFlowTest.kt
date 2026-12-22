package com.merkost.metronome.viewModels

import androidx.lifecycle.viewModelScope
import com.merkost.metronome.model.AppDatastore
import com.merkost.metronome.model.AppDatastoreImpl
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.model.ManualSetup
import com.merkost.metronome.model.GapTrainerConfig
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.platform.AppVersionInfo
import com.merkost.metronome.platform.AppVersionProvider
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSessionController
import com.merkost.metronome.practiceSets.ResolvedPracticeStep
import com.merkost.metronome.practiceSets.PracticeSessionRepository
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.DataStorePracticePresetRepository
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.review.InAppReviewRequester
import com.merkost.metronome.review.ReviewPromptCoordinator
import com.merkost.metronome.review.ReviewPromptRecord
import com.merkost.metronome.review.ReviewPromptStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeStepFlowTest {
    private suspend fun TestScope.savedSession(gig: Boolean): ActivePracticeSession {
        var saved: ActivePracticeSession? = null
        withFixture { fixture ->
            fixture.viewModel.startPracticeSet(twoStepSet(), gig = gig)
            runCurrent()
            saved = fixture.sessions.session.value
        }
        return requireNotNull(saved)
    }

    @Test
    fun externalPlayWaitsForARecoveredGigDecision() = runTest {
        withFixture(initialSession = savedSession(gig = true)) { fixture ->
            val model = fixture.viewModel
            assertTrue(model.practiceSessionState.value.isRecovered)
            model.onPlayPauseClicked(false)
            runCurrent()
            assertFalse(model.metronomeState.value.playing)
            assertTrue(model.practiceSessionState.value.isRecovered)
            model.continueRecoveredSession()
            runCurrent()
            assertFalse(model.metronomeState.value.playing)
            model.onPlayPauseClicked(false)
            runCurrent()
            assertTrue(model.metronomeState.value.playing)
        }
    }

    @Test
    fun externalPlayResumesARecoveredPracticeSet() = runTest {
        withFixture(initialSession = savedSession(gig = false)) { fixture ->
            val model = fixture.viewModel
            assertTrue(model.practiceSessionState.value.isRecovered)
            model.onPlayPauseClicked(false)
            runCurrent()
            assertTrue(model.metronomeState.value.playing)
            assertFalse(model.practiceSessionState.value.isRecovered)
        }
    }

    @Test
    fun coldLaunchRestoresManualTempoAndPerMeterBeatsWithoutAutoplay() = runTest {
        val disk = InMemoryPreferencesDataStore()
        withFixture(preferences = disk) { fixture ->
            val model = fixture.viewModel
            model.onSliderValueChanged(114f)
            model.setBeat(1, Beat.HIGH)
            model.onTimeSignatureChanged(TimeSignature.SIX_EIGHT)
            model.onSubdivisionChanged(Subdivision.TRIPLET)
            model.setBeat(4, Beat.MUTE)
            model.onPlayPauseClicked(false)
            runCurrent()
            model.prepareForApplicationExit()
        }
        withFixture(preferences = disk) { fixture ->
            val model = fixture.viewModel
            val state = model.metronomeState.value
            assertFalse(state.playing)
            assertEquals(114, state.rhythm)
            assertEquals(TimeSignature.SIX_EIGHT, state.timeSignature)
            assertEquals(Beat.MUTE, state.beats[4])
            assertEquals(Subdivision.TRIPLET, state.subdivision)
            model.onTimeSignatureChanged(TimeSignature.FOUR_FOUR)
            assertEquals(Beat.HIGH, model.metronomeState.value.beats[1])
        }
    }

    @Test
    fun dragUpdatesAreCoalescedAndExitFlushesTheLatestValue() = runTest {
        withFixture { fixture ->
            for (bpm in 40..200) {
                fixture.viewModel.onSliderValueChanged(bpm.toFloat())
                advanceTimeBy(5)
            }
            fixture.viewModel.prepareForApplicationExit()
            assertEquals(200, fixture.store.manualSetup.first().bpm)
            assertTrue(fixture.store.setupWrites in 1..8)
        }
    }

    @Test
    fun temporaryTrainersAndSetStepsDoNotReplaceTheLastManualTempo() = runTest {
        val disk = InMemoryPreferencesDataStore()
        withFixture(preferences = disk) { fixture ->
            val model = fixture.viewModel
            model.onSliderValueChanged(107f)
            model.startGradualTempo(GradualTempoConfig(startBpm = 50, endBpm = 70))
            model.onTimeSignatureChanged(TimeSignature.FIVE_FOUR)
            model.setBeat(2, Beat.HIGH)
            model.stopGradualTempo()
            model.startPracticeSet(twoStepSet())
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            model.prepareForApplicationExit()
        }
        withFixture(preferences = disk) { fixture ->
            val state = fixture.viewModel.metronomeState.value
            assertEquals(107, state.rhythm)
            assertEquals(TimeSignature.FIVE_FOUR, state.timeSignature)
            assertEquals(Beat.HIGH, state.beats[2])
        }
    }

    @Test
    fun dialIsOptionalAndTheSelectionSurvivesRelaunchWithoutChangingTempo() = runTest {
        val disk = InMemoryPreferencesDataStore()
        withFixture(preferences = disk) { fixture ->
            val model = fixture.viewModel
            assertFalse(model.tempoDialEnabled.value)
            assertEquals(BeatDisplayStyle.DOTS, model.beatDisplayStyle.value)
            model.onSliderValueChanged(137f)
            model.onPlayPauseClicked(false)
            runCurrent()
            model.onTempoDialChanged(true)
            runCurrent()
            assertTrue(model.tempoDialEnabled.value)
            assertEquals(BeatDisplayStyle.DOTS, model.beatDisplayStyle.value)
            fixture.store.saveBeatDisplayStyle(BeatDisplayStyle.NUMBERS)
            assertTrue(model.metronomeState.value.playing)
            assertEquals(137, model.metronomeState.value.rhythm)
            model.prepareForApplicationExit()
        }
        withFixture(preferences = disk) { fixture ->
            val model = fixture.viewModel
            assertTrue(model.tempoDialEnabled.value)
            assertEquals(BeatDisplayStyle.NUMBERS, model.beatDisplayStyle.value)
            assertEquals(137, model.metronomeState.value.rhythm)
            assertFalse(model.metronomeState.value.playing)
            model.onTempoDialChanged(false)
            runCurrent()
        }
        withFixture(preferences = disk) { fixture ->
            assertFalse(fixture.viewModel.tempoDialEnabled.value)
            assertEquals(BeatDisplayStyle.NUMBERS, fixture.viewModel.beatDisplayStyle.value)
            assertEquals(137, fixture.viewModel.metronomeState.value.rhythm)
        }
    }

    @Test
    fun allTempoDetentsRoundAndOutOfRangeValuesAreSafe() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            for (bpm in 40..220) {
                model.onSliderValueChanged(bpm - 0.001f)
                assertEquals(bpm, model.metronomeState.value.rhythm)
            }
            model.onSliderValueChanged(112.5f)
            model.onSliderValueChanged(Float.NaN)
            model.onSliderValueChanged(Float.POSITIVE_INFINITY)
            assertEquals(113, model.metronomeState.value.rhythm)
            model.onSliderValueChanged(-1f)
            assertEquals(40, model.metronomeState.value.rhythm)
            model.onSliderValueChanged(400f)
            assertEquals(220, model.metronomeState.value.rhythm)
            model.setBeat(9, Beat.MUTE)
        }
    }

    @Test
    fun tapTempoUsesRecentIntervalsAndStartsFreshAfterAPause() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.onTempoTap()
            repeat(16) {
                advanceTimeBy(500)
                model.onTempoTap()
            }
            assertEquals(120, model.metronomeState.value.rhythm)
            repeat(6) {
                advanceTimeBy(750)
                model.onTempoTap()
            }
            assertEquals(80, model.metronomeState.value.rhythm)
            advanceTimeBy(4000)
            model.onTempoTap()
            repeat(2) {
                advanceTimeBy(600)
                model.onTempoTap()
            }
            assertEquals(100, model.metronomeState.value.rhythm)
        }
    }

    @Test
    fun finishingASetDiscardsItsPendingStepBeforeStandalonePlayback() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            model.nextPracticeStep()
            runCurrent()
            assertEquals(140, model.activePresetState.value.pending?.bpm)
            model.finishPracticeSession()
            runCurrent()
            assertNull(model.practiceSessionState.value.session)
            assertFalse(model.metronomeState.value.playing)
            model.onPlayPauseClicked(false)
            runCurrent()
            model.onBarCompleted(1)
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            assertNull(model.activePresetState.value.pending)
        }
    }

    @Test
    fun automaticTimeGoalsFreezeOnPauseAndManualRestartWinsAtTheBoundary() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            val steps = twoStepSet().steps.map { it.copy(target = PracticeStepTarget.Duration(1)) }
            model.startPracticeSet(twoStepSet().copy(steps = steps))
            runCurrent()
            model.setAutoAdvance(true)
            advanceTimeBy(59_250)
            model.onStopClicked()
            runCurrent()
            advanceTimeBy(15_000)
            assertEquals(59_250, model.practiceSessionState.value.session?.elapsedMillis)
            model.resumePracticeSession()
            runCurrent()
            advanceTimeBy(749)
            model.onBarCompleted(1)
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            model.restartPracticeStep()
            runCurrent()
            advanceTimeBy(1)
            model.onBarCompleted(2)
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            assertEquals(0L, model.practiceSessionState.value.session?.elapsedMillis)
            advanceTimeBy(60_125)
            model.onBarCompleted(3)
            runCurrent()
            assertEquals(140, model.metronomeState.value.rhythm)
            assertEquals(0L, model.practiceSessionState.value.session?.elapsedMillis)
            advanceTimeBy(575)
            model.onStopClicked()
            runCurrent()
            assertEquals(575L, fixture.sessions.session.value?.elapsedMillis)
        }
    }

    @Test
    fun savingCurrentSetupCannotStrandAQueuedStep() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            model.nextPracticeStep()
            runCurrent()
            val first = requireNotNull(model.practiceSessionState.value.session).currentStep.preset
            model.onPresetStored(first.copy(id = "saved-copy"))
            model.onBarCompleted(1)
            runCurrent()
            assertEquals(140, model.metronomeState.value.rhythm)
            assertEquals(TimeSignature.THREE_FOUR, model.metronomeState.value.timeSignature)
            assertEquals(1, model.practiceSessionState.value.session?.currentStepIndex)
            assertNull(model.practiceSessionState.value.session?.pendingStepIndex)
        }
    }

    @Test
    fun choosingAnotherPresetCannotLeaveAnUneditedStepAtTheWrongTempo() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            val first = requireNotNull(model.practiceSessionState.value.session).currentStep.preset
            model.nextPracticeStep()
            runCurrent()
            assertEquals(140, model.activePresetState.value.pending?.bpm)
            model.applyPracticePreset(first)
            runCurrent()
            model.onBarCompleted(1)
            runCurrent()
            val session = requireNotNull(model.practiceSessionState.value.session)
            if (!session.currentStepEdited) {
                assertEquals(session.currentStep.preset.bpm, model.metronomeState.value.rhythm)
                assertEquals(session.currentStep.preset.timeSignature, model.metronomeState.value.timeSignature)
            }
        }
    }

    @Test
    fun closingTheSheetKeepsAnExtensionMadeAfterTheCompletionDelay() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeTimer(1)
            model.setTimerSheetVisible(true)
            runCurrent()
            advanceTimeBy(69_000L)
            runCurrent()
            assertEquals(0L, model.practiceTimerRemaining.value)
            model.extendPracticeTimer(5)
            runCurrent()
            assertEquals(300_000L, model.practiceTimerRemaining.value)
            model.setTimerSheetVisible(false)
            advanceTimeBy(1_000L)
            runCurrent()
            assertEquals(299_000L, model.practiceTimerRemaining.value)
        }
    }

    @Test
    fun closingTheSheetKeepsARestartMadeAfterTheCompletionDelay() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeTimer(1)
            model.setTimerSheetVisible(true)
            runCurrent()
            advanceTimeBy(69_000L)
            runCurrent()
            assertEquals(0L, model.practiceTimerRemaining.value)
            model.restartPracticeTimer()
            runCurrent()
            assertEquals(60_000L, model.practiceTimerRemaining.value)
            model.setTimerSheetVisible(false)
            advanceTimeBy(1_000L)
            runCurrent()
            assertEquals(59_000L, model.practiceTimerRemaining.value)
        }
    }

    @Test
    fun countdownUsesTheSamePartialIntervalsAsTheStopwatch() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeTimer(1)
            runCurrent()
            repeat(10) {
                advanceTimeBy(1_900L)
                model.onStopClicked()
                runCurrent()
                advanceTimeBy(100L)
                model.onPlayPauseClicked(false)
                runCurrent()
            }
            assertEquals(41_000L, model.practiceTimerRemaining.value)
            advanceTimeBy(40_999L)
            runCurrent()
            assertTrue(model.practiceTimerRemaining.value > 0)
            advanceTimeBy(1L)
            runCurrent()
            assertEquals(0L, model.practiceTimerRemaining.value)
        }
    }

    @Test
    fun aPausedStepSavesTheLastFractionOfASecond() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startPracticeSet(twoStepSet())
            runCurrent()
            advanceTimeBy(1_850L)
            fixture.viewModel.onStopClicked()
            runCurrent()
            assertEquals(1_850L, fixture.sessions.session.value?.elapsedMillis)
            advanceTimeBy(5000L)
            fixture.viewModel.resumePracticeSession()
            runCurrent()
            advanceTimeBy(350L)
            fixture.viewModel.onStopClicked()
            runCurrent()
            assertEquals(2_200L, fixture.sessions.session.value?.elapsedMillis)
        }
    }

    @Test
    fun replacingASetWithATimerDiscardsItsQueuedStep() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            model.nextPracticeStep()
            runCurrent()
            model.replacePracticeSessionWithTimer(1)
            runCurrent()
            model.onBarCompleted(1)
            runCurrent()
            assertEquals(100, model.metronomeState.value.rhythm)
            assertNull(model.activePresetState.value.pending)
            assertNull(model.practiceSessionState.value.session)
            assertEquals(60_000L, model.practiceTimerGoal.value)
        }
    }

    @Test
    fun practiceTimeIncludesThePartialSecondBeforeEachPause() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            repeat(10) {
                model.onPlayPauseClicked(false)
                runCurrent()
                advanceTimeBy(1_900L)
                model.onStopClicked()
                runCurrent()
                advanceTimeBy(100L)
                runCurrent()
            }
            assertEquals(19_000L, fixture.store.totalTime.first())
        }
    }

    @Test
    fun aStepRequestedWhilePlayingIsAppliedWhenPlaybackPausesBeforeTheBarEnds() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startPracticeSet(twoStepSet())
            runCurrent()
            assertTrue(fixture.viewModel.metronomeState.value.playing)
            assertEquals(100, fixture.viewModel.metronomeState.value.rhythm)

            fixture.viewModel.nextPracticeStep()
            runCurrent()
            assertEquals(1, fixture.sessions.session.value?.pendingStepIndex)

            fixture.viewModel.onStopClicked()
            runCurrent()

            val session = fixture.sessions.session.value
            assertNull(session?.pendingStepIndex)
            assertEquals(1, session?.currentStepIndex)
            assertEquals(140, fixture.viewModel.metronomeState.value.rhythm)
            assertEquals(TimeSignature.THREE_FOUR, fixture.viewModel.metronomeState.value.timeSignature)
        }
    }

    @Test
    fun finishingRestoresTheManualCountInEvenWhenTheStepNeededOne() = runTest {
        withFixture(countInFirstStep = true) { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            assertTrue(model.countInEnabled.value)
            assertFalse(fixture.store.countInEnabled.first())
            model.finishPracticeSession()
            runCurrent()
            assertFalse(model.countInEnabled.value)
            assertTrue(model.activePresetState.value.isEdited)
        }
    }

    @Test
    fun aCountInEditOnlyChangesTheCurrentStep() = runTest {
        withFixture { fixture ->
            val model = fixture.viewModel
            model.startPracticeSet(twoStepSet())
            runCurrent()
            model.onCountInChanged(true)
            runCurrent()
            assertTrue(model.countInEnabled.value)
            assertTrue(model.practiceSessionState.value.session!!.currentStepEdited)
            assertTrue(model.activePresetState.value.isEdited)
            assertFalse(fixture.store.countInEnabled.first())
            model.nextPracticeStep()
            runCurrent()
            model.onBarCompleted(1)
            runCurrent()
            assertFalse(model.countInEnabled.value)
            assertFalse(model.practiceSessionState.value.session!!.currentStepEdited)
        }
    }

    @Test
    fun theFirstStepsCountInSettingIsVisibleBeforeItsSlowSaveCompletes() = runTest {
        withFixture(countInFirstStep = true) { fixture ->
            fixture.store.countInGate = CompletableDeferred()
            fixture.viewModel.startPracticeSet(twoStepSet())
            runCurrent()

            assertTrue(fixture.viewModel.metronomeState.value.playing)
            assertTrue(fixture.viewModel.countInEnabled.value)
            fixture.store.countInGate?.complete(Unit)
            runCurrent()
            assertTrue(fixture.viewModel.countInEnabled.value)
        }
    }

    @Test
    fun recoveredSessionKeepsItsStepAccentPatternWhenOnboardingLoadFinishesLast() = runTest {
        val accents = listOf(Beat.HIGH, Beat.MUTE, Beat.LOW, Beat.LOW)
        val preset = PracticePreset(
            id = "recovered", name = "Recovered", createdAtEpochMillis = 0L, lastUsedAtEpochMillis = null,
            isFavourite = false, sortPosition = 0, bpm = 90, timeSignature = TimeSignature.FOUR_FOUR,
            subdivision = Subdivision.QUARTER, beats = accents, countInEnabled = false,
        )
        val session = ActivePracticeSession(
            id = "recovered-session", sourceSetId = "set", setName = "Daily",
            steps = listOf(ResolvedPracticeStep("step", preset, PracticeStepTarget.None)),
            currentStepIndex = 0, pendingStepIndex = null, elapsedMillis = 0L, completedBars = 0,
            playbackIntent = PracticePlaybackIntent.Paused, targetReached = false, currentStepEdited = false,
            startedAtEpochMillis = 1L, lastCheckpointAtEpochMillis = 1L,
        )
        withFixture(initialSession = session, slowTimeSignatureMillis = 100L) { fixture ->
            advanceTimeBy(500L)
            runCurrent()
            assertEquals(accents, fixture.viewModel.metronomeState.value.beats)
            assertEquals(90, fixture.viewModel.metronomeState.value.rhythm)
        }
    }

    @Test
    fun applyingAPresetKeepsTheGapTrainerAndStopsTheTempoTrainer() = runTest {
        withFixture { fixture ->
            val preset = PracticePreset(
                id = "manual", name = "Manual", createdAtEpochMillis = 0L, lastUsedAtEpochMillis = null,
                isFavourite = false, sortPosition = 0, bpm = 80, timeSignature = TimeSignature.FOUR_FOUR,
                subdivision = Subdivision.QUARTER, beats = listOf(Beat.HIGH, Beat.LOW, Beat.LOW, Beat.LOW),
                countInEnabled = false,
            )
            fixture.viewModel.startGapTrainer(GapTrainerConfig(3, 1))
            fixture.viewModel.startGradualTempo(GradualTempoConfig(startBpm = 90, endBpm = 120))
            runCurrent()
            fixture.viewModel.onStopClicked()
            runCurrent()

            fixture.viewModel.applyPracticePreset(preset)
            runCurrent()

            assertEquals(GapTrainerConfig(3, 1), fixture.viewModel.gapTrainerConfig.value)
            assertNull(fixture.viewModel.gradualTempoConfig.value)
            assertEquals(80, fixture.viewModel.metronomeState.value.rhythm)
        }
    }

    private fun manualPreset() = PracticePreset(
        id = "manual", name = "Manual", createdAtEpochMillis = 0L, lastUsedAtEpochMillis = null,
        isFavourite = false, sortPosition = 0, bpm = 80, timeSignature = TimeSignature.FOUR_FOUR,
        subdivision = Subdivision.QUARTER, beats = listOf(Beat.HIGH, Beat.LOW, Beat.LOW, Beat.LOW),
        countInEnabled = false,
    )

    @Test
    fun applyingAPresetDuringATempoTrainerShowsANoticeForOneBar() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startGradualTempo(GradualTempoConfig(startBpm = 90, endBpm = 120))
            runCurrent()
            fixture.viewModel.onStopClicked()
            runCurrent()
            assertFalse(fixture.viewModel.tempoTrainerStoppedNotice.value)

            fixture.viewModel.applyPracticePreset(manualPreset())
            runCurrent()

            assertTrue(fixture.viewModel.tempoTrainerStoppedNotice.value)
            advanceTimeBy(2_900L)
            runCurrent()
            assertTrue(fixture.viewModel.tempoTrainerStoppedNotice.value)
            advanceTimeBy(200L)
            runCurrent()
            assertFalse(fixture.viewModel.tempoTrainerStoppedNotice.value)
        }
    }

    @Test
    fun applyingAPresetWithoutATempoTrainerShowsNoNotice() = runTest {
        withFixture { fixture ->
            fixture.viewModel.applyPracticePreset(manualPreset())
            runCurrent()
            assertFalse(fixture.viewModel.tempoTrainerStoppedNotice.value)
        }
    }

    @Test
    fun aPresetQueuedWhilePlayingShowsTheNoticeAfterTheBarBoundary() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startGradualTempo(GradualTempoConfig(startBpm = 90, endBpm = 120))
            runCurrent()
            fixture.viewModel.applyPracticePreset(manualPreset())
            runCurrent()
            assertFalse(fixture.viewModel.tempoTrainerStoppedNotice.value)
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertTrue(fixture.viewModel.tempoTrainerStoppedNotice.value)
        }
    }

    @Test
    fun startingATempoTrainerClearsTheNotice() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startGradualTempo(GradualTempoConfig(startBpm = 90, endBpm = 120))
            runCurrent()
            fixture.viewModel.onStopClicked()
            runCurrent()
            fixture.viewModel.applyPracticePreset(manualPreset())
            runCurrent()
            assertTrue(fixture.viewModel.tempoTrainerStoppedNotice.value)
            fixture.viewModel.startGradualTempo(GradualTempoConfig(startBpm = 90, endBpm = 120))
            runCurrent()
            assertFalse(fixture.viewModel.tempoTrainerStoppedNotice.value)
        }
    }

    @Test
    fun theTimerEndingStopsPlaybackAfterTheCurrentBarWhenTheOptionIsOn() = runTest {
        withFixture { fixture ->
            fixture.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            assertEquals(0L, fixture.viewModel.practiceTimerRemaining.value)
            assertTrue(fixture.viewModel.metronomeState.value.playing)
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertFalse(fixture.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun theTimerEndingKeepsPlayingWhenTheOptionIsOff() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertTrue(fixture.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun dismissingTheTimerAfterItEndsCancelsAPendingStop() = runTest {
        withFixture { fixture ->
            fixture.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            fixture.viewModel.dismissPracticeTimer()
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertTrue(fixture.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun extendingTheTimerAfterItEndsCancelsAPendingStop() = runTest {
        withFixture { fixture ->
            fixture.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            fixture.viewModel.extendPracticeTimer(5)
            runCurrent()
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertTrue(fixture.viewModel.metronomeState.value.playing)
        }
    }

    @Test
    fun theTimerStoppingPlaybackIsReportedUntilDismissed() = runTest {
        withFixture { fixture ->
            fixture.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            assertFalse(fixture.viewModel.practiceTimerStoppedPlayback.value)
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertFalse(fixture.viewModel.metronomeState.value.playing)
            assertTrue(fixture.viewModel.practiceTimerStoppedPlayback.value)
            fixture.viewModel.dismissPracticeTimer()
            assertFalse(fixture.viewModel.practiceTimerStoppedPlayback.value)
        }
    }

    @Test
    fun theTimerKeepsPlayingWithoutReportingAStopWhenTheOptionIsOff() = runTest {
        withFixture { fixture ->
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            assertFalse(fixture.viewModel.practiceTimerStoppedPlayback.value)
        }
    }

    @Test
    fun startingAnotherTimerClearsTheStoppedReport() = runTest {
        withFixture { fixture ->
            fixture.viewModel.onStopWhenTimerEndsChanged(true)
            runCurrent()
            fixture.viewModel.startPracticeTimer(1)
            runCurrent()
            advanceTimeBy(61_000L)
            runCurrent()
            fixture.viewModel.onBarCompleted(1)
            runCurrent()
            fixture.viewModel.restartPracticeTimer()
            runCurrent()
            assertFalse(fixture.viewModel.practiceTimerStoppedPlayback.value)
        }
    }

    @Test
    fun settingABeatChangesOnlyThatBeatAndOnlyWhenItDiffers() = runTest {
        withFixture { fixture ->
            val before = fixture.viewModel.metronomeState.value.beats
            val target = if (before[1] == Beat.HIGH) Beat.MUTE else Beat.HIGH
            fixture.viewModel.setBeat(1, target)
            val after = fixture.viewModel.metronomeState.value.beats
            assertEquals(target, after[1])
            assertEquals(before.filterIndexed { i, _ -> i != 1 }, after.filterIndexed { i, _ -> i != 1 })
            fixture.viewModel.setBeat(1, target)
            assertEquals(after, fixture.viewModel.metronomeState.value.beats)
        }
    }

    private fun twoStepSet() = PracticeSet(
        "set", "Daily practice", 0L, 0L, null, null, 0,
        listOf(
            PracticeSetStep("step-a", "preset-1", PracticeStepTarget.None),
            PracticeSetStep("step-b", "preset-2", PracticeStepTarget.None),
        ),
    )

    private suspend fun TestScope.withFixture(countInFirstStep: Boolean = false, initialSession: ActivePracticeSession? = null, slowTimeSignatureMillis: Long = 0L, preferences: InMemoryPreferencesDataStore = InMemoryPreferencesDataStore(), block: suspend TestScope.(Fixture) -> Unit) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var viewModel: MetronomeViewModel? = null
        var fixture: Fixture? = null
        try {
            val store = GatedStore(AppDatastoreImpl(preferences), slowTimeSignatureMillis)
            store.saveOnboardingComplete(true)
            var counter = 0
            val presets = DataStorePracticePresetRepository(preferences, { "preset-${++counter}" }, { 0L })
            presets.create(PracticePresetDraft("Slow four", 100, TimeSignature.FOUR_FOUR, Subdivision.QUARTER, listOf(Beat.HIGH, Beat.LOW, Beat.LOW, Beat.LOW), countInFirstStep))
            presets.create(PracticePresetDraft("Fast three", 140, TimeSignature.THREE_FOUR, Subdivision.QUARTER, listOf(Beat.HIGH, Beat.LOW, Beat.LOW), false))
            val sessions = MemorySessionRepository().also { it.session.value = initialSession }
            val controller = PracticeSessionController(sessions, { "step-session" }, { testScheduler.currentTime })
            val current = Fixture(store, sessions)
            fixture = current
            val review = ReviewPromptCoordinator(
                store = object : ReviewPromptStore {
                    override suspend fun read() = ReviewPromptRecord()
                    override suspend fun markRequested(version: String, atMillis: Long) = Unit
                },
                requester = object : InAppReviewRequester { override fun requestReview() = false },
                appVersionProvider = object : AppVersionProvider {
                    override fun getAppVersion() = AppVersionInfo("1.5.0", 1L)
                },
                nowMillis = { testScheduler.currentTime },
            )
            viewModel = MetronomeViewModel(
                appDatastore = store,
                hapticProvider = object : HapticProvider {
                    override fun playBeatHaptic(beat: Beat) = Unit
                    override fun playConfirmHaptic() = Unit
                },
                reviewPromptCoordinator = review,
                practicePresetRepository = presets,
                practiceSessionController = controller,
                nowMillis = { testScheduler.currentTime },
            )
            current.viewModel = viewModel
            runCurrent()
            block(current)
        } finally {
            fixture?.store?.countInGate?.complete(Unit)
            viewModel?.viewModelScope?.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class Fixture(val store: GatedStore, val sessions: MemorySessionRepository) {
        lateinit var viewModel: MetronomeViewModel
    }

    private class GatedStore(private val delegate: AppDatastore, private val timeSignatureDelay: Long = 0L) : AppDatastore by delegate {
        var countInGate: CompletableDeferred<Unit>? = null
        var setupWrites = 0

        override suspend fun saveManualSetup(setup: ManualSetup) {
            setupWrites++
            delegate.saveManualSetup(setup)
        }

        override val manualSetup: Flow<ManualSetup> = delegate.manualSetup.onEach { if (timeSignatureDelay > 0L) delay(timeSignatureDelay) }

        override suspend fun saveCountInEnabled(enabled: Boolean) {
            countInGate?.await()
            delegate.saveCountInEnabled(enabled)
        }
    }

    private class MemorySessionRepository : PracticeSessionRepository {
        override val session = MutableStateFlow<ActivePracticeSession?>(null)
        override suspend fun save(session: ActivePracticeSession): Boolean {
            this.session.value = session
            return true
        }
        override suspend fun clear(): Boolean {
            session.value = null
            return true
        }
    }
}
