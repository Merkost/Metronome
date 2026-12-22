package com.merkost.metronome.viewModels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.merkost.metronome.practiceSets.PracticeSessionController
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetDraft
import com.merkost.metronome.practiceSets.PracticeSetMutationResult
import com.merkost.metronome.practiceSets.PracticeSetRepository
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeSetValidationError
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.practiceSets.PracticeStarterRepository
import com.merkost.metronome.practiceSets.PracticeStarterResult
import com.merkost.metronome.practiceSets.StarterNames
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetRepository
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.presets.matchesSetup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeSetEditorState(
    val sourceId: String?,
    val expectedUpdatedAtEpochMillis: Long?,
    val name: String,
    val steps: List<PracticeSetStep>,
    val isReordering: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val pendingPresets: List<PracticePreset> = emptyList(),
    val isStarter: Boolean = false,
    val isSaving: Boolean = false,
    val songs: Boolean = false,
)

data class PracticeSetsUiState(
    val sets: List<PracticeSet> = emptyList(),
    val presets: List<PracticePreset> = emptyList(),
    val editor: PracticeSetEditorState? = null,
    val activeSourceSetId: String? = null,
    val isReordering: Boolean = false,
)

sealed interface PracticeSetUiEvent {
    data class Saved(val practiceSet: PracticeSet) : PracticeSetUiEvent
    data class Updated(val practiceSet: PracticeSet) : PracticeSetUiEvent
    data class Deleted(val name: String) : PracticeSetUiEvent
    data class Invalid(val error: PracticeSetValidationError) : PracticeSetUiEvent
    data object ActiveSetLocked : PracticeSetUiEvent
    data object LimitReached : PracticeSetUiEvent
    data object PresetLimitReached : PracticeSetUiEvent
    data object Conflict : PracticeSetUiEvent
    data object StorageFailure : PracticeSetUiEvent
}

