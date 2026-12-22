package com.merkost.metronome.viewModels

import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.Flow
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.engine.PracticeClock
import com.merkost.metronome.engine.PlaybackFocusCoordinator
import com.merkost.metronome.engine.PracticeTimer
import com.merkost.metronome.engine.monotonicMillis
import com.merkost.metronome.model.PracticeTimeRecorder
import com.merkost.metronome.model.PracticeWeek
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.AppDatastore
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.BeatPulse
import com.merkost.metronome.model.BeatClockState
import com.merkost.metronome.model.bpmFromTapIntervals
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.GapTrainerConfig
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.SavedTempo
import com.merkost.metronome.model.StopWatchState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.gapCycleStepDue
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.platform.AudioOutputStatus
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.platform.UnknownAudioOutputStatus
import com.merkost.metronome.model.NoSoundHint
import com.merkost.metronome.model.noSoundHint
import com.merkost.metronome.model.ManualSetup
import com.merkost.metronome.model.ManualSetupStore
import com.merkost.metronome.presets.ActivePresetTracker
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetRepository
import com.merkost.metronome.presets.applyPracticePreset
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSessionCommand
import com.merkost.metronome.practiceSets.PracticeSessionController
import com.merkost.metronome.practiceSets.PracticeSessionFinishReason
import com.merkost.metronome.practiceSets.PracticeSessionStartResult
import com.merkost.metronome.practiceSets.PracticeSessionState
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetRepository
import com.merkost.metronome.practiceSets.StopReason
import com.merkost.metronome.practiceSets.practiceAgainSet
import com.merkost.metronome.practiceSets.recordPracticeCompletion
import com.merkost.metronome.review.ReviewPromptCoordinator
import com.merkost.metronome.whatsnew.WhatsNewCoordinator
import com.merkost.metronome.review.ReviewPromptSnapshot
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_error_load_setup
import metronome.shared.generated.resources.main_error_pause_before_preview
import metronome.shared.generated.resources.main_error_pause_failed
import metronome.shared.generated.resources.main_error_reset_statistics
import metronome.shared.generated.resources.main_error_save_setup
import metronome.shared.generated.resources.settings_tempo_save_failed
import metronome.shared.generated.resources.main_error_save_click
import metronome.shared.generated.resources.main_error_save_count_in
import metronome.shared.generated.resources.main_error_save_practice_time
import metronome.shared.generated.resources.main_error_welcome


private val TEMPO_TRAINER_NOTICE_MIN = 2.seconds

