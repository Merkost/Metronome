package com.merkost.metronome.screens

import metronome.shared.generated.resources.practice_set_updated
import metronome.shared.generated.resources.practice_set_storage_failed
import metronome.shared.generated.resources.practice_set_saved
import metronome.shared.generated.resources.practice_set_name_too_long
import metronome.shared.generated.resources.practice_set_limit_reached
import metronome.shared.generated.resources.practice_set_deleted
import metronome.shared.generated.resources.practice_set_conflict
import metronome.shared.generated.resources.gig_options_title
import metronome.shared.generated.resources.gig_builder_song_required
import metronome.shared.generated.resources.gig_builder_name_required
import metronome.shared.generated.resources.gig_builder_locked
import com.merkost.metronome.viewModels.PracticeSetsViewModel
import com.merkost.metronome.viewModels.PracticeSetUiEvent
import com.merkost.metronome.ui.theme.StageTheme
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.practiceSets.PracticeSetValidationError
import com.merkost.metronome.platform.StageSystemBars
import com.merkost.metronome.model.AppDatastore
import com.merkost.metronome.gig.StageLook
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.TrendingDown
import com.composables.icons.lucide.TrendingUp
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.VolumeX
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.gig.GigSettingsStore
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppDialog
import com.merkost.metronome.components.AppSnackbarHost
import com.merkost.metronome.components.LocalSessionBackup
import com.merkost.metronome.components.MainButtonsRow
import com.merkost.metronome.components.MainShortcuts
import com.merkost.metronome.components.MetronomeBalls
import com.merkost.metronome.components.Pendulum
import com.merkost.metronome.components.PhraseBarCounter
import com.merkost.metronome.components.PracticeSessionStrip
import com.merkost.metronome.components.PresetNameDialog
import com.merkost.metronome.components.PresetSaveChoiceDialog
import com.merkost.metronome.components.StatusStrip
import com.merkost.metronome.components.StatusStripAction
import com.merkost.metronome.components.TempoControl
import com.merkost.metronome.components.showPracticeMessage
import com.merkost.metronome.engine.SoundPreviewController
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.NoSoundHint
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.beatFlashVisible
import com.merkost.metronome.model.gapClickResting
import com.merkost.metronome.model.gapStripState
import com.merkost.metronome.model.indicatorCrossfades
import com.merkost.metronome.model.indicatorStiffnessFor
import com.merkost.metronome.model.phraseBarLabel
import com.merkost.metronome.model.resolve
import com.merkost.metronome.model.tempoTrainerStripState
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LibraryParent
import com.merkost.metronome.navigation.LocalAppPresentation
import com.merkost.metronome.practiceSets.PracticeSessionStartResult
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.presets.toPresetDraft
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.BallSize
import com.merkost.metronome.ui.BallSizeCompact
import com.merkost.metronome.ui.CircleSize
import com.merkost.metronome.ui.desktopInstrumentKeys
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.pulseOnChange
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.viewModels.MetronomeViewModel
import com.merkost.metronome.viewModels.PracticeCompletionEvent
import com.merkost.metronome.viewModels.PracticePresetsViewModel
import com.merkost.metronome.viewModels.PresetUiEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.applies_next_bar
import metronome.shared.generated.resources.cancel
import metronome.shared.generated.resources.choose_save_action
import metronome.shared.generated.resources.create_preset
import metronome.shared.generated.resources.edited
import metronome.shared.generated.resources.main_preset_summary
import metronome.shared.generated.resources.main_reset_body
import metronome.shared.generated.resources.main_reset_confirm
import metronome.shared.generated.resources.main_reset_title
import metronome.shared.generated.resources.practice_completion_storage_failed
import metronome.shared.generated.resources.practice_set_start_invalid
import metronome.shared.generated.resources.practice_set_start_missing
import metronome.shared.generated.resources.practice_set_start_storage_failed
import metronome.shared.generated.resources.preset_deleted
import metronome.shared.generated.resources.preset_duplicated
import metronome.shared.generated.resources.preset_in_use
import metronome.shared.generated.resources.preset_invalid
import metronome.shared.generated.resources.preset_limit_reached
import metronome.shared.generated.resources.preset_saved
import metronome.shared.generated.resources.preset_storage_failed
import metronome.shared.generated.resources.preset_updated
import metronome.shared.generated.resources.strip_audio_unavailable
import metronome.shared.generated.resources.strip_audio_unavailable_description
import metronome.shared.generated.resources.strip_click_volume_description
import metronome.shared.generated.resources.strip_click_volume_off
import metronome.shared.generated.resources.strip_dismiss
import metronome.shared.generated.resources.strip_edit_gap_trainer
import metronome.shared.generated.resources.strip_edit_tempo_trainer
import metronome.shared.generated.resources.strip_media_volume_buttons_description
import metronome.shared.generated.resources.strip_media_volume_off
import metronome.shared.generated.resources.strip_media_volume_tappable_description
import metronome.shared.generated.resources.strip_open_settings
import metronome.shared.generated.resources.strip_open_settings_action
import metronome.shared.generated.resources.strip_preset_applied
import metronome.shared.generated.resources.strip_show_volume_controls
import metronome.shared.generated.resources.strip_stop_tempo_trainer
import metronome.shared.generated.resources.strip_tap_to_adjust
import metronome.shared.generated.resources.strip_tap_to_retry
import metronome.shared.generated.resources.strip_trainer_stopped
import metronome.shared.generated.resources.strip_try_again
import metronome.shared.generated.resources.strip_use_volume_buttons
import metronome.shared.generated.resources.structured_practice_replace_body
import metronome.shared.generated.resources.structured_practice_replace_confirm
import metronome.shared.generated.resources.structured_practice_replace_title
import metronome.shared.generated.resources.tempo_with_caption
import metronome.shared.generated.resources.trainer_gap_stop
import metronome.shared.generated.resources.trainer_phrase
import metronome.shared.generated.resources.trainer_step_next
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private sealed interface InstrumentSheet {
    data object Sound : InstrumentSheet
    data object Practice : InstrumentSheet
    data object ExactTempo : InstrumentSheet
    data object Rhythm : InstrumentSheet
    data object Phrase : InstrumentSheet
    data object Tempo : InstrumentSheet
    data class Gig(val confirmation: UiText? = null) : InstrumentSheet
    data object GigOptions : InstrumentSheet
    data class Tool(val tool: PracticeTool, val fromPractice: Boolean = false) : InstrumentSheet
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun MainScreen(
    returnTo: LibraryParent?,
    onReturned: () -> Unit,
    onSettingsClicked: () -> Unit,
    onPresetsClicked: (LibraryParent?) -> Unit,
    onPracticeSetsClicked: () -> Unit,
    onWarmUpClicked: () -> Unit,
) {
    val viewModel: MetronomeViewModel = koinInject()
    val presentation = LocalAppPresentation.current
    val desktop = presentation == AppPresentation.Desktop
    var musicStand by rememberSaveable { mutableStateOf(false) }
    val exitStand = { musicStand = false }
    if (musicStand) BackHandler(onBack = exitStand)
    val instrumentFocusRequester = remember { FocusRequester() }
    val practiceSessionState by viewModel.practiceSessionState.collectAsState()
    val currentSession = practiceSessionState.session
    val gigSettingsStore: GigSettingsStore = koinInject()
    val gigSettings by gigSettingsStore.settings.collectAsState(initial = null)
    var stageHidden by rememberSaveable(currentSession?.id) { mutableStateOf(false) }
    var stageLocked by rememberSaveable(currentSession?.id) { mutableStateOf<Boolean?>(null) }
    val gigStage = currentSession?.gig == true && !stageHidden && gigSettings != null
    val appDatastore: AppDatastore = koinInject()
    val palette by appDatastore.colorScheme.collectAsState(AppColorScheme.BLACKNWHITE)
    val stageLook = gigSettings?.look ?: StageLook.Theme
    val setlistViewModel: PracticeSetsViewModel = koinViewModel(key = "gigSetlists")
    val setlistState by setlistViewModel.uiState.collectAsState()
    var buildingSetlist by rememberSaveable { mutableStateOf(false) }
    val setlistEditor = setlistState.editor.takeIf { buildingSetlist && !gigStage }
    val gigScope = rememberCoroutineScope()
    LaunchedEffect(currentSession?.id, gigSettings != null) {
        if (stageLocked == null) gigSettings?.let { stageLocked = it.lockOnStart && !practiceSessionState.isRecovered }
    }
    val stageIsLocked = stageLocked == true && !practiceSessionState.isRecovered
    val exitGigStage = { if (!stageIsLocked) stageHidden = true }
    if (gigStage) BackHandler(onBack = exitGigStage)
    LaunchedEffect(desktop, musicStand, gigStage) {
        if (desktop && !gigStage) instrumentFocusRequester.requestFocus()
    }
    val desktopKeyboard = if (desktop && !gigStage && setlistEditor == null) {
        val step = currentSession?.takeIf { it.pendingStepIndex == null && !practiceSessionState.finishing }
        Modifier.desktopInstrumentKeys(
            presentation = presentation,
            onTogglePlayback = { viewModel.onPlayPauseClicked(viewModel.isPlaying.value) },
            onIncreaseTempo = { if (!musicStand) viewModel.onSliderValueIncreased() },
            onDecreaseTempo = { if (!musicStand) viewModel.onSliderValueDecreased() },
            onPreviousStep = if (step != null && step.targetStepIndex > 0) viewModel::previousPracticeStep else null,
            onNextStep = if (step != null && step.targetStepIndex < step.steps.lastIndex) viewModel::nextPracticeStep else null,
        ).focusRequester(instrumentFocusRequester).focusable()
    } else Modifier
    val presetsViewModel: PracticePresetsViewModel = koinViewModel()
    koinInject<com.merkost.metronome.engine.MetronomeEngine>()
    val colorFlash by viewModel.colorFlash.collectAsState()
    val metronomeState: MetronomeState by viewModel.metronomeState.collectAsState()
    val beats by remember(metronomeState.beats) {
        derivedStateOf { metronomeState.beats }
    }
    val isPlaying by viewModel.isPlaying.collectAsState()
    var confirmFinish by remember(currentSession?.id) { mutableStateOf(false) }
    val recentPracticeSet by viewModel.recentPracticeSet.collectAsState()
    val selectedIndex by viewModel.index.collectAsState()

    val whatsNewVersion by viewModel.whatsNewVersion.collectAsState()
    var bottomControlsBounds by remember { mutableStateOf<Rect?>(null) }
    val soundPreviewController: SoundPreviewController = koinInject()
    val selectedSound by viewModel.selectedSound.collectAsState()
    val previewSound by soundPreviewController.activeSound.collectAsState()
    val previewError by soundPreviewController.errorMessage.collectAsState()
    val clickVolume by viewModel.clickVolume.collectAsState()
    val soundSelectionError by viewModel.soundSelectionError.collectAsState()
    val stereoPan by viewModel.stereoPan.collectAsState()
    var sheet by remember { mutableStateOf<InstrumentSheet?>(null) }
    LaunchedEffect(returnTo) {
        when (returnTo) {
            LibraryParent.Practice -> sheet = InstrumentSheet.Practice
            LibraryParent.Tempo -> sheet = InstrumentSheet.Tempo
            null -> return@LaunchedEffect
        }
        onReturned()
    }
    val detail = sheet as? InstrumentSheet.Tool
    val backToPractice: (() -> Unit)? = if (detail?.fromPractice == true) {
        { sheet = InstrumentSheet.Practice }
    } else null
    var pendingSoundPreview by remember { mutableStateOf<Job?>(null) }
    val soundPreviewScope = rememberCoroutineScope()
    var showResetPracticeConfirmation by remember { mutableStateOf(false) }
    val practiceSetCount by viewModel.practiceSetCount.collectAsState()

    val practiceTimerGoal by viewModel.practiceTimerGoal.collectAsState()
    val practiceTimerRemaining by viewModel.practiceTimerRemaining.collectAsState()
    val lastTimerMinutes by viewModel.lastTimerMinutes.collectAsState()
    val totalPracticeTime by viewModel.totalPracticeTime.collectAsState()
    val todayPracticeTime by viewModel.todayPracticeTime.collectAsState()
    val practiceStreak by viewModel.practiceStreak.collectAsState()
    val practiceWeek by viewModel.practiceWeek.collectAsState()
    var pendingStructuredAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val practiceAgain: (PracticeSet) -> Unit = { set ->
        if (viewModel.hasStructuredPracticeConflict()) {
            pendingStructuredAction = { viewModel.startPracticeSet(set) }
        } else {
            viewModel.startPracticeSet(set)
        }
    }
    val presetsUiState by presetsViewModel.uiState.collectAsState()
    val startGig: (PracticeSet) -> Unit = { set ->
        if (viewModel.hasStructuredPracticeConflict()) {
            pendingStructuredAction = { viewModel.startPracticeSet(set, gig = true) }
        } else {
            viewModel.startPracticeSet(set, gig = true)
        }
    }
    val activePresetState by viewModel.activePresetState.collectAsState()
    val countInEnabled by viewModel.countInEnabled.collectAsState()
    val tempoDialEnabled by viewModel.tempoDialEnabled.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val sessionBackup = LocalSessionBackup.current
    var presetEditorDraft by remember { mutableStateOf<PracticePresetDraft?>(null) }
    var showPresetSaveChoice by remember { mutableStateOf(false) }
    LaunchedEffect(soundSelectionError) {
        soundSelectionError?.let { snackbarHostState.showSnackbar(it.resolve()) }
    }

    val gradualTempoConfig by viewModel.gradualTempoConfig.collectAsState()
    val gradualTempoCurrentBar by viewModel.gradualTempoCurrentBar.collectAsState()
    val lastTrainerConfig by viewModel.lastTrainerConfig.collectAsState()

    var lastShownTrainerConfig by remember { mutableStateOf(gradualTempoConfig) }
    LaunchedEffect(gradualTempoConfig) {
        gradualTempoConfig?.let { lastShownTrainerConfig = it }
    }

    val gapTrainerConfig by viewModel.gapTrainerConfig.collectAsState()
    val gapTrainerStartBar by viewModel.gapTrainerStartBar.collectAsState()
    val currentBar by viewModel.currentBar.collectAsState()
    val stopWhenTimerEnds by viewModel.stopWhenTimerEnds.collectAsState()
    val lastGapConfig by viewModel.lastGapConfig.collectAsState()
    var lastShownGapConfig by remember { mutableStateOf(gapTrainerConfig) }
    LaunchedEffect(gapTrainerConfig) {
        gapTrainerConfig?.let { lastShownGapConfig = it }
    }

    LaunchedEffect(sheet) {
        val isTimer = detail?.tool == PracticeTool.Timer
        val isTempo = sheet == InstrumentSheet.Tempo || detail?.tool == PracticeTool.TempoTrainer || detail?.tool == PracticeTool.GapTrainer
        viewModel.setTimerSheetVisible(isTimer)
        viewModel.setTempoSheetVisible(isTempo)
        viewModel.setCompanionSheetVisible(sheet != null && !isTimer && !isTempo)
    }
    LaunchedEffect(practiceSessionState.session?.id, detail?.tool) {
        if (detail?.tool == PracticeTool.Session && practiceSessionState.session == null) sheet = null
    }
    LaunchedEffect(Unit) {
        presetsViewModel.events.collect { event ->
            val message = when (event) {
                is PresetUiEvent.Saved -> {
                    viewModel.onPresetStored(event.preset)
                    getString(Res.string.preset_saved, event.preset.name)
                }
                is PresetUiEvent.Updated -> {
                    viewModel.onPresetStored(event.preset)
                    getString(Res.string.preset_updated, event.preset.name)
                }
                is PresetUiEvent.Duplicated -> getString(Res.string.preset_duplicated, event.preset.name)
                is PresetUiEvent.Deleted -> {
                    viewModel.onPresetDeleted(event.id)
                    getString(Res.string.preset_deleted, event.name)
                }
                is PresetUiEvent.InUse -> getString(Res.string.preset_in_use)
                PresetUiEvent.LimitReached -> getString(Res.string.preset_limit_reached)
                is PresetUiEvent.Invalid -> getString(Res.string.preset_invalid)
                PresetUiEvent.StorageFailure -> getString(Res.string.preset_storage_failed)
            }
            launch {
                snackbarHostState.showPracticeMessage(message, sessionBackup, event is PresetUiEvent.Saved || event is PresetUiEvent.Updated || event is PresetUiEvent.Duplicated)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.practiceSessionStartResults.collect { result ->
            when (result) {
                is PracticeSessionStartResult.Started -> Unit
                is PracticeSessionStartResult.MissingPreset -> snackbarHostState.showSnackbar(
                    getString(Res.string.practice_set_start_missing),
                )
                PracticeSessionStartResult.InvalidSet -> snackbarHostState.showSnackbar(
                    getString(Res.string.practice_set_start_invalid),
                )
                PracticeSessionStartResult.PersistenceFailed -> snackbarHostState.showSnackbar(
                    getString(Res.string.practice_set_start_storage_failed),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.practiceCompletionEvents.collect { event ->
            when (event) {
                PracticeCompletionEvent.StorageFailure -> snackbarHostState.showSnackbar(
                    getString(Res.string.practice_completion_storage_failed),
                )
            }
        }
    }

    val keepScreenAwake by viewModel.keepScreenAwake.collectAsState()
    val countInRemaining by viewModel.countInRemaining.collectAsState()
    val practiceTimerStoppedPlayback by viewModel.practiceTimerStoppedPlayback.collectAsState()
    val tempoTrainerStoppedNotice by viewModel.tempoTrainerStoppedNotice.collectAsState()
    val training = gradualTempoConfig != null || gapTrainerConfig != null || tempoTrainerStoppedNotice
    val toolsInHeader = currentSession != null || training
    val noSoundHint by viewModel.noSoundHint.collectAsState()
    val audioUnavailable by viewModel.audioUnavailable.collectAsState()
    LaunchedEffect(musicStand, audioUnavailable, practiceSessionState.persistenceWarning) {
        if (audioUnavailable || practiceSessionState.persistenceWarning) exitStand()
        if (audioUnavailable) {
            stageLocked = false
            stageHidden = true
        }
    }
    val clickResting = gapClickResting(
        gapActive = gapTrainerConfig != null,
        currentBar = currentBar,
        startBar = gapTrainerStartBar,
        muted = viewModel.isGapBarMuted(currentBar),
        isPlaying = isPlaying,
        countInRemaining = countInRemaining,
    )
    var lastNoSoundHint by remember { mutableStateOf<NoSoundHint?>(null) }
    LaunchedEffect(noSoundHint) { noSoundHint?.let { lastNoSoundHint = it } }
    val phraseLength by viewModel.phraseLength.collectAsState()

    val beatIndicatorSpec = remember(metronomeState.rhythm) {
        SpringSpec<Float>(dampingRatio = 0.94f, stiffness = indicatorStiffnessFor(metronomeState.rhythm))
    }

    val boxColorAnimation = remember { Animatable(0f) }

    val reducedMotion = isAppMotionReduced()
    if (colorFlash) {
        LaunchedEffect(selectedIndex) {
            if (beatFlashVisible(colorFlash, metronomeState.playing, reducedMotion, metronomeState.rhythm, selectedIndex, metronomeState.beats.size)) {
                boxColorAnimation.animateTo(0.28f, AppAnimations.quick())
                boxColorAnimation.animateTo(0f, AppAnimations.standard())
            } else {
                boxColorAnimation.animateTo(0f, AppAnimations.standard())
            }
        }
    }
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Escape && event.type == KeyEventType.KeyUp && (musicStand || gigStage)) {
                    if (musicStand) exitStand() else exitGigStage()
                    true
                } else false
            }
            .then(desktopKeyboard)
            .then(if (!desktop && ((isPlaying && keepScreenAwake) || (gigStage && gigSettings?.keepScreenAwake == true))) Modifier.keepScreenOn() else Modifier)
    ) {
        StageTheme(if (gigStage) stageLook else StageLook.Theme, palette) {
        if (gigStage && stageLook != StageLook.Theme) StageSystemBars(dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f)
        Scaffold(
            snackbarHost = { AppSnackbarHost(snackbarHostState) },
        ) {
            if (gigStage) {
                GigStage(
                    state = GigStageState(
                        metronome = metronomeState,
                        practice = practiceSessionState,
                        settings = gigSettings ?: GigSettings(),
                        beatIndex = selectedIndex,
                        countIn = countInRemaining,
                        countInEnabled = countInEnabled,
                        palette = palette,
                        mobile = !desktop,
                    ),
                    locked = stageIsLocked,
                    onLockedChange = { stageLocked = it },
                    actions = GigStageActions(
                        onExit = exitGigStage,
                        onTogglePlayback = { viewModel.onPlayPauseClicked(isPlaying) },
                        onPrevious = viewModel::previousPracticeStep,
                        onNext = viewModel::nextPracticeStep,
                        onGoNow = viewModel::goToCuedStep,
                        onCancelCue = viewModel::cancelCuedStep,
                        onSelect = viewModel::selectPracticeStep,
                        onFinish = { confirmFinish = true },
                        onContinue = viewModel::continueRecoveredSession,
                        onRestartSet = viewModel::restartPracticeSet,
                        onRetryStorage = viewModel::retryPracticeSessionPersistence,
                        onSettings = { changed -> gigScope.launch { gigSettingsStore.update { changed } } },
                    ),
                    modifier = Modifier.padding(it),
                )
                return@Scaffold
            }
            if (setlistEditor != null) {
                DisposableEffect(Unit) {
                    viewModel.pauseForPresetManagement()
                    viewModel.setPresetManagementVisible(true)
                    onDispose { viewModel.setPresetManagementVisible(false) }
                }
                GigSetlistBuilder(
                    editor = setlistEditor,
                    presets = setlistState.presets,
                    actions = SetlistBuilderActions(
                        onName = setlistViewModel::setName,
                        onSaveSong = setlistViewModel::saveSong,
                        onAddSongs = setlistViewModel::addSongs,
                        onRemoveSong = setlistViewModel::removeStep,
                        onMoveSong = setlistViewModel::moveStep,
                        onSave = setlistViewModel::save,
                        onDelete = setlistViewModel::delete,
                        onClose = {
                            setlistViewModel.cancelEditing()
                            buildingSetlist = false
                            sheet = InstrumentSheet.Gig()
                        },
                    ),
                    modifier = Modifier.padding(it),
                )
                return@Scaffold
            }
            if (musicStand) {
                MusicStand(
                    state = MusicStandState(
                        metronome = metronomeState,
                        beatIndex = selectedIndex,
                        countIn = countInRemaining,
                        gap = gapTrainerConfig?.let { config ->
                            gapStripState(config, currentBar, gapTrainerStartBar, viewModel.isGapBarMuted(currentBar), isPlaying, countInRemaining).title
                        },
                        resting = clickResting,
                        timerMillis = practiceTimerRemaining.takeIf { practiceTimerGoal != null },
                        practice = practiceSessionState,
                        trainer = gradualTempoConfig,
                    ),
                    onExit = exitStand,
                    onTogglePlayback = { viewModel.onPlayPauseClicked(isPlaying) },
                    onPrevious = if (currentSession != null) viewModel::previousPracticeStep else viewModel::stepTempoTrainerBack,
                    onNext = if (currentSession != null) viewModel::nextPracticeStep else viewModel::stepTempoTrainerForward,
                    modifier = Modifier.padding(it),
                )
                return@Scaffold
            }
            InstrumentLayout(
                modifier = Modifier.padding(it),
                topBar = {
                    InstrumentHeader(
                        sessionName = currentSession?.setName,
                        meter = metronomeState.timeSignature.label,
                        desktop = desktop,
                        toolsInHeader = toolsInHeader,
                        onRhythm = { sheet = InstrumentSheet.Rhythm },
                        onPractice = { sheet = InstrumentSheet.Practice },
                        onSound = { sheet = InstrumentSheet.Sound },
                        onPresets = { onPresetsClicked(null) },
                        onSettings = onSettingsClicked,
                    )
                },
                beats = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacingSmall / 2),
                    ) {
                        AnimatedVisibility(
                            visible = audioUnavailable,
                            enter = AppAnimations.expandEnter,
                            exit = AppAnimations.shrinkExit,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        ) {
                            StatusStrip(
                                icon = Lucide.VolumeX,
                                title = stringResource(Res.string.strip_audio_unavailable),
                                caption = stringResource(Res.string.strip_tap_to_retry),
                                progress = 0f,
                                accent = MaterialTheme.colorScheme.error,
                                description = stringResource(Res.string.strip_audio_unavailable_description),
                                onClickLabel = stringResource(Res.string.strip_try_again),
                                stopLabel = stringResource(Res.string.strip_dismiss),
                                onClick = { viewModel.onPlayPauseClicked(false) },
                                onStop = viewModel::dismissAudioUnavailable,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }

                        AnimatedVisibility(
                            visible = noSoundHint != null,
                            enter = AppAnimations.expandEnter,
                            exit = AppAnimations.shrinkExit,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        ) {
                            val hint = noSoundHint ?: lastNoSoundHint
                            if (hint != null) {
                                val mediaOff = hint == NoSoundHint.MEDIA_VOLUME_OFF
                                val tappable = !mediaOff || viewModel.canShowVolumeControls
                                StatusStrip(
                                    icon = Lucide.VolumeX,
                                    title = stringResource(if (mediaOff) Res.string.strip_media_volume_off else Res.string.strip_click_volume_off),
                                    caption = when {
                                        !mediaOff -> stringResource(Res.string.strip_open_settings)
                                        tappable -> stringResource(Res.string.strip_tap_to_adjust)
                                        else -> stringResource(Res.string.strip_use_volume_buttons)
                                    },
                                    progress = 0f,
                                    accent = MaterialTheme.colorScheme.error,
                                    description = when {
                                        !mediaOff -> stringResource(Res.string.strip_click_volume_description)
                                        tappable -> stringResource(Res.string.strip_media_volume_tappable_description)
                                        else -> stringResource(Res.string.strip_media_volume_buttons_description)
                                    },
                                    onClickLabel = stringResource(if (mediaOff) Res.string.strip_show_volume_controls else Res.string.strip_open_settings_action),
                                    onClick = when {
                                        !mediaOff -> onSettingsClicked
                                        tappable -> viewModel::showVolumeControls
                                        else -> null
                                    },
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }

                        val beatDisplayStyle by viewModel.beatDisplayStyle.collectAsState()
                        AnimatedContent(
                            targetState = beatDisplayStyle,
                            transitionSpec = { AppAnimations.fadeScaleTransform },
                            label = "beatDisplay",
                            modifier = Modifier.fillMaxWidth(),
                        ) { style ->
                            when (style) {
                                BeatDisplayStyle.PENDULUM -> {
                                    val beatClock by viewModel.beatClock.collectAsState()
                                    Pendulum(
                                        selectedIndex = selectedIndex,
                                        beats = beats,
                                        isPlaying = isPlaying,
                                        intervalMs = metronomeState.interval,
                                        beatPulse = beatClock.pulse,
                                    )
                                }

                                BeatDisplayStyle.DOTS, BeatDisplayStyle.NUMBERS -> {
                                    val compactBalls = beats.size > 5
                                    val ballSpacing = if (compactBalls) spacingSmall else spacingLarge
                                    val ballSize = if (compactBalls) BallSizeCompact else BallSize
                                    val indicatorSize = minOf(CircleSize, ballSize + ballSpacing)
                                    MetronomeBalls(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateContentSize(AppAnimations.emphasized())
                                            .padding(horizontal = if (beats.size >= 6) 0.dp else horizontalPadding),
                                        selectedIndex = selectedIndex,
                                        beats = beats,
                                        isPlaying = isPlaying,
                                        animSpec = beatIndicatorSpec,
                                        beatPulse = viewModel.beatClock.collectAsState().value.pulse,
                                        crossfade = indicatorCrossfades(metronomeState.rhythm),
                                        arrangementSpacing = ballSpacing,
                                        indicatorSize = indicatorSize,
                                        ballSize = ballSize,
                                        numbered = style == BeatDisplayStyle.NUMBERS,
                                        onBallClicked = viewModel::onBallClicked,
                                        onSetBeat = viewModel::setBeat,
                                    )
                                }
                            }
                        }
                        if (phraseLength != 0) {
                            PhraseBarCounter(
                                label = phraseBarLabel(currentBar, phraseLength, isPlaying, countInRemaining),
                                phraseLength = phraseLength,
                                onClick = {
                                    sheet = InstrumentSheet.Phrase
                                },
                            )
                        }
                        val presetStatus = if (practiceSessionState.session != null) null else activePresetState.pending?.let {
                            "${it.name} · ${stringResource(Res.string.applies_next_bar)}"
                        } ?: activePresetState.active?.let {
                            if (activePresetState.isEdited) {
                                "${it.name} · ${stringResource(Res.string.edited)}"
                            } else {
                                it.name
                            }
                        }
                        AnimatedVisibility(
                            visible = presetStatus != null,
                            enter = AppAnimations.expandEnter,
                            exit = AppAnimations.shrinkExit,
                        ) {
                            TextButton(
                                onClick = {
                                    sheet = InstrumentSheet.Tempo
                                }
                            ) {
                                Text(
                                    text = presetStatus.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                tempo = {
                    TempoControl(
                        dial = tempoDialEnabled,
                        state = metronomeState,
                        countIn = countInRemaining,
                        resting = clickResting,
                        onTempoChange = viewModel::onSliderValueChanged,
                        onExactTempo = { sheet = InstrumentSheet.ExactTempo },
                        onOptions = {
                            sheet = InstrumentSheet.Tempo
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                shortcuts = { availableHeight ->
                    if (currentSession != null) {
                        Column(
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(spacingSmall),
                        ) {
                            if (practiceSessionState.persistenceWarning && !practiceSessionState.finishing) {
                                SessionStorageWarning(onRetry = viewModel::retryPracticeSessionPersistence)
                            }
                            if (currentSession.gig) {
                                GigSessionStrip(
                                    session = currentSession,
                                    onPrevious = viewModel::previousPracticeStep,
                                    onNext = viewModel::nextPracticeStep,
                                    onFinish = { confirmFinish = true },
                                    onGoNow = viewModel::goToCuedStep,
                                    onCancelCue = viewModel::cancelCuedStep,
                                    onReturn = { stageHidden = false },
                                )
                            } else PracticeSessionStrip(
                                session = currentSession,
                                isRecovered = practiceSessionState.isRecovered,
                                autoAdvance = practiceSessionState.autoAdvance,
                                onPrevious = viewModel::previousPracticeStep,
                                onNext = viewModel::nextPracticeStep,
                                onFinish = { confirmFinish = true },
                                onOpen = { sheet = InstrumentSheet.Tool(PracticeTool.Session) },
                            )
                        }
                    } else if (training) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(spacingSmall),
                        ) {
                            AnimatedVisibility(
                                visible = tempoTrainerStoppedNotice && gradualTempoConfig == null,
                                enter = AppAnimations.expandEnter,
                                exit = AppAnimations.shrinkExit,
                                modifier = Modifier.padding(horizontal = horizontalPadding)
                            ) {
                                StatusStrip(
                                    icon = Lucide.TrendingUp,
                                    title = stringResource(Res.string.strip_trainer_stopped),
                                    caption = stringResource(Res.string.strip_preset_applied),
                                    progress = 0f,
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    onClick = {
                                        sheet = InstrumentSheet.Tool(PracticeTool.TempoTrainer)
                                    },
                                )
                            }

                            AnimatedVisibility(
                                visible = gradualTempoConfig != null,
                                enter = AppAnimations.expandEnter,
                                exit = AppAnimations.shrinkExit,
                                modifier = Modifier.padding(horizontal = horizontalPadding)
                            ) {
                                val config = gradualTempoConfig ?: lastShownTrainerConfig
                                if (config != null) {
                                    val strip = tempoTrainerStripState(
                                        config = config,
                                        bpm = metronomeState.rhythm,
                                        trainerBar = gradualTempoCurrentBar,
                                        isPlaying = isPlaying,
                                        gapRunning = gapTrainerConfig != null,
                                    )
                                    val manual = config.stepMode == TempoStepMode.MANUAL &&
                                        !config.isComplete(metronomeState.rhythm)
                                    StatusStrip(
                                        icon = if (config.ascending) {
                                            Lucide.TrendingUp
                                        } else {
                                            Lucide.TrendingDown
                                        },
                                        title = strip.title.asString(),
                                        caption = strip.caption.asString(),
                                        progress = strip.progress,
                                        description = strip.description.asString(),
                                        onClickLabel = stringResource(Res.string.strip_edit_tempo_trainer),
                                        stopLabel = stringResource(Res.string.strip_stop_tempo_trainer),
                                        action = if (manual) {
                                            StatusStripAction(
                                                icon = if (config.ascending) Lucide.ChevronUp else Lucide.ChevronDown,
                                                label = stringResource(Res.string.trainer_step_next),
                                                onClick = viewModel::stepTempoTrainerForward,
                                            )
                                        } else {
                                            null
                                        },
                                        accent = MaterialTheme.colorScheme.tertiary,
                                        onClick = {
                                            sheet = InstrumentSheet.Tool(PracticeTool.TempoTrainer)
                                        },
                                        onStop = { viewModel.stopGradualTempo() },
                                        titleModifier = Modifier.pulseOnChange(metronomeState.rhythm),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = gapTrainerConfig != null,
                                enter = AppAnimations.expandEnter,
                                exit = AppAnimations.shrinkExit,
                                modifier = Modifier.padding(horizontal = horizontalPadding)
                            ) {
                                val config = gapTrainerConfig ?: lastShownGapConfig
                                if (config != null) {
                                    val strip = gapStripState(
                                        config = config,
                                        currentBar = currentBar,
                                        startBar = gapTrainerStartBar,
                                        muted = viewModel.isGapBarMuted(currentBar),
                                        isPlaying = isPlaying,
                                        countInRemaining = countInRemaining,
                                    )
                                    StatusStrip(
                                        icon = if (strip.muted) Lucide.VolumeX else Lucide.Volume2,
                                        title = strip.title.asString(),
                                        caption = strip.caption.asString(),
                                        progress = strip.progress,
                                        description = strip.description.asString(),
                                        onClickLabel = stringResource(Res.string.strip_edit_gap_trainer),
                                        stopLabel = stringResource(Res.string.trainer_gap_stop),
                                        accent = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            sheet = InstrumentSheet.Tool(PracticeTool.GapTrainer)
                                        },
                                        onStop = { viewModel.stopGapTrainer() },
                                        titleModifier = Modifier.pulseOnChange(currentBar),
                                    )
                                }
                            }
                        }
                    } else {
                        MainShortcuts(
                            selectedSound = selectedSound,
                            availableHeight = availableHeight,
                            onPractice = { sheet = InstrumentSheet.Practice },
                            onSound = { sheet = InstrumentSheet.Sound },
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                },
                transport = {
                    Column(
                        modifier = Modifier
                            .padding(vertical = spacingSmall)
                            .onGloballyPositioned { coordinates ->
                                bottomControlsBounds = coordinates.boundsInRoot()
                            },
                        verticalArrangement = Arrangement.spacedBy(spacingSmall)
                    ) {
                        MainButtonsRow(
                            Modifier.padding(horizontal = horizontalPadding),
                            isPlaying = isPlaying,
                            stopWatchState = metronomeState.stopWatchState,
                            timerGoal = practiceTimerGoal,
                            timerRemaining = practiceTimerRemaining,
                            barStart = if (selectedIndex == 0) viewModel.beatClock.collectAsState().value.pulse else null,
                            onPlayPause = viewModel::onPlayPauseClicked,
                            onTempoTap = viewModel::onTempoTap,
                            onTimerClick = { sheet = InstrumentSheet.Tool(PracticeTool.Timer) }
                        )
                    }
                },
            )
        }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val flashBottom = if (musicStand) size.height else bottomControlsBounds?.top ?: size.height
                    drawRect(
                        color = primaryColor,
                        size = size.copy(height = flashBottom.coerceIn(0f, size.height)),
                        alpha = boxColorAnimation.value.coerceIn(0f, 0.5f)
                    )
                }
        )

    }

    if (whatsNewVersion != null) {
        WhatsNewSheet(onDismiss = viewModel::onWhatsNewDismissed)
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingSoundPreview?.cancel()
            soundPreviewController.stop()
            viewModel.setTimerSheetVisible(false)
            viewModel.setTempoSheetVisible(false)
            viewModel.setCompanionSheetVisible(false)
        }
    }

    if (sheet == InstrumentSheet.Sound) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, soundPreviewController) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    pendingSoundPreview?.cancel()
                    soundPreviewController.stop()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                pendingSoundPreview?.cancel()
                soundPreviewController.stop()
            }
        }
        SoundPickerSheet(
            selectedSound = selectedSound,
            previewSound = previewSound,
            onSelect = {
                pendingSoundPreview?.cancel()
                soundPreviewController.stop()
                viewModel.onSoundSelected(it)
            },
            onPreview = { sound ->
                pendingSoundPreview?.cancel()
                if (previewSound == sound) soundPreviewController.stop()
                else {
                    pendingSoundPreview = soundPreviewScope.launch {
                        val paused = viewModel.pauseForSoundPreview()
                        if (paused && sheet == InstrumentSheet.Sound && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            soundPreviewController.preview(sound, volume = clickVolume, pan = stereoPan)
                        }
                    }
                }
            },
            onDismiss = {
                pendingSoundPreview?.cancel()
                soundPreviewController.stop()
                sheet = null
            },
            errorMessage = previewError,
        )
    }

    if (sheet == InstrumentSheet.Practice) {
        PracticeHubSheet(
            state = PracticeHubState(
                presetCount = presetsUiState.presets.size,
                setCount = practiceSetCount,
                timerMinutes = practiceTimerGoal?.let { (it / 60_000L).toInt() } ?: lastTimerMinutes,
                todayMillis = todayPracticeTime,
                recent = recentPracticeSet,
                session = currentSession,
                timerActive = practiceTimerGoal != null,
                tempoActive = gradualTempoConfig != null,
                gapActive = gapTrainerConfig != null,
                gigActive = currentSession?.gig == true,
            ),
            onDismiss = { action ->
                sheet = (action as? PracticeTool)?.let { InstrumentSheet.Tool(it, fromPractice = true) }
                when (action) {
                    PracticeHubAction.Gig -> if (currentSession?.gig == true) stageHidden = false else sheet = InstrumentSheet.Gig()
                    PracticeHubAction.MusicStand -> musicStand = true
                    PracticeHubAction.Presets -> onPresetsClicked(LibraryParent.Practice)
                    PracticeHubAction.Sets -> onPracticeSetsClicked()
                    PracticeHubAction.WarmUp -> onWarmUpClicked()
                    is PracticeHubAction.Again -> practiceAgain(action.set)
                    is PracticeTool, null -> Unit
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        setlistViewModel.events.collectLatest { event ->
            val message = gigSetlistMessage(event)
            if (event is PracticeSetUiEvent.Saved || event is PracticeSetUiEvent.Updated || event is PracticeSetUiEvent.Deleted) {
                setlistViewModel.cancelEditing()
                buildingSetlist = false
                sheet = InstrumentSheet.Gig(message)
            } else {
                snackbarHostState.showSnackbar(message.resolve())
            }
        }
    }

    if (sheet == InstrumentSheet.GigOptions) {
        AppBottomSheet(stringResource(Res.string.gig_options_title), onDismiss = { sheet = InstrumentSheet.Gig() }) {
            GigStageOptionsContent(
                settings = gigSettings ?: GigSettings(),
                palette = palette,
                mobile = !desktop,
                onChange = { changed -> gigScope.launch { gigSettingsStore.update { changed } } },
            )
        }
    }

    val gigPicker = sheet as? InstrumentSheet.Gig
    if (gigPicker != null) {
        val gigSets by viewModel.practiceSets.collectAsState()
        GigSetlistSheet(
            sets = gigSets,
            presets = presetsUiState.presets,
            confirmation = gigPicker.confirmation,
            onDismiss = { action ->
                sheet = null
                when (action) {
                    is GigPickerAction.Start -> startGig(action.set)
                    GigPickerAction.Create -> {
                        setlistViewModel.beginCreate(songs = true)
                        buildingSetlist = true
                    }
                    is GigPickerAction.Edit -> {
                        setlistViewModel.beginEdit(action.set.id, songs = true)
                        buildingSetlist = true
                    }
                    GigPickerAction.Customize -> sheet = InstrumentSheet.GigOptions
                    null -> Unit
                }
            },
        )
    }

    if (sheet == InstrumentSheet.Phrase) {
        AppBottomSheet(stringResource(Res.string.trainer_phrase), onDismiss = { sheet = null }) {
            PhraseSectionContent(phraseLength, viewModel::onPhraseLengthChanged)
        }
    }

    if (sheet == InstrumentSheet.ExactTempo) {
        ExactTempoSheet(
            currentBpm = metronomeState.rhythm,
            onApply = { viewModel.onSliderValueChanged(it.toFloat()) },
            onDismiss = { sheet = null },
        )
    }

    if (sheet == InstrumentSheet.Rhythm) {
        RhythmSheet(
            state = metronomeState,
            selectedIndex = selectedIndex,
            countInEnabled = countInEnabled,
            onCountInChanged = viewModel::onCountInChanged,
            inPracticeSession = currentSession != null,
            onTimeSignatureChanged = viewModel::onTimeSignatureChanged,
            onSubdivisionChanged = viewModel::onSubdivisionChanged,
            onBeatChanged = viewModel::onBallClicked,
            onPatternChanged = viewModel::setBeatPattern,
            phraseLength = phraseLength,
            onPhraseLengthChanged = viewModel::onPhraseLengthChanged,
            onDismiss = { sheet = null },
        )
    }

    if (detail?.tool == PracticeTool.Data) {
        SettingsPracticeSheet(
            onBack = backToPractice,
            todayTime = todayPracticeTime,
            week = practiceWeek,
            totalTime = totalPracticeTime,
            practiceStreak = practiceStreak,
            playing = isPlaying,
            onReset = { showResetPracticeConfirmation = true },
            onDismiss = { sheet = null },
        )
    }

    if (showResetPracticeConfirmation) {
        AppDialog(
            title = stringResource(Res.string.main_reset_title),
            text = stringResource(Res.string.main_reset_body),
            confirmLabel = stringResource(Res.string.main_reset_confirm),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                viewModel.resetPracticeStatistics()
                showResetPracticeConfirmation = false
            },
            onDismiss = { showResetPracticeConfirmation = false },
        )
    }

    if (detail?.tool == PracticeTool.Timer) {
        PracticeTimerSheet(
            onBack = backToPractice,
            isPlaying = isPlaying,
            timerGoal = practiceTimerGoal,
            timerRemaining = practiceTimerRemaining,
            lastTimerMinutes = lastTimerMinutes,
            todayPracticeTime = todayPracticeTime,
            practiceStreak = practiceStreak,
            practiceWeek = practiceWeek,
            totalPracticeTime = totalPracticeTime,
            stopWhenTimerEnds = stopWhenTimerEnds,
            onStopWhenTimerEndsChange = viewModel::onStopWhenTimerEndsChanged,
            stoppedPlayback = practiceTimerStoppedPlayback,
            onStart = { minutes ->
                if (practiceSessionState.session != null) {
                    pendingStructuredAction = { viewModel.replacePracticeSessionWithTimer(minutes) }
                } else {
                    viewModel.startPracticeTimer(minutes)
                }
            },
            onExtend = viewModel::extendPracticeTimer,
            onRestart = viewModel::restartPracticeTimer,
            onStop = { viewModel.dismissPracticeTimer() },
            onDismiss = { sheet = null },
        )
    }

    if (sheet == InstrumentSheet.Tempo) {
        val setupName = stringResource(Res.string.tempo_with_caption, metronomeState.rhythm, metronomeState.timeSignature.label)
        TempoSheet(
            choices = TempoChoices(
                bpm = metronomeState.rhythm,
                favourites = presetsUiState.favourites,
                recents = presetsUiState.recents,
                active = activePresetState,
            ),
            onTempo = { viewModel.onSliderValueChanged(it.toFloat()) },
            onApply = viewModel::applyPracticePreset,
            onSave = {
                presetEditorDraft = metronomeState.toPresetDraft(countInEnabled, setupName)
                showPresetSaveChoice = activePresetState.active != null && activePresetState.isEdited
            },
            onManage = { onPresetsClicked(LibraryParent.Tempo) },
            onDismiss = { sheet = null },
        )
    }

    if (detail?.tool == PracticeTool.TempoTrainer) {
        TempoTrainerSheet(
            currentBpm = metronomeState.rhythm,
            beatsPerBar = beats.size,
            isPlaying = isPlaying,
            activeConfig = gradualTempoConfig,
            currentBar = gradualTempoCurrentBar,
            lastConfig = lastTrainerConfig,
            activeGapConfig = gapTrainerConfig,
            onBack = backToPractice,
            onStepTrainerForward = viewModel::stepTempoTrainerForward,
            onStepTrainerBack = viewModel::stepTempoTrainerBack,
            onStartTrainer = { config ->
                if (practiceSessionState.session != null) {
                    pendingStructuredAction = { viewModel.replacePracticeSessionWithTempoTrainer(config) }
                } else {
                    viewModel.startGradualTempo(config)
                }
            },
            onStopTrainer = viewModel::stopGradualTempo,
            onDismiss = { sheet = null },
        )
    }

    if (detail?.tool == PracticeTool.GapTrainer) {
        GapTrainerSheet(
            isPlaying = isPlaying,
            activeGapConfig = gapTrainerConfig,
            lastGapConfig = lastGapConfig,
            onBack = backToPractice,
            onStartGapTrainer = { config ->
                if (practiceSessionState.session != null) {
                    pendingStructuredAction = { viewModel.replacePracticeSessionWithGapTrainer(config) }
                } else {
                    viewModel.startGapTrainer(config)
                }
            },
            onUpdateGapTrainer = viewModel::updateGapTrainer,
            onStopGapTrainer = viewModel::stopGapTrainer,
            onDismiss = { sheet = null },
        )
    }

    if (confirmFinish && currentSession != null) {
        FinishSessionDialog(
            session = currentSession,
            onFinish = {
                confirmFinish = false
                viewModel.finishPracticeSession()
            },
            onDismiss = { confirmFinish = false },
        )
    }

    if (detail?.tool == PracticeTool.Session) {
        practiceSessionState.session?.let { session ->
            PracticeSessionSheet(
                onBack = backToPractice,
                session = session,
                isRecovered = practiceSessionState.isRecovered,
                onPrevious = viewModel::previousPracticeStep,
                onTogglePlayback = viewModel::togglePracticeSessionPlayback,
                onNext = viewModel::nextPracticeStep,
                onRestart = viewModel::restartPracticeStep,
                onFinish = viewModel::finishPracticeSession,
                autoAdvance = practiceSessionState.autoAdvance,
                onAutoAdvance = viewModel::setAutoAdvance,
                onDismiss = { sheet = null },
            )
        }
    }

    pendingStructuredAction?.let { action ->
        AppDialog(
            title = stringResource(Res.string.structured_practice_replace_title),
            text = stringResource(Res.string.structured_practice_replace_body),
            confirmLabel = stringResource(Res.string.structured_practice_replace_confirm),
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                pendingStructuredAction = null
                action()
            },
            onDismiss = { pendingStructuredAction = null },
        )
    }

    if (showPresetSaveChoice) {
        val active = activePresetState.active
        val draft = presetEditorDraft
        if (active != null && draft != null) {
            PresetSaveChoiceDialog(
                presetName = active.name,
                message = stringResource(Res.string.choose_save_action),
                onUpdate = {
                    presetsViewModel.update(active.id, draft.copy(name = active.name))
                    showPresetSaveChoice = false
                    presetEditorDraft = null
                },
                onSaveAsNew = {
                    showPresetSaveChoice = false
                },
                onDismiss = {
                    showPresetSaveChoice = false
                    presetEditorDraft = null
                },
            )
        }
    } else {
        presetEditorDraft?.let { draft ->
            PresetNameDialog(
                title = stringResource(Res.string.create_preset),
                initialName = draft.name,
                summary = draft.run { stringResource(Res.string.main_preset_summary, bpm, timeSignature.label, stringResource(subdivision.labelRes)) },
                error = null,
                onConfirm = { name ->
                    presetsViewModel.create(draft.copy(name = name))
                    presetEditorDraft = null
                },
                onDismiss = { presetEditorDraft = null },
            )
        }
    }
}

private fun gigSetlistMessage(event: PracticeSetUiEvent): UiText = when (event) {
    is PracticeSetUiEvent.Saved -> UiText.of(Res.string.practice_set_saved, event.practiceSet.name)
    is PracticeSetUiEvent.Updated -> UiText.of(Res.string.practice_set_updated, event.practiceSet.name)
    is PracticeSetUiEvent.Deleted -> UiText.of(Res.string.practice_set_deleted, event.name)
    is PracticeSetUiEvent.Invalid -> UiText.of(
        when (event.error) {
            PracticeSetValidationError.EMPTY_NAME -> Res.string.gig_builder_name_required
            PracticeSetValidationError.EMPTY_STEPS -> Res.string.gig_builder_song_required
            PracticeSetValidationError.NAME_TOO_LONG -> Res.string.practice_set_name_too_long
            else -> Res.string.practice_set_storage_failed
        },
    )
    PracticeSetUiEvent.ActiveSetLocked -> UiText.of(Res.string.gig_builder_locked)
    PracticeSetUiEvent.LimitReached -> UiText.of(Res.string.practice_set_limit_reached)
    PracticeSetUiEvent.PresetLimitReached -> UiText.of(Res.string.preset_limit_reached)
    PracticeSetUiEvent.Conflict -> UiText.of(Res.string.practice_set_conflict)
    PracticeSetUiEvent.StorageFailure -> UiText.of(Res.string.practice_set_storage_failed)
}