class PracticeSetsViewModel(
    private val repository: PracticeSetRepository,
    private val presetRepository: PracticePresetRepository,
    private val sessionController: PracticeSessionController,
    private val nextStepId: () -> String,
    scope: CoroutineScope? = null,
    private val starterRepository: PracticeStarterRepository? = null,
) : ViewModel() {
    private val workerScope = scope ?: viewModelScope
    private val mutableUiState = MutableStateFlow(PracticeSetsUiState())
    val uiState: StateFlow<PracticeSetsUiState> = mutableUiState.asStateFlow()

    private val eventChannel = Channel<PracticeSetUiEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        workerScope.launch {
            repository.sets.collect { sets ->
                mutableUiState.update { it.copy(sets = sets) }
            }
        }
        workerScope.launch {
            presetRepository.presets.collect { presets ->
                mutableUiState.update { it.copy(presets = presets) }
            }
        }
        workerScope.launch {
            sessionController.state.collect { sessionState ->
                mutableUiState.update {
                    it.copy(activeSourceSetId = sessionState.session?.sourceSetId)
                }
            }
        }
    }

    fun beginCreate(songs: Boolean = false) {
        mutableUiState.update {
            it.copy(
                editor = PracticeSetEditorState(
                    sourceId = null,
                    expectedUpdatedAtEpochMillis = null,
                    name = "",
                    steps = emptyList(),
                    songs = songs,
                ),
            )
        }
    }

    fun beginStarter(starterNames: StarterNames = StarterNames.English) {
        val repository = starterRepository ?: run {
            emit(PracticeSetUiEvent.StorageFailure)
            return
        }
        val draft = repository.draft(uiState.value.presets, starterNames)
        mutableUiState.update {
            it.copy(editor = PracticeSetEditorState(
                sourceId = null,
                expectedUpdatedAtEpochMillis = null,
                name = draft.name,
                steps = draft.steps,
                pendingPresets = draft.pendingPresets,
                isStarter = true,
                hasUnsavedChanges = true,
            ))
        }
    }

    fun beginEdit(id: String, songs: Boolean = false) {
        if (id == uiState.value.activeSourceSetId) {
            emit(PracticeSetUiEvent.ActiveSetLocked)
            return
        }
        val practiceSet = uiState.value.sets.firstOrNull { it.id == id } ?: return
        mutableUiState.update {
            it.copy(
                editor = PracticeSetEditorState(
                    sourceId = practiceSet.id,
                    expectedUpdatedAtEpochMillis = practiceSet.updatedAtEpochMillis,
                    name = practiceSet.name,
                    steps = practiceSet.steps,
                    songs = songs,
                ),
            )
        }
    }

    fun setName(name: String) {
        updateEditor { it.copy(name = name, hasUnsavedChanges = true) }
    }

    fun addPreset(preset: PracticePreset) {
        updateEditor { editor ->
            if (editor.steps.size >= PracticeSet.MAX_STEPS) return@updateEditor editor
            editor.copy(
                steps = editor.steps + PracticeSetStep(uniqueStepId(editor.steps), preset.id, PracticeStepTarget.None),
                hasUnsavedChanges = true,
            )
        }
    }

    fun addSetup(draft: PracticePresetDraft) {
        putSetup(draft, replacing = null)
    }

    fun setStepTempo(stepId: String, bpm: Int, name: String) {
        val state = uiState.value
        val editor = state.editor ?: return
        val step = editor.steps.firstOrNull { it.id == stepId } ?: return
        val preset = (state.presets + editor.pendingPresets).firstOrNull { it.id == step.presetId } ?: return
        if (preset.bpm == bpm) return
        putSetup(preset.toDraft(name = name).copy(bpm = bpm), replacing = stepId)
    }

    fun addSongs(drafts: List<PracticePresetDraft>, setlistName: String? = null) {
        val initialSize = uiState.value.editor?.steps?.size ?: return
        drafts.forEach { saveSong(null, it, "") }
        if (setlistName.isNullOrBlank()) return
        updateEditor { editor ->
            if (editor.name.isBlank() && editor.steps.size > initialSize) {
                editor.copy(name = setlistName.take(PracticeSet.MAX_NAME_LENGTH))
            } else editor
        }
    }

    fun saveSong(stepId: String?, draft: PracticePresetDraft, note: String) {
        if (draft.validationError != null) return
        val repository = starterRepository ?: return emit(PracticeSetUiEvent.StorageFailure)
        mutableUiState.update { state ->
            val editor = state.editor ?: return@update state
            val step = editor.steps.firstOrNull { it.id == stepId }
            if (editor.isSaving || (step == null && editor.steps.size >= PracticeSet.MAX_STEPS)) return@update state
            val presets = songPresets(state.presets, editor)
            val current = presets.firstOrNull { it.id == step?.presetId }
            val normalized = draft.normalized()
            val preset = current?.takeIf { it.toDraft() == normalized }
                ?: presets.firstOrNull { it.toDraft() == normalized }
                ?: current?.takeIf { isOnlyUsedBy(it, step, state, editor) }?.copy(
                    name = normalized.name,
                    bpm = normalized.bpm,
                    timeSignature = normalized.timeSignature,
                    subdivision = normalized.subdivision,
                    beats = normalized.beats,
                    countInEnabled = normalized.countInEnabled,
                )
                ?: repository.pendingPreset(normalized, presets)
            val trimmed = note.take(PracticeSet.MAX_NOTE_LENGTH)
            val steps = if (step != null) {
                editor.steps.map { if (it.id == step.id) it.copy(presetId = preset.id, note = trimmed) else it }
            } else {
                editor.steps + PracticeSetStep(uniqueStepId(editor.steps), preset.id, PracticeStepTarget.None, trimmed)
            }
            val stored = state.presets.any { it == preset }
            val others = editor.pendingPresets.filterNot { it.id == preset.id }
            state.copy(editor = editor.withSteps(steps, if (stored) others else others + preset))
        }
    }

    private fun isOnlyUsedBy(
        preset: PracticePreset,
        step: PracticeSetStep?,
        state: PracticeSetsUiState,
        editor: PracticeSetEditorState,
    ): Boolean = !preset.isFavourite &&
        editor.steps.none { it.id != step?.id && it.presetId == preset.id } &&
        state.sets.none { set -> set.id != editor.sourceId && set.steps.any { it.presetId == preset.id } }

    private fun putSetup(draft: PracticePresetDraft, replacing: String?) {
        if (draft.validationError != null) return
        val repository = starterRepository ?: return emit(PracticeSetUiEvent.StorageFailure)
        mutableUiState.update { state ->
            val editor = state.editor ?: return@update state
            if (editor.isSaving || (replacing == null && editor.steps.size >= PracticeSet.MAX_STEPS)) return@update state
            val presets = state.presets + editor.pendingPresets
            val existing = presets.firstOrNull { it.matchesSetup(draft) }
            val preset = existing ?: repository.pendingPreset(draft, presets)
            val steps = if (replacing != null) {
                editor.steps.map { if (it.id == replacing) it.copy(presetId = preset.id) else it }
            } else {
                editor.steps + PracticeSetStep(uniqueStepId(editor.steps), preset.id, PracticeStepTarget.None)
            }
            val pending = if (existing == null) editor.pendingPresets + preset else editor.pendingPresets
            state.copy(editor = editor.withSteps(steps, pending))
        }
    }

    private fun PracticeSetEditorState.withSteps(
        steps: List<PracticeSetStep>,
        pending: List<PracticePreset> = pendingPresets,
    ): PracticeSetEditorState = copy(
        steps = steps,
        pendingPresets = pending.filter { preset -> steps.any { it.presetId == preset.id } },
        hasUnsavedChanges = true,
    )

    fun removeStep(id: String) {
        updateEditor { editor ->
            editor.withSteps(editor.steps.filterNot { it.id == id })
        }
    }

    fun moveStep(id: String, targetIndex: Int) {
        updateEditor { editor ->
            val sourceIndex = editor.steps.indexOfFirst { it.id == id }
            if (sourceIndex == -1) return@updateEditor editor
            val destination = targetIndex.coerceIn(editor.steps.indices)
            if (sourceIndex == destination) return@updateEditor editor
            editor.copy(
                steps = editor.steps.toMutableList().apply {
                    add(destination, removeAt(sourceIndex))
                },
                hasUnsavedChanges = true,
            )
        }
    }

    fun setTarget(stepId: String, target: PracticeStepTarget) {
        updateEditor { editor ->
            editor.copy(
                steps = editor.steps.map { step ->
                    if (step.id == stepId) step.copy(target = target) else step
                },
                hasUnsavedChanges = true,
            )
        }
    }

    fun setNote(stepId: String, note: String) {
        updateEditor { editor ->
            editor.copy(
                steps = editor.steps.map { step ->
                    if (step.id == stepId) step.copy(note = note.take(PracticeSet.MAX_NOTE_LENGTH)) else step
                },
                hasUnsavedChanges = true,
            )
        }
    }

    fun setEditorReordering(isReordering: Boolean) {
        updateEditor { it.copy(isReordering = isReordering) }
    }

    fun cancelEditing() {
        if (uiState.value.editor?.isSaving == true) return
        mutableUiState.update { it.copy(editor = null) }
    }

    fun save() {
        val editor = uiState.value.editor ?: return
        if (editor.isSaving) return
        if (editor.sourceId != null && uiState.value.activeSourceSetId == editor.sourceId) {
            emit(PracticeSetUiEvent.ActiveSetLocked)
            return
        }
        val draft = PracticeSetDraft(editor.name, editor.steps).normalized()
        draft.validationError?.let {
            emit(PracticeSetUiEvent.Invalid(it))
            return
        }
        updateEditor { it.copy(isSaving = true) }
        workerScope.launch {
            if (editor.isStarter || editor.pendingPresets.isNotEmpty()) {
                when (val result = starterRepository?.save(
                    draft, editor.pendingPresets, editor.sourceId, editor.expectedUpdatedAtEpochMillis, editor.songs,
                )) {
                    is PracticeStarterResult.Saved -> {
                        mutableUiState.update { it.copy(editor = null) }
                        eventChannel.send(
                            if (editor.sourceId == null) PracticeSetUiEvent.Saved(result.practiceSet)
                            else PracticeSetUiEvent.Updated(result.practiceSet),
                        )
                    }
                    else -> {
                        updateEditor(allowWhileSaving = true) { it.copy(isSaving = false) }
                        eventChannel.send(when (result) {
                            PracticeStarterResult.PresetLimitReached -> PracticeSetUiEvent.PresetLimitReached
                            PracticeStarterResult.SetLimitReached -> PracticeSetUiEvent.LimitReached
                            PracticeStarterResult.Conflict, PracticeStarterResult.MissingPreset -> PracticeSetUiEvent.Conflict
                            is PracticeStarterResult.Invalid -> PracticeSetUiEvent.Invalid(result.error)
                            else -> PracticeSetUiEvent.StorageFailure
                        })
                    }
                }
                return@launch
            }
            val result = if (editor.sourceId == null) {
                repository.create(draft)
            } else {
                repository.update(
                    id = editor.sourceId,
                    expectedUpdatedAtEpochMillis = editor.expectedUpdatedAtEpochMillis ?: return@launch,
                    draft = draft,
                )
            }
            when (result) {
                is PracticeSetMutationResult.Success -> {
                    val saved = result.practiceSet ?: return@launch
                    mutableUiState.update { it.copy(editor = null) }
                    eventChannel.send(
                        if (editor.sourceId == null) PracticeSetUiEvent.Saved(saved)
                        else PracticeSetUiEvent.Updated(saved),
                    )
                }
                else -> {
                    updateEditor(allowWhileSaving = true) { it.copy(isSaving = false) }
                    emitFailure(result)
                }
            }
        }
    }

    fun delete(id: String) {
        if (id == uiState.value.activeSourceSetId) {
            emit(PracticeSetUiEvent.ActiveSetLocked)
            return
        }
        val name = uiState.value.sets.firstOrNull { it.id == id }?.name.orEmpty()
        workerScope.launch {
            when (val result = repository.delete(id)) {
                is PracticeSetMutationResult.Success -> eventChannel.send(PracticeSetUiEvent.Deleted(name))
                else -> emitFailure(result)
            }
        }
    }

    fun move(id: String, targetIndex: Int) {
        val current = uiState.value.sets
        val sourceIndex = current.indexOfFirst { it.id == id }
        if (sourceIndex == -1) return
        val destination = targetIndex.coerceIn(current.indices)
        if (sourceIndex == destination) return
        val reordered = current.toMutableList().apply { add(destination, removeAt(sourceIndex)) }
        workerScope.launch {
            val result = repository.reorder(reordered.map { it.id })
            if (result !is PracticeSetMutationResult.Success) emitFailure(result)
        }
    }

    fun setReordering(isReordering: Boolean) {
        mutableUiState.update { it.copy(isReordering = isReordering) }
    }

    private fun updateEditor(allowWhileSaving: Boolean = false, transform: (PracticeSetEditorState) -> PracticeSetEditorState) {
        mutableUiState.update { current ->
            current.editor?.takeUnless { it.isSaving && !allowWhileSaving }?.let { current.copy(editor = transform(it)) } ?: current
        }
    }

    private fun uniqueStepId(existing: List<PracticeSetStep>): String {
        val used = existing.mapTo(mutableSetOf()) { it.id }
        var candidate: String
        do {
            candidate = nextStepId()
        } while (candidate.isBlank() || candidate in used)
        return candidate
    }

    private fun emit(event: PracticeSetUiEvent) {
        workerScope.launch { eventChannel.send(event) }
    }

    private suspend fun emitFailure(result: PracticeSetMutationResult) {
        eventChannel.send(
            when (result) {
                PracticeSetMutationResult.LimitReached -> PracticeSetUiEvent.LimitReached
                PracticeSetMutationResult.Conflict -> PracticeSetUiEvent.Conflict
                is PracticeSetMutationResult.Invalid -> PracticeSetUiEvent.Invalid(result.error)
                else -> PracticeSetUiEvent.StorageFailure
            },
        )
    }
}

fun songPresets(stored: List<PracticePreset>, editor: PracticeSetEditorState): List<PracticePreset> {
    val pending = editor.pendingPresets.associateBy { it.id }
    return stored.map { pending[it.id] ?: it } + editor.pendingPresets.filter { new -> stored.none { it.id == new.id } }
}
