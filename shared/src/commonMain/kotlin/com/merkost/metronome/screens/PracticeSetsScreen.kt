package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppDialog
import com.merkost.metronome.components.AppSnackbarHost
import com.merkost.metronome.components.AppTextField
import com.merkost.metronome.components.EmptyState
import com.merkost.metronome.components.EmptyStateArt
import com.merkost.metronome.components.LocalSessionBackup
import com.merkost.metronome.components.PageScaffold
import com.merkost.metronome.components.PageTextAction
import com.merkost.metronome.components.PageTopBar
import com.merkost.metronome.components.PracticeSetRow
import com.merkost.metronome.components.PracticeSetStepRow
import com.merkost.metronome.components.pageContentWidth
import com.merkost.metronome.components.showPracticeMessage
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.asString
import com.merkost.metronome.navigation.LocalDesktopNavigationGuard
import com.merkost.metronome.navigation.MainDestination
import com.merkost.metronome.practiceSets.PracticeSessionStartResult
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetValidationError
import com.merkost.metronome.practiceSets.StarterNames
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.presets.toPresetDraft
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.viewModels.MetronomeViewModel
import com.merkost.metronome.viewModels.PracticeSetEditorState
import com.merkost.metronome.viewModels.PracticeSetUiEvent
import com.merkost.metronome.viewModels.PracticeSetsUiState
import com.merkost.metronome.viewModels.PracticeSetsViewModel
import kotlinx.coroutines.launch
import metronome.shared.generated.resources.*
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.set_screen_subtitle
import metronome.shared.generated.resources.set_step_count
import metronome.shared.generated.resources.starter_editor_hint
import metronome.shared.generated.resources.starter_preset_build_pulse
import metronome.shared.generated.resources.starter_preset_easy_start
import metronome.shared.generated.resources.starter_preset_find_flow
import metronome.shared.generated.resources.starter_set_name
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PracticeSetsScreen(
    upPress: () -> Unit,
    onStart: () -> Unit,
    onOpenPresets: () -> Unit,
    previewStarter: Boolean = false,
    onPreviewHandled: () -> Unit = {},
) {
    val viewModel: PracticeSetsViewModel = koinViewModel()
    val metronomeViewModel: MetronomeViewModel = koinInject()
    val uiState by viewModel.uiState.collectAsState()
    val currentState by metronomeViewModel.metronomeState.collectAsState()
    val countIn by metronomeViewModel.countInEnabled.collectAsState()
    val setup = currentState.toPresetDraft(
        countIn, stringResource(Res.string.tempo_with_caption, currentState.rhythm, currentState.timeSignature.label),
    )
    PracticeSetNavigationGuard({ viewModel.uiState.value.editor }, viewModel::cancelEditing)
    val practiceSessionState by metronomeViewModel.practiceSessionState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val sessionBackup = LocalSessionBackup.current
    var deleteCandidate by remember { mutableStateOf<PracticeSet?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showPresetPicker by remember { mutableStateOf(false) }
    var pendingStart by remember { mutableStateOf<PracticeSet?>(null) }
    var pendingStartGig by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        metronomeViewModel.setPresetManagementVisible(true)
        onDispose { metronomeViewModel.setPresetManagementVisible(false) }
    }

    LaunchedEffect(Unit) {
        metronomeViewModel.pauseForPresetManagement()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is PracticeSetUiEvent.Saved -> getString(Res.string.practice_set_saved, event.practiceSet.name)
                is PracticeSetUiEvent.Updated -> getString(Res.string.practice_set_updated, event.practiceSet.name)
                is PracticeSetUiEvent.Deleted -> getString(Res.string.practice_set_deleted, event.name)
                is PracticeSetUiEvent.Invalid -> when (event.error) {
                    PracticeSetValidationError.EMPTY_NAME -> getString(Res.string.practice_set_name_required)
                    PracticeSetValidationError.NAME_TOO_LONG -> getString(Res.string.practice_set_name_too_long)
                    PracticeSetValidationError.EMPTY_STEPS -> getString(Res.string.practice_set_steps_required)
                    else -> getString(Res.string.practice_set_storage_failed)
                }
                PracticeSetUiEvent.ActiveSetLocked -> getString(Res.string.practice_set_locked)
                PracticeSetUiEvent.LimitReached -> getString(Res.string.practice_set_limit_reached)
                PracticeSetUiEvent.PresetLimitReached -> getString(Res.string.preset_limit_reached)
                PracticeSetUiEvent.Conflict -> getString(Res.string.practice_set_conflict)
                PracticeSetUiEvent.StorageFailure -> getString(Res.string.practice_set_storage_failed)
            }
            launch {
                snackbarHostState.showPracticeMessage(message, sessionBackup, event is PracticeSetUiEvent.Saved || event is PracticeSetUiEvent.Updated)
            }
        }
    }

    LaunchedEffect(Unit) {
        metronomeViewModel.practiceSessionStartResults.collect { result ->
            when (result) {
                is PracticeSessionStartResult.Started -> onStart()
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

    val starterNames = StarterNames(
        presetNames = listOf(
            stringResource(Res.string.starter_preset_easy_start),
            stringResource(Res.string.starter_preset_build_pulse),
            stringResource(Res.string.starter_preset_find_flow),
        ),
        setName = stringResource(Res.string.starter_set_name),
    )
    LaunchedEffect(previewStarter) {
        if (previewStarter) {
            if (viewModel.uiState.value.editor == null) viewModel.beginStarter(starterNames)
            onPreviewHandled()
        }
    }
    val editor = uiState.editor
    val handleBack: () -> Unit = {
        when {
            editor?.isSaving == true -> Unit
            editor?.hasUnsavedChanges == true -> showDiscardDialog = true
            editor != null -> viewModel.cancelEditing()
            uiState.isReordering -> viewModel.setReordering(false)
            else -> upPress()
        }
    }
    BackHandler(enabled = editor != null || uiState.isReordering, onBack = handleBack)
    PracticeSetsContent(
        uiState = uiState,
        persistenceWarning = practiceSessionState.persistenceWarning && !practiceSessionState.finishing,
        snackbarHostState = snackbarHostState,
        onBack = handleBack,
        onCreate = viewModel::beginCreate,
        onPreviewStarter = { viewModel.beginStarter(starterNames) },
        onStart = { practiceSet, gig ->
            if (metronomeViewModel.hasStructuredPracticeConflict()) {
                pendingStartGig = gig
                pendingStart = practiceSet
            } else {
                metronomeViewModel.startPracticeSet(practiceSet, gig)
            }
        },
        onResume = {
            metronomeViewModel.resumePracticeSession()
            onStart()
        },
        onRetryPersistence = metronomeViewModel::retryPracticeSessionPersistence,
        onEdit = viewModel::beginEdit,
        onDelete = { deleteCandidate = it },
        onMove = viewModel::move,
        onReorderingChanged = viewModel::setReordering,
        onNameChanged = viewModel::setName,
        onSave = viewModel::save,
        setup = setup,
        onAddCurrent = { viewModel.addSetup(setup) },
        onSetStepTempo = viewModel::setStepTempo,
        onAddPreset = { showPresetPicker = true },
        onRemoveStep = viewModel::removeStep,
        onMoveStep = viewModel::moveStep,
        onTargetChange = viewModel::setTarget,
        onNoteChange = viewModel::setNote,
        onEditorReorderingChanged = viewModel::setEditorReordering,
    )

    deleteCandidate?.let { practiceSet ->
        AppDialog(
            title = stringResource(Res.string.practice_set_delete_title, practiceSet.name),
            text = stringResource(Res.string.practice_set_delete_body),
            confirmLabel = stringResource(Res.string.delete),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                viewModel.delete(practiceSet.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }

    if (showDiscardDialog) {
        AppDialog(
            title = stringResource(Res.string.practice_set_unsaved_title),
            text = stringResource(Res.string.practice_set_unsaved_body),
            confirmLabel = stringResource(Res.string.discard),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                showDiscardDialog = false
                viewModel.cancelEditing()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }

    if (showPresetPicker && editor != null) {
        PresetPickerSheet(
            setup = setup,
            onAddCurrent = {
                viewModel.addSetup(setup)
                showPresetPicker = false
            },
            presets = uiState.presets + editor.pendingPresets,
            onSelect = {
                viewModel.addPreset(it)
                showPresetPicker = false
            },
            onOpenPresets = {
                showPresetPicker = false
                onOpenPresets()
            },
            onDismiss = { showPresetPicker = false },
        )
    }

    pendingStart?.let { practiceSet ->
        AppDialog(
            title = stringResource(Res.string.structured_practice_replace_title),
            text = stringResource(Res.string.structured_practice_replace_body),
            confirmLabel = stringResource(Res.string.structured_practice_replace_confirm),
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                pendingStart = null
                metronomeViewModel.startPracticeSet(practiceSet, pendingStartGig)
            },
            onDismiss = { pendingStart = null },
        )
    }
}

@Composable
internal fun PracticeSetNavigationGuard(editor: () -> PracticeSetEditorState?, onDiscard: () -> Unit) {
    val navigationGuard = LocalDesktopNavigationGuard.current ?: return
    val currentEditor by rememberUpdatedState(editor)
    val currentDiscard by rememberUpdatedState(onDiscard)
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    DisposableEffect(navigationGuard) {
        val unregister = navigationGuard.register(MainDestination.PracticeSets) { proceed ->
            val state = currentEditor()
            when {
                state?.isSaving == true -> Unit
                state?.hasUnsavedChanges == true -> pendingNavigation = proceed
                else -> proceed()
            }
        }
        onDispose(unregister)
    }
    if (pendingNavigation != null) {
        AppDialog(
            title = stringResource(Res.string.practice_set_unsaved_title),
            text = stringResource(Res.string.practice_set_unsaved_body),
            confirmLabel = stringResource(Res.string.discard),
            destructive = true,
            dismissLabel = stringResource(Res.string.cancel),
            onConfirm = {
                if (currentEditor()?.isSaving != true) {
                    val proceed = pendingNavigation
                    pendingNavigation = null
                    currentDiscard()
                    if (currentEditor() == null) proceed?.invoke()
                }
            },
            onDismiss = { pendingNavigation = null },
        )
    }
}

@Composable
private fun PracticeSetsContent(
    uiState: PracticeSetsUiState,
    persistenceWarning: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onPreviewStarter: () -> Unit,
    onStart: (PracticeSet, Boolean) -> Unit,
    onResume: () -> Unit,
    onRetryPersistence: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (PracticeSet) -> Unit,
    onMove: (String, Int) -> Unit,
    onReorderingChanged: (Boolean) -> Unit,
    onNameChanged: (String) -> Unit,
    onSave: () -> Unit,
    setup: PracticePresetDraft,
    onAddCurrent: () -> Unit,
    onSetStepTempo: (String, Int, String) -> Unit,
    onAddPreset: () -> Unit,
    onRemoveStep: (String) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onTargetChange: (String, com.merkost.metronome.practiceSets.PracticeStepTarget) -> Unit,
    onNoteChange: (String, String) -> Unit,
    onEditorReorderingChanged: (Boolean) -> Unit,
) {
    AnimatedContent(
        targetState = uiState.editor,
        contentKey = { it != null },
        transitionSpec = {
            if (targetState != null) AppAnimations.forwardRoute else AppAnimations.backwardRoute
        },
        label = "practiceSetsRoute",
        modifier = Modifier.fillMaxSize(),
    ) { editor ->
        if (editor == null) {
            PracticeSetsLibrary(
                uiState = uiState,
                persistenceWarning = persistenceWarning,
                snackbarHostState = snackbarHostState,
                onBack = onBack,
                onCreate = onCreate,
                onPreviewStarter = onPreviewStarter,
                onStart = onStart,
                onResume = onResume,
                onRetryPersistence = onRetryPersistence,
                onEdit = onEdit,
                onDelete = onDelete,
                onMove = onMove,
                onReorderingChanged = onReorderingChanged,
            )
        } else {
            PracticeSetEditor(
                editor = editor,
                presets = uiState.presets + editor.pendingPresets,
                snackbarHostState = snackbarHostState,
                onBack = onBack,
                onNameChanged = onNameChanged,
                onSave = onSave,
                setup = setup,
                onAddCurrent = onAddCurrent,
                onSetStepTempo = onSetStepTempo,
                onAddPreset = onAddPreset,
                onRemoveStep = onRemoveStep,
                onMoveStep = onMoveStep,
                onTargetChange = onTargetChange,
                onNoteChange = onNoteChange,
                onReorderingChanged = onEditorReorderingChanged,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PracticeSetsLibrary(
    uiState: PracticeSetsUiState,
    persistenceWarning: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onPreviewStarter: () -> Unit,
    onStart: (PracticeSet, Boolean) -> Unit,
    onResume: () -> Unit,
    onRetryPersistence: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (PracticeSet) -> Unit,
    onMove: (String, Int) -> Unit,
    onReorderingChanged: (Boolean) -> Unit,
) {
    val stacked = LocalDensity.current.fontScale >= 1.3f
    PageScaffold(
        title = stringResource(Res.string.practice_sets),
        subtitle = stringResource(Res.string.set_screen_subtitle),
        onBack = onBack,
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
        actions = {
            if (uiState.sets.isNotEmpty()) {
                ReorderAction(uiState.isReordering, onReorderingChanged)
            }
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedContent(
                targetState = uiState.sets.isEmpty(),
                transitionSpec = { AppAnimations.fadeThroughRoute },
                label = "practiceSetsLibraryState",
            ) { isEmpty ->
                if (isEmpty) {
                    Column(
                        Modifier.widthIn(max = pageContentWidth()).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = horizontalPadding, end = horizontalPadding, bottom = spacingLarge),
                        verticalArrangement = Arrangement.spacedBy(spacingMedium),
                    ) {
                        if (persistenceWarning) SessionStorageWarning(onRetry = onRetryPersistence)
                        PracticeSetsEmptyState(onCreate = onCreate)
                        HorizontalDivider()
                        PracticeStarterCard(onPreview = onPreviewStarter)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = pageContentWidth()).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = spacingSmall,
                            bottom = spacingLarge,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacingSmall),
                    ) {
                        if (persistenceWarning) {
                            item(key = "persistence-warning") {
                                SessionStorageWarning(
                                    onRetry = onRetryPersistence,
                                    modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()),
                                )
                            }
                        }
                        item(key = "summary") {
                            if (stacked) {
                                Column(
                                    modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()).fillMaxWidth().padding(vertical = spacingSmall),
                                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                                ) {
                                    Text(
                                        stringResource(Res.string.practice_set_count, uiState.sets.size),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!uiState.isReordering) {
                                        CreateSetButton(uiState.sets.size < PracticeSet.MAX_SETS, onCreate)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()).fillMaxWidth().padding(vertical = spacingSmall),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(Res.string.practice_set_count, uiState.sets.size),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!uiState.isReordering) {
                                        CreateSetButton(uiState.sets.size < PracticeSet.MAX_SETS, onCreate)
                                    }
                                }
                            }
                        }
                        itemsIndexed(uiState.sets, key = { _, set -> set.id }) { index, set ->
                            val byId = remember(uiState.presets) { uiState.presets.associateBy { it.id } }
                            PracticeSetRow(
                                modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()),
                                practiceSet = set,
                                missingPresetCount = set.steps.count { it.presetId !in byId },
                                tempos = set.steps.mapNotNull { byId[it.presetId]?.bpm },
                                isActive = set.id == uiState.activeSourceSetId,
                                isReordering = uiState.isReordering,
                                canMoveUp = index > 0,
                                canMoveDown = index < uiState.sets.lastIndex,
                                onStart = { onStart(set, false) },
                                onStartGig = { onStart(set, true) },
                                onResume = onResume,
                                onEdit = { onEdit(set.id) },
                                onDelete = { onDelete(set) },
                                onMoveUp = { onMove(set.id, index - 1) },
                                onMoveDown = { onMove(set.id, index + 1) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PracticeSetEditor(
    editor: PracticeSetEditorState,
    presets: List<PracticePreset>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onNameChanged: (String) -> Unit,
    onSave: () -> Unit,
    setup: PracticePresetDraft,
    onAddCurrent: () -> Unit,
    onSetStepTempo: (String, Int, String) -> Unit,
    onAddPreset: () -> Unit,
    onRemoveStep: (String) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onTargetChange: (String, com.merkost.metronome.practiceSets.PracticeStepTarget) -> Unit,
    onNoteChange: (String, String) -> Unit,
    onReorderingChanged: (Boolean) -> Unit,
) {
    var tempoStepId by remember { mutableStateOf<String?>(null) }
    val tempoStep = editor.steps.firstOrNull { it.id == tempoStepId }
    val tempoPreset = presets.firstOrNull { it.id == tempoStep?.presetId }
    if (tempoStep != null && tempoPreset != null) {
        val unit = stringResource(Res.string.trainer_bpm)
        ExactTempoSheet(
            currentBpm = tempoPreset.bpm,
            onApply = { onSetStepTempo(tempoStep.id, it, "$it $unit · ${tempoPreset.timeSignature.label}") },
            onDismiss = { tempoStepId = null },
        )
    }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
        topBar = {
            PageTopBar(
                title = stringResource(if (editor.sourceId == null) Res.string.practice_set_create else Res.string.practice_set_edit),
                onBack = onBack,
                enabled = !editor.isSaving,
                scrolled = scrollBehavior.state.contentOffset < -0.5f,
                actions = {
                    Button(
                        onClick = onSave,
                        enabled = !editor.isSaving,
                        modifier = Modifier.heightIn(min = minimumTouchTargetSize),
                        contentPadding = PaddingValues(horizontal = spacingMedium, vertical = spacingSmall),
                    ) {
                        Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val sessionOnly = LocalSessionBackup.current != null
            val list = rememberLazyListState()
            val focus = LocalFocusManager.current
            var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
            var previousSize by remember { mutableStateOf(editor.steps.size) }
            val reducedMotion = isAppMotionReduced()
            LaunchedEffect(editor.steps.size, editor.isReordering) {
                if (editor.isReordering) expandedId = null
                else if (editor.steps.size > previousSize) expandedId = editor.steps.last().id
                else if (editor.steps.none { it.id == expandedId }) expandedId = null
                previousSize = editor.steps.size
            }
            LaunchedEffect(expandedId) {
                val stepIndex = editor.steps.indexOfFirst { it.id == expandedId }
                if (stepIndex < 0) return@LaunchedEffect
                focus.clearFocus()
                val layout = list.layoutInfo
                val row = layout.visibleItemsInfo.firstOrNull { it.key == expandedId }
                if (row == null || row.offset < 0 || row.offset > layout.viewportEndOffset / 3) {
                    if (reducedMotion) list.scrollToItem(stepIndex + 1)
                    else list.animateScrollToItem(stepIndex + 1)
                }
            }
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = maxContentWidth).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = spacingSmall,
                    bottom = spacingLarge,
                ),
                verticalArrangement = Arrangement.spacedBy(spacingSmall),
            ) {
                item(key = "setup") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                        AppTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = editor.name,
                            onValueChange = { if (it.length <= PracticeSet.MAX_NAME_LENGTH + 1) onNameChanged(it) },
                            label = stringResource(Res.string.practice_set_name),
                            supportingText = if (editor.name.length >= PracticeSet.MAX_NAME_LENGTH - 10) {
                                "${editor.name.length}/${PracticeSet.MAX_NAME_LENGTH}"
                            } else null,
                            isError = editor.name.length > PracticeSet.MAX_NAME_LENGTH,
                        )
                        if (sessionOnly) {
                            Text(stringResource(Res.string.session_storage_short), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (editor.isStarter || editor.pendingPresets.isNotEmpty()) {
                            Text(
                                stringResource(if (editor.isStarter) Res.string.starter_editor_hint else Res.string.practice_set_no_presets),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (editor.steps.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                            ) {
                                PracticeHeading(
                                    pluralStringResource(Res.plurals.set_step_count, editor.steps.size, editor.steps.size),
                                    modifier = Modifier.weight(1f),
                                )
                                if (editor.steps.size > 1) {
                                    ReorderAction(editor.isReordering, onReorderingChanged)
                                }
                            }
                        }
                    }
                }
                itemsIndexed(editor.steps, key = { _, step -> step.id }) { index, step ->
                    PracticeSetStepRow(
                        modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()),
                        index = index,
                        step = step,
                        preset = presets.firstOrNull { it.id == step.presetId },
                        isReordering = editor.isReordering,
                        canMoveUp = index > 0,
                        canMoveDown = index < editor.steps.lastIndex,
                        expanded = expandedId == step.id,
                        onToggle = { expandedId = if (expandedId == step.id) null else step.id },
                        onEditTempo = { tempoStepId = step.id },
                        onTargetChange = { onTargetChange(step.id, it) },
                        onNoteChange = { onNoteChange(step.id, it) },
                        onRemove = { onRemoveStep(step.id) },
                        onMoveUp = { onMoveStep(step.id, index - 1) },
                        onMoveDown = { onMoveStep(step.id, index + 1) },
                    )
                }
                if (editor.steps.isEmpty()) {
                    item(key = "current-setup") {
                        CurrentSetupAction(setup, onAddCurrent)
                    }
                }
                if (!editor.isReordering && (editor.steps.isNotEmpty() || presets.isNotEmpty())) {
                    item(key = "add") {
                        FilledTonalButton(
                            onClick = onAddPreset,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            enabled = editor.steps.size < PracticeSet.MAX_STEPS,
                            shape = CircleShape,
                            modifier = Modifier.animateItem(fadeInSpec = AppAnimations.quick(), placementSpec = AppAnimations.standard(), fadeOutSpec = AppAnimations.quick()).fillMaxWidth().heightIn(min = sheetButtonHeight),
                        ) {
                            Icon(Lucide.Plus, contentDescription = null)
                            Spacer(Modifier.width(spacingSmall))
                            Text(stringResource(if (editor.steps.isEmpty()) Res.string.choose_preset else Res.string.add_preset_step))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeSetsEmptyState(onCreate: () -> Unit, modifier: Modifier = Modifier) {
    EmptyState(
        art = EmptyStateArt.Steps,
        title = stringResource(Res.string.practice_set_empty_title),
        body = stringResource(Res.string.practice_set_empty_body),
        modifier = modifier,
    ) {
        CreateSetButton(enabled = true, onClick = onCreate)
    }
}

@Composable
private fun CreateSetButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier.heightIn(min = sheetButtonHeight),
    ) {
        Icon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(spacingSmall))
        Text(stringResource(Res.string.practice_set_create), fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun CurrentSetupAction(setup: PracticePresetDraft, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(cornerRadiusLarge)).pressableSurface(onClick),
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingMedium),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacingSmall / 2)) {
                Text(stringResource(Res.string.practice_add_current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val summary = stringResource(
                    Res.string.main_preset_summary,
                    setup.bpm, setup.timeSignature.label, stringResource(setup.subdivision.labelRes),
                )
                Text(
                    if (setup.countInEnabled) listOf(summary, stringResource(Res.string.rhythm_count_in)).joinToString(" · ") else summary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(Lucide.Plus, contentDescription = null)
        }
    }
}

@Preview
@Composable
private fun CurrentSetupActionPreview() {
    MaterialTheme { CurrentSetupAction(MetronomeState().toPresetDraft(true, stringResource(Res.string.preset_name)), {}) }
}

@Composable
private fun PresetPickerSheet(
    setup: PracticePresetDraft,
    onAddCurrent: () -> Unit,
    presets: List<PracticePreset>,
    onSelect: (PracticePreset) -> Unit,
    onOpenPresets: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(title = stringResource(Res.string.add_preset_step), onDismiss = onDismiss) {
        CurrentSetupAction(setup, onAddCurrent)
        if (presets.isEmpty()) {
            Text(
                stringResource(Res.string.practice_set_no_presets),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(spacingSmall))
            Button(
                onClick = onOpenPresets,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
            ) {
                Text(stringResource(Res.string.practice_presets))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                Text(
                    stringResource(Res.string.choose_preset),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                )
                presets.forEach { preset ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(preset) },
                        shape = RoundedCornerShape(cornerRadiusLarge),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(modifier = Modifier.heightIn(min = minimumTouchTargetSize).padding(vertical = spacingSmall)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                preset.rhythmSummary.asString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReorderAction(isReordering: Boolean, onReorderingChanged: (Boolean) -> Unit) {
    PageTextAction(
        label = stringResource(if (isReordering) Res.string.done else Res.string.reorder),
        onClick = { onReorderingChanged(!isReordering) },
    )
}

@Preview
@Composable
private fun ReorderActionPreview() {
    MaterialTheme { ReorderAction(false) {} }
}

@Preview
@Composable
private fun PracticeSetsScreenPreview() {
    MaterialTheme {
        PracticeSetsContent(
            uiState = PracticeSetsUiState(),
            persistenceWarning = false,
            snackbarHostState = SnackbarHostState(),
            onBack = {},
            onCreate = {},
            onPreviewStarter = {},
            onStart = { _, _ -> },
            onResume = {},
            onRetryPersistence = {},
            onEdit = {},
            onDelete = {},
            onMove = { _, _ -> },
            onReorderingChanged = {},
            onNameChanged = {},
            onSave = {},
            setup = MetronomeState().toPresetDraft(false, stringResource(Res.string.preset_name)),
            onAddCurrent = {},
            onSetStepTempo = { _, _, _ -> },
            onAddPreset = {},
            onRemoveStep = {},
            onMoveStep = { _, _ -> },
            onTargetChange = { _, _ -> },
            onNoteChange = { _, _ -> },
            onEditorReorderingChanged = {},
        )
    }
}
