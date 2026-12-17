package com.merkost.metronome.practiceSets

import com.merkost.metronome.presets.PracticePreset
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface PracticeSessionCommand {
    data class ApplyStep(val index: Int, val atBarBoundary: Boolean, val sessionId: String) : PracticeSessionCommand
    data object StartPlayback : PracticeSessionCommand
    data object PausePlayback : PracticeSessionCommand
    data class SessionFinished(
        val sourceSetId: String,
        val reason: PracticeSessionFinishReason,
    ) : PracticeSessionCommand
}

enum class PracticeSessionFinishReason {
    Completed,
    Replaced,
}

sealed interface PracticeSessionStartResult {
    data class Started(val session: ActivePracticeSession) : PracticeSessionStartResult
    data class MissingPreset(val presetId: String) : PracticeSessionStartResult
    data object InvalidSet : PracticeSessionStartResult
    data object PersistenceFailed : PracticeSessionStartResult
}

data class PracticeSessionState(
    val session: ActivePracticeSession? = null,
    val isRecovered: Boolean = false,
    val persistenceWarning: Boolean = false,
    val autoAdvance: Boolean = false,
    internal val playbackMillis: Long = 0L,
    internal val finishing: Boolean = false,
) {
    internal val finishFailed: Boolean get() = finishing && persistenceWarning
}