class MetronomeViewModel(
    private val appDatastore: AppDatastore,
    private val hapticProvider: HapticProvider,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val practicePresetRepository: PracticePresetRepository,
    private val practiceSessionController: PracticeSessionController? = null,
    private val practiceSetRepository: PracticeSetRepository? = null,
    private val whatsNewCoordinator: WhatsNewCoordinator? = null,
    private val nowMillis: () -> Long = ::monotonicMillis,
    private val audioOutputStatus: AudioOutputStatus = UnknownAudioOutputStatus,
    private val gigSettingsUpdates: Flow<GigSettings> = emptyFlow(),
) : ViewModel() {
    val colorFlash = appDatastore.colorFlash
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val stereoPan = appDatastore.stereoSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val currentStereo = appDatastore.stereo
        .stateIn(viewModelScope, SharingStarted.Eagerly, Pair(1f, 1f))
    val clickVolume = appDatastore.clickVolume
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1f)
    val selectedSound = appDatastore.selectedSound
        .stateIn(viewModelScope, SharingStarted.Eagerly, ClickSound.WOOD)
    val hapticEnabled = appDatastore.hapticEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val keepScreenAwake = appDatastore.keepScreenAwake
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _countInEnabled = MutableStateFlow(false)
    val countInEnabled: StateFlow<Boolean> = _countInEnabled.asStateFlow()

    val tempoDialEnabled = appDatastore.tempoDialEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val mutableTempoControlError = MutableStateFlow<UiText?>(null)
    val tempoControlError = mutableTempoControlError.asStateFlow()

    val beatDisplayStyle = appDatastore.beatDisplayStyle
        .stateIn(viewModelScope, SharingStarted.Eagerly, BeatDisplayStyle.DOTS)

    private val _countInRemaining = MutableStateFlow(0)
    val countInRemaining: StateFlow<Int> = _countInRemaining
    private var suppressReviewForCurrentPause = false
    private var applicationExitRequested = false
    private val applicationExitMutex = Mutex()
    private val practiceTime = PracticeTimeRecorder(appDatastore::addPracticeTime)
    private val timerPaused = MutableStateFlow(false)
    private val clock = PracticeClock(nowMillis)
    private var quietPauseReviewJob: Job? = null

    private val activePresetTracker = ActivePresetTracker()
    val activePresetState = activePresetTracker.state
    private val emptyPracticeSessionState = MutableStateFlow(PracticeSessionState())
    val practiceSessionState: StateFlow<PracticeSessionState> =
        practiceSessionController?.state ?: emptyPracticeSessionState
    private val mutablePracticeSessionStartResults = MutableSharedFlow<PracticeSessionStartResult>(
        extraBufferCapacity = 1,
    )
    val practiceSessionStartResults: SharedFlow<PracticeSessionStartResult> =
        mutablePracticeSessionStartResults.asSharedFlow()
    val recentPracticeSet: StateFlow<PracticeSet?> = combine(
        practiceSetRepository?.sets ?: flowOf(emptyList()),
        practiceSessionState,
    ) { sets, sessionState ->
        practiceAgainSet(sets, sessionState.session?.sourceSetId)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val practiceSets: StateFlow<List<PracticeSet>> = (practiceSetRepository?.sets ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val practiceSetCount = (practiceSetRepository?.sets ?: flowOf(emptyList()))
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    private val mutablePracticeCompletionEvents = MutableSharedFlow<PracticeCompletionEvent>(
        extraBufferCapacity = 1,
    )
    val practiceCompletionEvents: SharedFlow<PracticeCompletionEvent> =
        mutablePracticeCompletionEvents.asSharedFlow()
    private var pendingAfterSessionFinish: (() -> Unit)? = null

    fun onCountInTick(remaining: Int) {
        _countInRemaining.value = remaining
    }

    private val manualSetup = ManualSetupStore(appDatastore)

    private val tapIntervals = mutableListOf<Long>()
    private var lastTapMillis: Long? = null
    private val tapTimeoutMillis = maxOf(2_000L, 90_000L / MIN_BPM)

    private val _metronomeState = MutableStateFlow<MetronomeState>(MetronomeState())
    val metronomeState = _metronomeState.asStateFlow()

    val index = MutableStateFlow(-1)
    private val mutableBeatClock = MutableStateFlow(BeatClockState())
    val beatClock = mutableBeatClock.asStateFlow()

    internal fun beginBeatSession(): Long = mutableBeatClock.updateAndGet {
        BeatClockState(generation = it.generation + 1L)
    }.generation

    internal fun onBeatPulse(generation: Long, pulse: BeatPulse) {
        mutableBeatClock.update { current ->
            if (generation == current.generation && (current.pulse == null || pulse.ordinal > current.pulse.ordinal)) {
                current.copy(pulse = pulse)
            } else {
                current
            }
        }
    }

    private val mutableOnboardingLoaded = MutableStateFlow(false)
    val onboardingLoaded = mutableOnboardingLoaded.asStateFlow()
    private val mutableOnboardingLoadError = MutableStateFlow<UiText?>(null)
    val onboardingLoadError = mutableOnboardingLoadError.asStateFlow()
    private var onboardingLoadJob: Job? = null
    private val mutableOnboardingVisible = MutableStateFlow(false)
    val onboardingVisible = mutableOnboardingVisible.asStateFlow()
    private val mutableOnboardingInitialSound = MutableStateFlow(ClickSound.WOOD)
    val onboardingInitialSound = mutableOnboardingInitialSound.asStateFlow()
    private val mutableOnboardingSaving = MutableStateFlow(false)
    val onboardingSaving = mutableOnboardingSaving.asStateFlow()
    private val mutableOnboardingError = MutableStateFlow<UiText?>(null)
    val onboardingError = mutableOnboardingError.asStateFlow()
    private var allowPlaybackAfterOnboarding = false

    val whatsNewVersion = MutableStateFlow<String?>(null)

    fun onWhatsNewDismissed() {
        whatsNewVersion.value = null
        viewModelScope.launch { whatsNewCoordinator?.markSeen() }
    }

    fun completeOnboarding(bpm: Int, sound: ClickSound, startPlaying: Boolean) {
        if (!mutableOnboardingLoaded.value || mutableOnboardingSaving.value || !mutableOnboardingVisible.value) return
        if (!acceptPlaybackRequest()) return
        mutableOnboardingSaving.value = true
        mutableOnboardingError.value = null
        allowPlaybackAfterOnboarding = startPlaying
        viewModelScope.launch {
            try {
                if (sound != mutableOnboardingInitialSound.value) appDatastore.saveSelectedSound(sound)
                val tempo = bpm.coerceIn(MIN_BPM, MAX_BPM)
                manualSetup.change { it.copy(bpm = tempo) }
                manualSetup.flush()
                appDatastore.saveOnboardingComplete(true)
                _metronomeState.update {
                    it.copy(
                        rhythm = tempo,
                        playing = startPlaying && allowPlaybackAfterOnboarding && !applicationExitRequested,
                    )
                }
                mutableOnboardingVisible.value = false
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableOnboardingError.value = UiText.of(Res.string.main_error_welcome)
            } finally {
                mutableOnboardingSaving.value = false
            }
        }
    }

    fun onOnboardingBackgrounded() {
        allowPlaybackAfterOnboarding = false
    }

    private val mutableSoundSelectionError = MutableStateFlow<UiText?>(null)
    val soundSelectionError = mutableSoundSelectionError.asStateFlow()

    fun onSoundSelected(sound: ClickSound) {
        mutableSoundSelectionError.value = null
        viewModelScope.launch {
            try {
                appDatastore.saveSelectedSound(sound)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableSoundSelectionError.value = UiText.of(Res.string.main_error_save_click)
            }
        }
    }

    fun onTempoDialChanged(enabled: Boolean) {
        mutableTempoControlError.value = null
        viewModelScope.launch {
            try {
                appDatastore.saveTempoDialEnabled(enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableTempoControlError.value = UiText.of(Res.string.settings_tempo_save_failed)
            }
        }
    }

    fun onCountInChanged(enabled: Boolean) {
        val changed = _countInEnabled.value != enabled
        _countInEnabled.value = enabled
        if (practiceSessionState.value.session != null) {
            if (changed) markConfigurationEdited()
            return
        }
        viewModelScope.launch {
            try {
                appDatastore.saveCountInEnabled(enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableSoundSelectionError.value = UiText.of(Res.string.main_error_save_count_in)
            }
        }
    }

    fun resetPracticeStatistics() {
        if (metronomeState.value.playing) return
        viewModelScope.launch {
            try {
                practiceTime.reset(appDatastore::resetTime)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableSoundSelectionError.value = UiText.of(Res.string.main_error_reset_statistics)
            }
        }
    }

    val isPlaying = _metronomeState.map { it.playing }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    @Volatile
    internal var focusGain = 1f
        private set

    internal val playbackFocus = PlaybackFocusCoordinator(
        isPlaying = { metronomeState.value.playing },
        mayResume = { practiceSessionState.value.session?.gig != true },
        stop = { pausePlayback(StopReason.Interruption) },
        resume = { onPlayPauseClicked(false) },
        setDuckGain = { focusGain = it },
        nowMillis = nowMillis,
    )

    fun onStopClicked(reason: StopReason = StopReason.Player) {
        playbackFocus.cancelResume()
        pausePlayback(reason)
    }

    private fun pausePlayback(reason: StopReason) {
        if (practiceSessionState.value.session != null) {
            viewModelScope.launch { practiceSessionController?.pause(reason) }
        } else {
            _metronomeState.update { it.copy(playing = false) }
        }
    }

    suspend fun prepareForApplicationExit() {
        applicationExitMutex.withLock {
            applicationExitRequested = true
            playbackFocus.cancelResume()
            allowPlaybackAfterOnboarding = false
            suppressReviewForCurrentPause = true
            pendingAfterSessionFinish = null
            quietPauseReviewJob?.cancelAndJoin()
            quietPauseReviewJob = null
            _metronomeState.update { it.copy(playing = false) }
            practiceSessionController?.let { controller ->
                controller.pause()
                check(!controller.state.value.persistenceWarning || controller.retryPersistence()) {
                    "Couldn’t save your practice session. Please try again."
                }
            }
            metronomeState.first { !it.playing }
            timerPaused.first { it }
            practiceTime.persist(metronomeState.value.stopWatchState.elapsedTime)
            manualSetup.flush()
        }
    }

    fun pauseForPresetManagement() {
        if (!_metronomeState.value.playing) return
        suppressReviewForCurrentPause = true
        if (practiceSessionState.value.session != null) {
            viewModelScope.launch { practiceSessionController?.pause() }
        } else {
            _metronomeState.update { it.copy(playing = false) }
        }
    }

    suspend fun pauseForSoundPreview(): Boolean {
        if (!metronomeState.value.playing) return true
        suppressReviewForCurrentPause = true
        return try {
            if (practiceSessionState.value.session != null) {
                practiceSessionController?.pause()
            } else {
                _metronomeState.update { it.copy(playing = false) }
            }
            val paused = withTimeoutOrNull(2_000L) {
                metronomeState.first { !it.playing }
                true
            } ?: false
            if (!paused) mutableSoundSelectionError.value = UiText.of(Res.string.main_error_pause_before_preview)
            paused
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableSoundSelectionError.value = UiText.of(Res.string.main_error_pause_failed)
            false
        }
    }

    private fun savePracticeTime(elapsed: Long) = viewModelScope.async(start = CoroutineStart.UNDISPATCHED) {
        try {
            practiceTime.persist(elapsed)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableSoundSelectionError.value = UiText.of(Res.string.main_error_save_practice_time)
            false
        }
    }

    private fun acceptPlaybackRequest(): Boolean {
        if (applicationExitMutex.isLocked) return false
        applicationExitRequested = false
        return true
    }

    private suspend fun samplePlayback(): Long {
        val elapsed = clock.elapsed()
        val start = clock.changes.value.startedAt ?: metronomeState.value.stopWatchState.startTime
        _metronomeState.update { it.copy(stopWatchState = StopWatchState(start, elapsed)) }
        practiceSessionController?.onPlaybackTime(elapsed)
        return elapsed
    }

    private suspend fun startTimerCoroutine() {
        var checkpoint: Job? = null
        isPlaying.collectLatest { isPlaying ->
            quietPauseReviewJob?.cancel()
            quietPauseReviewJob = null
            val shouldPlay = isPlaying && !applicationExitRequested
            clock.setPlaying(shouldPlay)
            if (shouldPlay) {
                timerPaused.value = false
                while (true) {
                    val elapsed = samplePlayback()
                    if (practiceTime.checkpointDue(elapsed) && checkpoint?.isActive != true) {
                        checkpoint = savePracticeTime(elapsed)
                    }
                    delay(1000L - clock.elapsed() % 1000L)
                }
            } else {
                practiceTimer.onPaused()
                val elapsed = samplePlayback()
                val saved = savePracticeTime(elapsed)
                timerPaused.value = true
                if (suppressReviewForCurrentPause || applicationExitRequested) {
                    suppressReviewForCurrentPause = false
                } else {
                    quietPauseReviewJob = viewModelScope.launch {
                        if (!saved.await()) return@launch
                        reviewPromptCoordinator.requestAfterQuietPause {
                            ReviewPromptSnapshot(
                                totalPracticeMillis = appDatastore.totalTime.first(),
                                sessionPracticeMillis = elapsed,
                                isPlaying = metronomeState.value.playing,
                                hasActiveTimer = practiceTimerGoal.value != null,
                                hasActiveTempoTrainer = gradualTempoConfig.value != null,
                                hasActiveGapTrainer = gapTrainerConfig.value != null,
                                hasActivePracticeSession = practiceSessionState.value.session != null,
                                isTimerSheetVisible = practiceTimer.sheetVisible,
                                isTempoSheetVisible = tempoSheetVisible || companionSheetVisible,
                                isOnboardingVisible = !onboardingLoaded.value || onboardingVisible.value,
                                isPresetManagementVisible = presetManagementVisible,
                            )
                        }
                    }
                }
            }
        }
    }


    fun onPlayPauseClicked(isPlaying: Boolean) {
        val session = practiceSessionState.value
        if (!isPlaying && session.isRecovered && session.session?.gig == true) return
        if (!acceptPlaybackRequest()) return
        if (isPlaying) return onStopClicked()
        _audioUnavailable.value = false
        if (session.session != null) {
            viewModelScope.launch {
                if (applicationExitRequested) return@launch
                practiceSessionController?.resume()
            }
        } else {
            _metronomeState.update { it.copy(playing = true) }
        }
    }

    fun onSliderValueChanged(newSliderValue: Float) {
        if (!newSliderValue.isFinite()) return
        changeTempo(newSliderValue.roundToInt())
    }

    private fun changeTempo(value: Int) {
        val bpm = value.coerceIn(MIN_BPM, MAX_BPM)
        if (_metronomeState.value.rhythm == bpm) return
        markConfigurationEdited()
        _metronomeState.update { it.copy(rhythm = bpm) }
        rememberManual { it.copy(bpm = bpm) }
    }

    fun onSliderValueDecreased() = changeTempo(_metronomeState.value.rhythm - 1)

    fun onSliderValueIncreased() = changeTempo(_metronomeState.value.rhythm + 1)

    fun onMinusFive() = changeTempo(_metronomeState.value.rhythm - 5)

    fun onPlusFive() = changeTempo(_metronomeState.value.rhythm + 5)

    fun divideByTwo() = changeTempo((_metronomeState.value.rhythm / 2f).roundToInt())

    fun multiplyByTwo() = changeTempo(_metronomeState.value.rhythm * 2)

    fun onTempoTap() {
        val now = nowMillis()
        val previous = lastTapMillis
        lastTapMillis = now
        if (previous == null) return
        val interval = now - previous
        if (interval > tapTimeoutMillis) {
            tapIntervals.clear()
            return
        }
        if (interval <= 0L) return
        if (tapIntervals.size == 8) tapIntervals.removeAt(0)
        tapIntervals.add(interval)
        if (tapIntervals.size >= 2) bpmFromTapIntervals(tapIntervals)?.let(::changeTempo)
    }

    fun onBallClicked(index: Int, beat: Beat) {
        setBeat(index, beat.next())
    }

    fun setBeat(index: Int, beat: Beat) {
        val current = _metronomeState.value.beats
        if (index !in current.indices || current[index] == beat) return
        setBeatPattern(current.toMutableList().apply { set(index, beat) })
    }

    fun setBeatPattern(beats: List<Beat>) {
        val state = _metronomeState.value
        if (beats.size != state.timeSignature.defaultBeats.size || beats == state.beats) return
        val pattern = beats.toList()
        markConfigurationEdited()
        _metronomeState.update { if (it.timeSignature == state.timeSignature) it.copy(beats = pattern) else it }
        rememberManual { it.withPattern(state.timeSignature, pattern) }
    }

    fun onTimeSignatureChanged(ts: TimeSignature) {
        if (_metronomeState.value.timeSignature == ts) return
        markConfigurationEdited()
        _metronomeState.update { it.copy(timeSignature = ts, beats = manualSetup.beatsFor(ts)) }
        index.value = -1
        rememberManual { it.copy(timeSignature = ts) }
    }

    fun onSubdivisionChanged(subdivision: Subdivision) {
        if (_metronomeState.value.subdivision == subdivision) return
        markConfigurationEdited()
        _metronomeState.update { it.copy(subdivision = subdivision) }
        rememberManual { it.copy(subdivision = subdivision) }
    }

    private fun rememberManual(change: (ManualSetup) -> ManualSetup) {
        if (practiceSessionState.value.session == null) manualSetup.change(change)
    }

    private suspend fun saveManualSetup() {
        try {
            manualSetup.flush()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableSoundSelectionError.value = UiText.of(Res.string.main_error_save_setup)
        }
    }

    fun flushManualSetup() {
        viewModelScope.launch { saveManualSetup() }
    }

    val totalPracticeTime = appDatastore.totalTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0L)

    val todayPracticeTime = appDatastore.todayPracticeTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0L)

    val practiceStreak = appDatastore.practiceStreak
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)

    val practiceWeek: StateFlow<PracticeWeek?> = appDatastore.practiceWeek
        .map<PracticeWeek, PracticeWeek?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val savedTempos = appDatastore.savedTempos
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun saveCurrentTempo() {
        val state = _metronomeState.value
        val tempo = SavedTempo(state.rhythm, state.timeSignature, state.subdivision)
        viewModelScope.launch { appDatastore.addSavedTempo(tempo) }
    }

    fun applySavedTempo(tempo: SavedTempo) {
        markConfigurationEdited()
        val tsChanged = _metronomeState.value.timeSignature != tempo.timeSignature
        _metronomeState.update {
            it.copy(
                rhythm = tempo.bpm,
                timeSignature = tempo.timeSignature,
                beats = if (tsChanged) manualSetup.beatsFor(tempo.timeSignature) else it.beats,
                subdivision = tempo.subdivision,
            )
        }
        if (tsChanged) {
            index.value = -1
        }
        rememberManual { it.copy(bpm = tempo.bpm, timeSignature = tempo.timeSignature, subdivision = tempo.subdivision) }
    }

    fun deleteSavedTempo(tempo: SavedTempo) {
        viewModelScope.launch { appDatastore.removeSavedTempo(tempo) }
    }

    fun applyPracticePreset(preset: PracticePreset) {
        val sessionId = practiceSessionState.value.session?.id
        if (sessionId != null) {
            viewModelScope.launch {
                if (practiceSessionState.value.session?.id == sessionId) {
                    practiceSessionController?.markCurrentStepEdited(cancelPendingStep = true)
                }
            }
        }
        activePresetTracker.request(preset, _metronomeState.value.playing, sessionId)?.let(::commitPracticePreset)
    }

    fun onPresetStored(preset: PracticePreset) {
        activePresetTracker.stored(preset)
    }

    fun onPresetDeleted(id: String) {
        activePresetTracker.removed(id)
    }

    private val _audioUnavailable = MutableStateFlow(false)
    val audioUnavailable: StateFlow<Boolean> = _audioUnavailable.asStateFlow()

    fun onAudioUnavailable() {
        if (!_metronomeState.value.playing) return
        _audioUnavailable.value = true
        onStopClicked(StopReason.Interruption)
    }

    fun dismissAudioUnavailable() {
        _audioUnavailable.value = false
    }

    private val _noSoundHint = MutableStateFlow<NoSoundHint?>(null)
    val noSoundHint: StateFlow<NoSoundHint?> = _noSoundHint.asStateFlow()

    val canShowVolumeControls: Boolean get() = audioOutputStatus.canShowVolumeControls

    fun showVolumeControls() {
        audioOutputStatus.showVolumeControls()
    }

    private val _tempoTrainerStoppedNotice = MutableStateFlow(false)
    val tempoTrainerStoppedNotice: StateFlow<Boolean> = _tempoTrainerStoppedNotice.asStateFlow()
    private var tempoTrainerNoticeJob: Job? = null

    private fun showTempoTrainerStoppedNotice() {
        tempoTrainerNoticeJob?.cancel()
        _tempoTrainerStoppedNotice.value = true
        val state = _metronomeState.value
        val hold = maxOf(state.beatDuration * state.beats.size, TEMPO_TRAINER_NOTICE_MIN)
        tempoTrainerNoticeJob = viewModelScope.launch {
            delay(hold)
            _tempoTrainerStoppedNotice.value = false
        }
    }

    private fun clearTempoTrainerStoppedNotice() {
        tempoTrainerNoticeJob?.cancel()
        tempoTrainerNoticeJob = null
        _tempoTrainerStoppedNotice.value = false
    }

    private fun commitPracticePreset(preset: PracticePreset) {
        val hadTempoTrainer = _gradualTempoConfig.value != null
        stopGradualTempo()
        _metronomeState.update { it.applyPracticePreset(preset) }
        if (hadTempoTrainer) showTempoTrainerStoppedNotice()
        index.value = -1
        _countInEnabled.value = countInFor(preset)
        if (practiceSessionState.value.session == null) {
            manualSetup.change {
                it.withPattern(preset.timeSignature, preset.beats).copy(bpm = preset.bpm, subdivision = preset.subdivision)
            }
            onCountInChanged(preset.countInEnabled)
        }
        viewModelScope.launch { practicePresetRepository.markUsed(preset.id) }
    }

    private var gigSettings = GigSettings()

    private fun countInFor(preset: PracticePreset): Boolean =
        if (practiceSessionState.value.session?.gig == true) gigSettings.countsIn(preset.countInEnabled)
        else preset.countInEnabled

    val lastTimerMinutes = appDatastore.lastTimerMinutes
        .stateIn(viewModelScope, SharingStarted.Eagerly, 15)

    val stopWhenTimerEnds = appDatastore.stopWhenTimerEnds
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun onStopWhenTimerEndsChanged(enabled: Boolean) {
        viewModelScope.launch { appDatastore.saveStopWhenTimerEnds(enabled) }
    }

    val phraseLength: StateFlow<Int> = appDatastore.phraseLength
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    fun onPhraseLengthChanged(bars: Int) {
        viewModelScope.launch { appDatastore.savePhraseLength(bars) }
    }

    val lastTrainerConfig = appDatastore.lastTrainerConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val practiceTimer = PracticeTimer(
        scope = viewModelScope,
        clock = clock,
        stopEnabled = { stopWhenTimerEnds.value && practiceSessionState.value.session == null },
        onFinished = { if (hapticEnabled.value) hapticProvider.playConfirmHaptic() },
    )
    val practiceTimerGoal = practiceTimer.goal
    val practiceTimerRemaining = practiceTimer.timeLeft
    val practiceTimerStoppedPlayback = practiceTimer.stoppedPlayback

    fun startPracticeTimer(minutes: Int) {
        if (!acceptPlaybackRequest()) return
        viewModelScope.launch { appDatastore.saveLastTimerMinutes(minutes) }
        beginPracticeTimer(minutes)
    }

    private fun beginPracticeTimer(minutes: Int) {
        if (!acceptPlaybackRequest()) return
        practiceTimer.start(minutes)
        _metronomeState.update { it.copy(playing = true) }
    }

    fun setTimerSheetVisible(visible: Boolean) {
        practiceTimer.sheetVisible = visible
    }

    fun extendPracticeTimer(minutes: Int) {
        if (practiceTimerGoal.value == null) return
        if (practiceTimerRemaining.value == 0L) beginPracticeTimer(minutes) else practiceTimer.extend(minutes)
    }

    fun restartPracticeTimer() {
        val goal = practiceTimerGoal.value ?: return
        beginPracticeTimer((goal / 60_000L).toInt())
    }

    fun dismissPracticeTimer() = practiceTimer.dismiss()

    private val _gradualTempoConfig = MutableStateFlow<GradualTempoConfig?>(null)
    val gradualTempoConfig: StateFlow<GradualTempoConfig?> = _gradualTempoConfig
    private val _gradualTempoCurrentBar = MutableStateFlow(0)
    val gradualTempoCurrentBar: StateFlow<Int> = _gradualTempoCurrentBar
    private var gradualTempoDismissJob: Job? = null

    fun startGradualTempo(config: GradualTempoConfig) {
        if (!acceptPlaybackRequest()) return
        markConfigurationEdited()
        clearTempoTrainerStoppedNotice()
        gradualTempoDismissJob?.cancel()
        gradualTempoDismissJob = null
        trainerAutoDismissPending = false
        _gradualTempoConfig.value = config
        _gradualTempoCurrentBar.value = 0
        _metronomeState.update { it.copy(rhythm = config.startBpm, playing = true) }
        viewModelScope.launch { appDatastore.saveLastTrainerConfig(config) }
    }

    private var companionSheetVisible = false

    fun setCompanionSheetVisible(visible: Boolean) {
        companionSheetVisible = visible
    }

    private var tempoSheetVisible = false
    private var presetManagementVisible = false
    private var trainerAutoDismissPending = false

    fun setTempoSheetVisible(visible: Boolean) {
        tempoSheetVisible = visible
        if (!visible && trainerAutoDismissPending) {
            trainerAutoDismissPending = false
            stopGradualTempo()
        }
    }

    fun setPresetManagementVisible(visible: Boolean) {
        presetManagementVisible = visible
    }

    fun stopGradualTempo(resetToStart: Boolean = false) {
        val config = _gradualTempoConfig.value
        gradualTempoDismissJob?.cancel()
        gradualTempoDismissJob = null
        trainerAutoDismissPending = false
        _gradualTempoConfig.value = null
        _gradualTempoCurrentBar.value = 0
        if (resetToStart && config != null) {
            _metronomeState.update { it.copy(rhythm = config.startBpm) }
        }
    }

    fun incrementGradualTempo(completedBars: Int) {
        val config = _gradualTempoConfig.value ?: return
        _gradualTempoCurrentBar.update { it + 1 }
        val currentBar = _gradualTempoCurrentBar.value
        val barCountDue = currentBar > 0 && currentBar % config.barsPerStep == 0
        val stepDue = when (config.stepMode) {
            TempoStepMode.MANUAL -> false
            TempoStepMode.BARS -> barCountDue
            TempoStepMode.GAP_CYCLE -> {
                val plan = gapPlan
                if (plan == null) barCountDue else gapCycleStepDue(completedBars, plan.startBar, plan.config.cycleBars)
            }
        }
        if (!stepDue) return
        val newBpm = config.nextBpmFrom(_metronomeState.value.rhythm)
        _metronomeState.update { it.copy(rhythm = newBpm) }
        if (config.isComplete(newBpm) && gradualTempoDismissJob == null) {
            if (hapticEnabled.value) {
                hapticProvider.playConfirmHaptic()
            }
            gradualTempoDismissJob = viewModelScope.launch {
                delay(5000)
                if (tempoSheetVisible) {
                    trainerAutoDismissPending = true
                } else {
                    stopGradualTempo()
                }
            }
        }
    }

    fun stepTempoTrainerForward() {
        val config = _gradualTempoConfig.value ?: return
        if (config.stepMode != TempoStepMode.MANUAL) return
        val before = _metronomeState.value.rhythm
        if (config.isComplete(before)) return
        val newBpm = config.nextBpmFrom(before)
        _metronomeState.update { it.copy(rhythm = newBpm) }
        if (config.isComplete(newBpm) && hapticEnabled.value) {
            hapticProvider.playConfirmHaptic()
        }
    }

    fun stepTempoTrainerBack() {
        val config = _gradualTempoConfig.value ?: return
        if (config.stepMode != TempoStepMode.MANUAL) return
        val newBpm = config.previousBpmFrom(_metronomeState.value.rhythm)
        _metronomeState.update { it.copy(rhythm = newBpm) }
    }

    private val _gapTrainerConfig = MutableStateFlow<GapTrainerConfig?>(null)
    val gapTrainerConfig: StateFlow<GapTrainerConfig?> = _gapTrainerConfig

    private val _gapTrainerStartBar = MutableStateFlow(0)
    val gapTrainerStartBar: StateFlow<Int> = _gapTrainerStartBar

    private val _currentBar = MutableStateFlow(0)
    val currentBar: StateFlow<Int> = _currentBar

    val lastGapConfig = appDatastore.lastGapConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private class GapPlan(val config: GapTrainerConfig, val startBar: Int, val leadInMuted: Boolean)

    @Volatile
    private var gapPlan: GapPlan? = null

    @Volatile
    private var currentBarStarted = false

    fun isGapBarMuted(barNumber: Int): Boolean {
        val plan = gapPlan ?: return false
        val gapBar = barNumber - plan.startBar
        return if (gapBar < 0) plan.leadInMuted else plan.config.isMuted(gapBar)
    }

    private fun rebaseGapTrainer(config: GapTrainerConfig) {
        val playing = _metronomeState.value.playing
        val mutedNow = playing && isGapBarMuted(_currentBar.value)
        val startBar = when {
            !playing -> 0
            currentBarStarted -> _currentBar.value + 1
            else -> _currentBar.value
        }
        gapPlan = GapPlan(config, startBar, mutedNow)
        _gapTrainerConfig.value = config
        _gapTrainerStartBar.value = startBar
    }

    fun startGapTrainer(config: GapTrainerConfig) {
        if (!acceptPlaybackRequest()) return
        rebaseGapTrainer(config)
        _metronomeState.update { it.copy(playing = true) }
        viewModelScope.launch { appDatastore.saveLastGapConfig(config) }
    }

    fun updateGapTrainer(config: GapTrainerConfig) {
        rebaseGapTrainer(config)
        viewModelScope.launch { appDatastore.saveLastGapConfig(config) }
    }

    fun stopGapTrainer() {
        gapPlan = null
        _gapTrainerConfig.value = null
    }

    fun onBarReset() {
        _currentBar.value = 0
        _gapTrainerStartBar.value = 0
        currentBarStarted = false
        gapPlan = gapPlan?.let { GapPlan(it.config, 0, false) }
    }

    fun onBarStarted(barNumber: Int) {
        currentBarStarted = true
        _currentBar.value = barNumber
    }

    fun onBarCompleted(barNumber: Int) {
        if (practiceTimer.consumeStop()) {
            onStopClicked()
            return
        }
        val session = practiceSessionState.value.session
        val controller = practiceSessionController
        if (session != null && controller != null) {
            val override = activePresetState.value.queued?.let { it.sessionId == session.id && it.stepIndex == null } == true
            val boundary = controller.onBarCompleted(session.id, clock.elapsed(), override) ?: return
            when {
                boundary.appliedStep -> {
                    val preset = boundary.session.currentStep.preset
                    activePresetTracker.applied(preset)
                    commitPracticePreset(preset)
                }
                boundary.pausedAtGoal -> _metronomeState.update { it.copy(playing = false) }
                override -> activePresetTracker.takePending(session.id, null)?.let { commitPracticePreset(it.preset) }
            }
            viewModelScope.launch { controller.persist(session.id) }
        } else {
            activePresetTracker.consumePendingAtBarBoundary()?.let(::commitPracticePreset)
        }
        if (_gradualTempoConfig.value != null) {
            incrementGradualTempo(barNumber)
        }
    }

    fun onLongPressConfirm() {
        hapticProvider.playConfirmHaptic()
    }

    fun hasStructuredPracticeConflict(): Boolean =
        practiceSessionState.value.session != null ||
            practiceTimerGoal.value != null ||
            gradualTempoConfig.value != null ||
            gapTrainerConfig.value != null

    fun startPracticeSet(practiceSet: PracticeSet, gig: Boolean = false) {
        if (!acceptPlaybackRequest()) return
        playbackFocus.cancelResume()
        val controller = practiceSessionController
        if (controller == null) {
            mutablePracticeSessionStartResults.tryEmit(PracticeSessionStartResult.PersistenceFailed)
            return
        }
        if (controller.state.value.session != null) {
            activePresetTracker.discardPending()
            pendingAfterSessionFinish = { startPracticeSet(practiceSet, gig) }
            viewModelScope.launch { controller.finish(PracticeSessionFinishReason.Replaced) }
            return
        }
        dismissPracticeTimer()
        stopGradualTempo()
        stopGapTrainer()
        viewModelScope.launch {
            val presets = practicePresetRepository.presets.first()
            if (applicationExitRequested) return@launch
            if (_metronomeState.value.playing) {
                suppressReviewForCurrentPause = true
                _metronomeState.update { it.copy(playing = false) }
                isPlaying.first { !it }
                timerPaused.first { it }
            }
            if (applicationExitRequested) return@launch
            val result = controller.start(practiceSet, presets, clock.elapsed(), gig)
            when (result) {
                is PracticeSessionStartResult.Started -> practiceSetRepository?.markStarted(practiceSet.id)
                else -> Unit
            }
            mutablePracticeSessionStartResults.emit(result)
        }
    }

    fun setAutoAdvance(enabled: Boolean) {
        practiceSessionController?.setAutoAdvance(enabled)
    }

    fun resumePracticeSession() {
        if (!acceptPlaybackRequest()) return
        viewModelScope.launch {
            if (!applicationExitRequested) practiceSessionController?.resume()
        }
    }

    fun cancelFailedFinish() {
        viewModelScope.launch {
            if (practiceSessionController?.cancelFailedFinish() == true) pendingAfterSessionFinish = null
        }
    }

    fun retryPracticeSessionPersistence() {
        viewModelScope.launch { practiceSessionController?.retryPersistence() }
    }

    fun previousPracticeStep() {
        viewModelScope.launch { practiceSessionController?.previous(_metronomeState.value.playing) }
    }

    fun nextPracticeStep() {
        viewModelScope.launch { practiceSessionController?.next(_metronomeState.value.playing) }
    }

    fun restartPracticeStep() {
        viewModelScope.launch { practiceSessionController?.restartCurrentStep(_metronomeState.value.playing) }
    }

    fun goToCuedStep() {
        viewModelScope.launch { practiceSessionController?.goNow(_metronomeState.value.playing) }
    }

    fun cancelCuedStep() {
        practiceSessionController?.cancelCue()
    }

    fun selectPracticeStep(index: Int) {
        viewModelScope.launch { practiceSessionController?.select(index, _metronomeState.value.playing) }
    }

    fun continueRecoveredSession() {
        viewModelScope.launch { practiceSessionController?.continueRecovered() }
    }

    fun restartPracticeSet() {
        viewModelScope.launch { practiceSessionController?.restartSet() }
    }

    fun togglePracticeSessionPlayback() {
        if (!acceptPlaybackRequest()) return
        viewModelScope.launch {
            if (applicationExitRequested) return@launch
            val session = practiceSessionState.value.session ?: return@launch
            if (session.playbackIntent == com.merkost.metronome.practiceSets.PracticePlaybackIntent.Running) {
                practiceSessionController?.pause()
            } else {
                practiceSessionController?.resume()
            }
        }
    }

    fun finishPracticeSession() {
        playbackFocus.cancelResume()
        activePresetTracker.discardPending()
        viewModelScope.launch {
            practiceSessionController?.finish(PracticeSessionFinishReason.Completed)
        }
    }

    fun replacePracticeSessionWithTimer(minutes: Int) {
        replacePracticeSession { startPracticeTimer(minutes) }
    }

    fun replacePracticeSessionWithTempoTrainer(config: GradualTempoConfig) {
        replacePracticeSession { startGradualTempo(config) }
    }

    fun replacePracticeSessionWithGapTrainer(config: GapTrainerConfig) {
        replacePracticeSession { startGapTrainer(config) }
    }

    private fun replacePracticeSession(action: () -> Unit) {
        val controller = practiceSessionController
        if (controller?.state?.value?.session == null) {
            action()
            return
        }
        activePresetTracker.discardPending()
        pendingAfterSessionFinish = action
        viewModelScope.launch { controller.finish(PracticeSessionFinishReason.Replaced) }
    }

    private suspend fun handlePracticeSessionCommand(
        command: PracticeSessionCommand,
        controller: PracticeSessionController,
    ) {
        when (command) {
            is PracticeSessionCommand.ApplyStep -> {
                val session = controller.state.value.session ?: return
                if (session.id != command.sessionId) return
                if (command.atBarBoundary && session.pendingStepIndex != command.index) return
                val preset = session.steps.getOrNull(command.index)?.preset ?: return
                if (command.atBarBoundary && _metronomeState.value.playing) {
                    activePresetTracker.pending(preset, session.id, command.index)
                } else {
                    activePresetTracker.applied(preset)
                    commitPracticePreset(preset)
                    controller.onStepApplied(command.index, session.id, clock.elapsed())
                }
            }
            PracticeSessionCommand.StartPlayback -> {
                if (!applicationExitRequested) _metronomeState.update { it.copy(playing = true) }
            }
            PracticeSessionCommand.PausePlayback -> {
                _metronomeState.update { it.copy(playing = false) }
                val session = controller.state.value.session
                if (!applicationExitRequested && session?.playbackIntent == PracticePlaybackIntent.Paused) {
                    session.pendingStepIndex?.let { pendingIndex ->
                        val preset = session.steps[pendingIndex].preset
                        activePresetTracker.applied(preset)
                        commitPracticePreset(preset)
                        controller.onStepApplied(pendingIndex, session.id, clock.elapsed())
                    }
                }
            }
            is PracticeSessionCommand.SessionFinished -> {
                activePresetTracker.discardPending()
                if (!recordPracticeCompletion(command, practiceSetRepository)) {
                    mutablePracticeCompletionEvents.emit(PracticeCompletionEvent.StorageFailure)
                }
                val replacement = pendingAfterSessionFinish
                pendingAfterSessionFinish = null
                if (command.reason == PracticeSessionFinishReason.Replaced) replacement?.invoke()
            }
        }
    }

    private fun markConfigurationEdited() {
        activePresetTracker.changed()
        viewModelScope.launch { practiceSessionController?.markCurrentStepEdited() }
    }

    fun retryOnboardingLoad() {
        if (onboardingLoadJob?.isActive == true || onboardingLoaded.value) return
        mutableOnboardingLoadError.value = null
        onboardingLoadJob = viewModelScope.launch {
            try {
                val setup = appDatastore.manualSetup.first()
                val complete = appDatastore.onboardingComplete.first()
                mutableOnboardingInitialSound.value = appDatastore.selectedSound.first()
                manualSetup.restore(setup)
                _metronomeState.update {
                    it.copy(
                        rhythm = setup.bpm,
                        timeSignature = setup.timeSignature,
                        beats = setup.beatsFor(setup.timeSignature),
                        subdivision = setup.subdivision,
                    )
                }
                mutableOnboardingVisible.value = !complete
                mutableOnboardingLoaded.value = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableOnboardingLoadError.value = UiText.of(Res.string.main_error_load_setup)
                return@launch
            }
            try {
                whatsNewCoordinator?.let { coordinator ->
                    if (coordinator.shouldShow() && !onboardingVisible.value) {
                        whatsNewVersion.value = coordinator.currentVersion()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                whatsNewVersion.value = null
            }
        }
    }

    init {
        retryOnboardingLoad()
        viewModelScope.launch {
            _metronomeState.map { it.playing }.distinctUntilChanged().collectLatest { playing ->
                if (!playing || audioOutputStatus === UnknownAudioOutputStatus) {
                    _noSoundHint.value = null
                    return@collectLatest
                }
                try {
                    while (true) {
                        _noSoundHint.value = noSoundHint(
                            playing = true,
                            mediaVolumeOff = audioOutputStatus.isMediaVolumeOff(),
                            clickVolume = clickVolume.value,
                        )
                        delay(1000)
                    }
                } finally {
                    _noSoundHint.value = null
                }
            }
        }
        viewModelScope.launch {
            gigSettingsUpdates.collect { settings ->
                gigSettings = settings
                val session = practiceSessionState.value.session
                if (session?.gig == true) _countInEnabled.value = settings.countsIn(session.currentStep.preset.countInEnabled)
            }
        }
        viewModelScope.launch { manualSetup.collect(::saveManualSetup) }
        viewModelScope.launch { startTimerCoroutine() }
        viewModelScope.launch {
            combine(
                appDatastore.countInEnabled.distinctUntilChanged(),
                practiceSessionState.map { it.session != null }.distinctUntilChanged(),
            ) { enabled, inSession -> enabled.takeUnless { inSession } }.collect { enabled ->
                if (enabled == null || practiceSessionState.value.session != null) return@collect
                _countInEnabled.value = enabled
                val active = activePresetState.value.active
                if (active != null && active.countInEnabled != enabled) {
                    activePresetTracker.changed()
                }
            }
        }
        practiceSessionController?.let { controller ->
            viewModelScope.launch {
                controller.recover()
                onboardingLoaded.first { it }
                controller.state.value.session?.currentStep?.preset?.let(::commitPracticePreset)
            }
            viewModelScope.launch {
                for (command in controller.commands) {
                    handlePracticeSessionCommand(command, controller)
                }
            }
        }
    }
}

sealed interface PracticeCompletionEvent {
    data object StorageFailure : PracticeCompletionEvent
}
