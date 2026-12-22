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

enum class StopReason { Player, Interruption }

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
    val pausedAtEpochMillis: Long? = null,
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
            cuedStepIndex = null,
            playbackIntent = PracticePlaybackIntent.Paused,
        )
        mutableState.value = PracticeSessionState(
            session = recovered,
            isRecovered = recovered != null,
            pausedAtEpochMillis = recovered?.lastCheckpointAtEpochMillis,
        )
    }

    suspend fun start(
        practiceSet: PracticeSet,
        presets: List<PracticePreset>,
        playbackMillis: Long = 0L,
        gig: Boolean = false,
    ): PracticeSessionStartResult = storage.withLock {
        if (state.value.session != null) return PracticeSessionStartResult.InvalidSet
        if (practiceSet.toDraft().validationError != null) return PracticeSessionStartResult.InvalidSet
        val presetsById = presets.associateBy(PracticePreset::id)
        val resolved = practiceSet.steps.map { step ->
            val preset = presetsById[step.presetId]
                ?: return PracticeSessionStartResult.MissingPreset(step.presetId)
            ResolvedPracticeStep(step.id, preset, step.target, step.note)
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
            playbackIntent = if (gig) PracticePlaybackIntent.Paused else PracticePlaybackIntent.Running,
            targetReached = false,
            currentStepEdited = false,
            startedAtEpochMillis = now,
            lastCheckpointAtEpochMillis = now,
            gig = gig,
        )
        if (!repository.save(session)) {
            mutableState.value = PracticeSessionState()
            return PracticeSessionStartResult.PersistenceFailed
        }
        pendingPersistenceAction = null
        mutableState.value = PracticeSessionState(session = session, playbackMillis = playbackMillis)
        commandChannel.send(PracticeSessionCommand.ApplyStep(0, atBarBoundary = false, session.id))
        if (!gig) commandChannel.send(PracticeSessionCommand.StartPlayback)
        return PracticeSessionStartResult.Started(session)
    }

    suspend fun previous(isPlaying: Boolean) = moveTo(isPlaying, cue = isPlaying) { it.targetStepIndex - 1 }

    suspend fun next(isPlaying: Boolean) = moveTo(isPlaying, cue = isPlaying) { it.targetStepIndex + 1 }

    suspend fun select(index: Int, isPlaying: Boolean) {
        val current = state.value.session ?: return
        if (index == current.currentStepIndex) cancelCue() else moveTo(isPlaying, cue = isPlaying) { index }
    }

    suspend fun restartCurrentStep(isPlaying: Boolean) = moveTo(isPlaying, cue = false) { it.currentStepIndex }

    suspend fun goNow(isPlaying: Boolean) {
        val cued = state.value.session?.cuedStepIndex ?: return
        moveTo(isPlaying, cue = false) { cued }
    }

    fun cancelCue() {
        transition { current, session -> current.copy(session = session.copy(cuedStepIndex = null)) }
    }

    suspend fun continueRecovered() {
        val now = nowMillis()
        val updated = transition { current, session ->
            if (!current.isRecovered) return
            val stale = now - (current.pausedAtEpochMillis ?: now) > STALE_SET_MILLIS
            current.copy(
                session = if (stale) session.copy(setStartedAtEpochMillis = 0L) else session,
                isRecovered = false,
                pausedAtEpochMillis = null,
            )
        } ?: return
        persist(requireNotNull(updated.session).id)
    }

    suspend fun restartSet() {
        transition { current, session ->
            current.copy(
                session = session.copy(setStartedAtEpochMillis = 0L, cuedStepIndex = null),
                isRecovered = false,
                pausedAtEpochMillis = null,
            )
        } ?: return
        moveTo(isPlaying = false, cue = false) { 0 }
    }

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

    suspend fun pause(reason: StopReason = StopReason.Player) {
        val paused = transition { current, session ->
            if (session.playbackIntent == PracticePlaybackIntent.Paused) return
            current.copy(
                session = session.copy(
                    playbackIntent = PracticePlaybackIntent.Paused,
                    pendingStepIndex = session.cuedStepIndex?.takeIf { reason == StopReason.Player }
                        ?: session.pendingStepIndex,
                    cuedStepIndex = null,
                ),
            )
        } ?: return
        commandChannel.send(PracticeSessionCommand.PausePlayback)
        persist(requireNotNull(paused.session).id)
    }

    suspend fun resume() {
        val now = nowMillis().coerceAtLeast(0L)
        val running = transition { current, session ->
            if (session.gig && current.isRecovered) return
            if (session.playbackIntent == PracticePlaybackIntent.Running) return
            val setStarted = if (session.gig && session.setStartedAtEpochMillis == 0L) now else session.setStartedAtEpochMillis
            current.copy(
                session = session.copy(playbackIntent = PracticePlaybackIntent.Running, setStartedAtEpochMillis = setStarted),
                isRecovered = false,
                pausedAtEpochMillis = null,
            )
        } ?: return
        commandChannel.send(PracticeSessionCommand.StartPlayback)
        persist(requireNotNull(running.session).id)
    }

    suspend fun markCurrentStepEdited(cancelPendingStep: Boolean = false) {
        val updated = transition { current, session ->
            val pending = if (cancelPendingStep) null else session.pendingStepIndex
            val cued = if (cancelPendingStep) null else session.cuedStepIndex
            if (session.currentStepEdited && pending == session.pendingStepIndex && cued == session.cuedStepIndex) return
            current.copy(session = session.copy(currentStepEdited = true, pendingStepIndex = pending, cuedStepIndex = cued))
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
                session = session.copy(playbackIntent = PracticePlaybackIntent.Paused, pendingStepIndex = null, cuedStepIndex = null),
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

    private suspend fun moveTo(isPlaying: Boolean, cue: Boolean, target: (ActivePracticeSession) -> Int) {
        var cued = false
        var index = 0
        val updated = transition { current, session ->
            index = target(session)
            if (session.pendingStepIndex != null || index !in session.steps.indices) return
            cued = cue && session.gig
            val moved = if (cued) session.copy(cuedStepIndex = index.takeIf { it != session.currentStepIndex })
            else session.copy(pendingStepIndex = index, cuedStepIndex = null)
            current.copy(session = moved)
        } ?: return
        if (cued) return
        val session = requireNotNull(updated.session)
        commandChannel.send(PracticeSessionCommand.ApplyStep(index, isPlaying, session.id))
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
        const val STALE_SET_MILLIS = 6 * 60 * 60 * 1_000L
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