class PracticeSessionController(
    private val repository: PracticeSessionRepository,
    private val nextId: () -> String,
    private val nowMillis: () -> Long,
) {
    private val mutableState = MutableStateFlow(PracticeSessionState())
    private val commandChannel = Channel<PracticeSessionCommand>(Channel.UNLIMITED)
    private val storage = Mutex()
    private var pendingPersistenceAction: PendingPersistenceAction? = null

    val state: StateFlow<PracticeSessionState> = mutableState.asStateFlow()
    val commands: ReceiveChannel<PracticeSessionCommand> = commandChannel

    suspend fun recover() = storage.withLock {
        pendingPersistenceAction = null
        val recovered = repository.session.first()?.copy(
            pendingStepIndex = null,
            playbackIntent = PracticePlaybackIntent.Paused,
        )
        mutableState.value = PracticeSessionState(
            session = recovered,
            isRecovered = recovered != null,
        )
    }

    suspend fun start(
        practiceSet: PracticeSet,
        presets: List<PracticePreset>,
        playbackMillis: Long = 0L,
    ): PracticeSessionStartResult = storage.withLock {
        if (state.value.session != null) return PracticeSessionStartResult.InvalidSet
        if (practiceSet.toDraft().validationError != null) return PracticeSessionStartResult.InvalidSet
        val presetsById = presets.associateBy(PracticePreset::id)
        val resolved = practiceSet.steps.map { step ->
            val preset = presetsById[step.presetId]
                ?: return PracticeSessionStartResult.MissingPreset(step.presetId)
            ResolvedPracticeStep(step.id, preset, step.target)
        }
        val now = nowMillis().coerceAtLeast(0L)
        val session = ActivePracticeSession(
            id = uniqueSessionId(),
            sourceSetId = practiceSet.id,
            setName = practiceSet.name,
            steps = resolved,
            currentStepIndex = 0,
            pendingStepIndex = null,
            elapsedMillis = 0L,
            completedBars = 0,
            playbackIntent = PracticePlaybackIntent.Running,
            targetReached = false,
            currentStepEdited = false,
            startedAtEpochMillis = now,
            lastCheckpointAtEpochMillis = now,
        )
        if (!repository.save(session)) {
            mutableState.value = PracticeSessionState()
            return PracticeSessionStartResult.PersistenceFailed
        }
        pendingPersistenceAction = null
        mutableState.value = PracticeSessionState(session = session, playbackMillis = playbackMillis)
        commandChannel.send(PracticeSessionCommand.ApplyStep(0, atBarBoundary = false, session.id))
        commandChannel.send(PracticeSessionCommand.StartPlayback)
        return PracticeSessionStartResult.Started(session)
    }

    suspend fun previous(isPlaying: Boolean) = requestStep(-1, isPlaying)

    suspend fun next(isPlaying: Boolean) = requestStep(1, isPlaying)

    suspend fun restartCurrentStep(isPlaying: Boolean) = requestStep(0, isPlaying)

    fun setAutoAdvance(enabled: Boolean) {
        transition { current, _ -> current.copy(autoAdvance = enabled) }
    }

    suspend fun onStepApplied(index: Int, sessionId: String, playbackMillis: Long = state.value.playbackMillis) {
        val updated = transition { current, session ->
            if (session.id != sessionId || session.pendingStepIndex != index || index !in session.steps.indices) return
            current.copy(session = session.atStep(index), playbackMillis = maxOf(current.playbackMillis, playbackMillis))
        }
        updated?.let { persist(sessionId) }
    }

    suspend fun pause() {
        val paused = transition { current, session ->
            if (session.playbackIntent == PracticePlaybackIntent.Paused) return
            current.copy(session = session.copy(playbackIntent = PracticePlaybackIntent.Paused))
        } ?: return
        commandChannel.send(PracticeSessionCommand.PausePlayback)
        persist(requireNotNull(paused.session).id)
    }

    suspend fun resume() {
        val running = transition { current, session ->
            if (session.playbackIntent == PracticePlaybackIntent.Running) return
            current.copy(session = session.copy(playbackIntent = PracticePlaybackIntent.Running), isRecovered = false)
        } ?: return
        commandChannel.send(PracticeSessionCommand.StartPlayback)
        persist(requireNotNull(running.session).id)
    }

    suspend fun markCurrentStepEdited(cancelPendingStep: Boolean = false) {
        val updated = transition { current, session ->
            val pending = if (cancelPendingStep) null else session.pendingStepIndex
            if (session.currentStepEdited && pending == session.pendingStepIndex) return
            current.copy(session = session.copy(currentStepEdited = true, pendingStepIndex = pending))
        } ?: return
        persist(requireNotNull(updated.session).id)
    }

    suspend fun onPlaybackTime(playbackMillis: Long) {
        var checkpoint = false
        val now = nowMillis()
        val updated = transition { current, session ->
            val delta = playbackMillis - current.playbackMillis
            if (delta <= 0) return
            val progress = session.progress(delta, completedBar = false)
            checkpoint = session.playbackIntent == PracticePlaybackIntent.Paused ||
                progress.targetReached != session.targetReached ||
                now - session.lastCheckpointAtEpochMillis >= CHECKPOINT_INTERVAL_MILLIS
            current.copy(session = progress, playbackMillis = playbackMillis)
        } ?: return
        if (checkpoint) persist(requireNotNull(updated.session).id)
    }

    internal fun onBarCompleted(
        sessionId: String,
        playbackMillis: Long,
        presetOverride: Boolean = false,
    ): PracticeBoundary? {
        var boundary: PracticeBoundary? = null
        transition { current, session ->
            if (session.id != sessionId || session.playbackIntent != PracticePlaybackIntent.Running) return null
            val progress = session.progress(playbackMillis - current.playbackMillis, completedBar = true)
            val automatic = current.autoAdvance && progress.targetReached && !presetOverride
            val targetIndex = session.pendingStepIndex ?: (session.currentStepIndex + 1).takeIf { automatic && !session.isLastStep }
            val pause = automatic && targetIndex == null && session.isLastStep
            val next = when {
                targetIndex != null -> progress.atStep(targetIndex)
                pause -> progress.copy(playbackIntent = PracticePlaybackIntent.Paused)
                else -> progress
            }
            boundary = PracticeBoundary(next, appliedStep = targetIndex != null, pausedAtGoal = pause)
            current.copy(
                session = next,
                playbackMillis = maxOf(current.playbackMillis, playbackMillis),
                autoAdvance = current.autoAdvance && !pause,
            )
        } ?: return null
        return boundary
    }

    suspend fun finish(reason: PracticeSessionFinishReason) {
        val stopped = transition { current, session ->
            current.copy(
                session = session.copy(playbackIntent = PracticePlaybackIntent.Paused, pendingStepIndex = null),
                finishing = true,
                persistenceWarning = false,
                autoAdvance = false,
            )
        } ?: return
        val session = requireNotNull(stopped.session)
        commandChannel.send(PracticeSessionCommand.PausePlayback)
        storage.withLock {
            clear(PendingPersistenceAction.FinishClear(session.sourceSetId, reason))
        }
    }

    suspend fun cancelFailedFinish(): Boolean = storage.withLock {
        if (!state.value.finishFailed || pendingPersistenceAction !is PendingPersistenceAction.FinishClear) {
            return@withLock false
        }
        pendingPersistenceAction = null
        mutableState.update { it.copy(finishing = false) }
        saveCurrent()
        true
    }

    suspend fun discardRecovery() {
        storage.withLock { clear(PendingPersistenceAction.DiscardClear) }
    }

    suspend fun retryPersistence(): Boolean = storage.withLock {
        when (val action = pendingPersistenceAction) {
            PendingPersistenceAction.Save -> saveCurrent()
            is PendingPersistenceAction.FinishClear, PendingPersistenceAction.DiscardClear -> clear(action)
            null -> true
        }
    }

    private suspend fun clear(action: PendingPersistenceAction): Boolean {
        if (!repository.clear()) {
            pendingPersistenceAction = action
            mutableState.update { it.copy(persistenceWarning = true) }
            return false
        }
        pendingPersistenceAction = null
        mutableState.value = PracticeSessionState()
        if (action is PendingPersistenceAction.FinishClear) {
            commandChannel.send(PracticeSessionCommand.SessionFinished(action.sourceSetId, action.reason))
        }
        return true
    }

    private suspend fun requestStep(offset: Int, isPlaying: Boolean) {
        val updated = transition { current, session ->
            val index = session.currentStepIndex + offset
            if (session.pendingStepIndex != null || index !in session.steps.indices) return
            current.copy(session = session.copy(pendingStepIndex = index))
        } ?: return
        val session = requireNotNull(updated.session)
        commandChannel.send(PracticeSessionCommand.ApplyStep(requireNotNull(session.pendingStepIndex), isPlaying, session.id))
        persist(session.id)
    }

    private inline fun transition(
        transform: (PracticeSessionState, ActivePracticeSession) -> PracticeSessionState,
    ): PracticeSessionState? {
        while (true) {
            val current = mutableState.value
            val session = current.session ?: return null
            if (current.finishing) return null
            val next = transform(current, session)
            if (mutableState.compareAndSet(current, next)) return next
        }
    }

    internal suspend fun persist(sessionId: String) {
        storage.withLock {
            if (state.value.session?.id == sessionId && !state.value.finishing) saveCurrent()
        }
    }

    private suspend fun saveCurrent(): Boolean {
        val session = state.value.session ?: return false
        val now = nowMillis().coerceAtLeast(0L)
        val saved = repository.save(session.copy(lastCheckpointAtEpochMillis = now))
        pendingPersistenceAction = if (saved) null else PendingPersistenceAction.Save
        mutableState.update { current ->
            if (current.session?.id != session.id || current.finishing) current
            else current.copy(
                session = if (saved) current.session.copy(lastCheckpointAtEpochMillis = now) else current.session,
                persistenceWarning = !saved,
            )
        }
        return saved
    }

    private fun uniqueSessionId(): String {
        var candidate: String
        do {
            candidate = nextId()
        } while (candidate.isBlank())
        return candidate
    }

    private companion object {
        const val CHECKPOINT_INTERVAL_MILLIS = 5_000L
    }

    private sealed interface PendingPersistenceAction {
        data object Save : PendingPersistenceAction
        data class FinishClear(
            val sourceSetId: String,
            val reason: PracticeSessionFinishReason,
        ) : PendingPersistenceAction
        data object DiscardClear : PendingPersistenceAction
    }
}
