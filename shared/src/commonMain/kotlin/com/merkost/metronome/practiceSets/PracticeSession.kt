package com.merkost.metronome.practiceSets

import com.merkost.metronome.presets.PracticePreset

enum class PracticePlaybackIntent {
    Paused,
    Running,
}

data class ResolvedPracticeStep(
    val stepId: String,
    val preset: PracticePreset,
    val target: PracticeStepTarget,
    val note: String = "",
)

data class ActivePracticeSession(
    val id: String,
    val sourceSetId: String,
    val setName: String,
    val steps: List<ResolvedPracticeStep>,
    val currentStepIndex: Int,
    val pendingStepIndex: Int?,
    val elapsedMillis: Long,
    val completedBars: Int,
    val playbackIntent: PracticePlaybackIntent,
    val targetReached: Boolean,
    val currentStepEdited: Boolean,
    val startedAtEpochMillis: Long,
    val lastCheckpointAtEpochMillis: Long,
    val gig: Boolean = false,
    val cuedStepIndex: Int? = null,
    val setStartedAtEpochMillis: Long = 0L,
) {
    val targetStepIndex: Int
        get() = cuedStepIndex ?: currentStepIndex

    val currentStep: ResolvedPracticeStep
        get() = steps[currentStepIndex]

    val isLastStep: Boolean
        get() = currentStepIndex == steps.lastIndex

    internal val isValid: Boolean
        get() = id.isNotBlank() &&
            sourceSetId.isNotBlank() &&
            setName.isNotBlank() &&
            steps.size in 1..PracticeSet.MAX_STEPS &&
            steps.all { it.stepId.isNotBlank() && it.preset.id.isNotBlank() && it.target.isValid() } &&
            steps.map { it.stepId }.distinct().size == steps.size &&
            currentStepIndex in steps.indices &&
            pendingStepIndex?.let { it in steps.indices } != false &&
            cuedStepIndex?.let { it in steps.indices } != false &&
            setStartedAtEpochMillis >= 0L &&
            elapsedMillis >= 0L &&
            completedBars >= 0 &&
            startedAtEpochMillis >= 0L &&
            lastCheckpointAtEpochMillis >= 0L
}

internal fun ActivePracticeSession.progress(deltaMillis: Long, completedBar: Boolean): ActivePracticeSession {
    val elapsed = (elapsedMillis + deltaMillis.coerceAtLeast(0L)).coerceAtLeast(elapsedMillis)
    val bars = if (completedBar) (completedBars + 1).coerceAtLeast(completedBars) else completedBars
    val reached = when (val target = currentStep.target) {
        PracticeStepTarget.None -> false
        is PracticeStepTarget.Duration -> elapsed >= target.minutes * 60_000L
        is PracticeStepTarget.Bars -> bars >= target.count
    }
    return copy(elapsedMillis = elapsed, completedBars = bars, targetReached = targetReached || reached)
}

internal fun ActivePracticeSession.atStep(index: Int) = copy(
    currentStepIndex = index,
    pendingStepIndex = null,
    cuedStepIndex = null,
    elapsedMillis = 0L,
    completedBars = 0,
    targetReached = false,
    currentStepEdited = false,
)

internal data class PracticeBoundary(
    val session: ActivePracticeSession,
    val appliedStep: Boolean,
    val pausedAtGoal: Boolean,
)
