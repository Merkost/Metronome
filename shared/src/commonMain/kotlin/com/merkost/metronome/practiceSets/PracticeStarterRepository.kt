package com.merkost.metronome.practiceSets

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetCodec
import kotlinx.coroutines.CancellationException
import com.merkost.metronome.presets.PracticePresetDraft
import com.merkost.metronome.presets.matchesSetup
import com.merkost.metronome.presets.toPreset

private val starterPresetsKey = stringPreferencesKey("PRACTICE_PRESETS")
private val starterSetsKey = stringPreferencesKey("PRACTICE_SETS")

data class StarterNames(val presetNames: List<String>, val setName: String) {
    companion object {
        val English = StarterNames(listOf("Easy start", "Build the pulse", "Find your flow"), "A steady warm-up")
    }
}

data class PracticeStarterDraft(val name: String, val steps: List<PracticeSetStep>, val pendingPresets: List<PracticePreset>)

sealed interface PracticeStarterResult {
    data class Saved(val practiceSet: PracticeSet) : PracticeStarterResult
    data object PresetLimitReached : PracticeStarterResult
    data object SetLimitReached : PracticeStarterResult
    data object Conflict : PracticeStarterResult
    data object MissingPreset : PracticeStarterResult
    data class Invalid(val error: PracticeSetValidationError) : PracticeStarterResult
    data object StorageFailure : PracticeStarterResult
}

class PracticeStarterRepository(
    private val dataStore: DataStore<Preferences>,
    private val nextId: () -> String,
    private val nowMillis: () -> Long,
) {
    fun draft(existingPresets: List<PracticePreset>, starterNames: StarterNames = StarterNames.English): PracticeStarterDraft {
        val names = starterNames.presetNames
        val tempos = listOf(60, 72, 84)
        val pending = mutableListOf<PracticePreset>()
        val used = existingPresets.mapTo(mutableSetOf()) { it.id }
        val steps = tempos.mapIndexed { index, bpm ->
            val subdivision = if (index == 1) Subdivision.EIGHTH else Subdivision.QUARTER
            val setup = PracticePresetDraft(
                name = names[index],
                bpm = bpm,
                timeSignature = TimeSignature.FOUR_FOUR,
                subdivision = subdivision,
                beats = TimeSignature.FOUR_FOUR.defaultBeats,
                countInEnabled = false,
            )
            val preset = existingPresets.firstOrNull { it.matchesSetup(setup) }
                ?: setup.toPreset(uniqueId(used), 0L, sortPosition = existingPresets.size + pending.size)
                    .also { pending += it }
            PracticeSetStep(uniqueId(used), preset.id, PracticeStepTarget.Duration(2))
        }
        return PracticeStarterDraft(starterNames.setName, steps, pending)
    }

    fun pendingPreset(draft: PracticePresetDraft, presets: List<PracticePreset>): PracticePreset =
        draft.normalized().toPreset(
            id = uniqueId(presets.mapTo(mutableSetOf()) { it.id }),
            createdAtEpochMillis = 0L,
            sortPosition = presets.size,
        )

    suspend fun save(
        draft: PracticeSetDraft,
        pendingPresets: List<PracticePreset>,
        sourceId: String? = null,
        expectedUpdatedAtEpochMillis: Long? = null,
        songs: Boolean = false,
    ): PracticeStarterResult {
        val normalized = draft.normalized()
        normalized.validationError?.let { return PracticeStarterResult.Invalid(it) }
        var result: PracticeStarterResult = PracticeStarterResult.StorageFailure
        return try {
            dataStore.edit { preferences ->
                val storedPresets = PracticePresetCodec.read(preferences[starterPresetsKey])
                val storedSets = PracticeSetCodec.read(preferences[starterSetsKey])
                val currentPresets = storedPresets.readable
                val currentSets = storedSets.readable
                val source = currentSets.firstOrNull { it.id == sourceId }
                if (sourceId != null && (source == null || source.updatedAtEpochMillis != expectedUpdatedAtEpochMillis)) {
                    result = PracticeStarterResult.Conflict
                    return@edit
                }
                if (source == null && currentSets.size >= PracticeSet.MAX_SETS) {
                    result = PracticeStarterResult.SetLimitReached
                    return@edit
                }
                val used = (storedPresets.ids + storedSets.ids).toMutableSet()
                val additions = mutableListOf<PracticePreset>()
                val usedNames = currentPresets.mapTo(mutableSetOf()) { it.name }
                val mappings = mutableMapOf<String, String>()
                val now = nowMillis()
                val needed = normalized.steps.mapTo(mutableSetOf()) { it.presetId }
                val replaced = if (songs) pendingPresets.filter { pending -> currentPresets.any { it.id == pending.id } } else emptyList()
                pendingPresets.filter { it.id in needed && it !in replaced }.forEach { pending ->
                    if (pending.toDraft().validationError != null) {
                        result = PracticeStarterResult.StorageFailure
                        return@edit
                    }
                    val setup = pending.toDraft()
                    val existing = (currentPresets + additions).firstOrNull {
                        it.matchesSetup(setup) && (!songs || it.name == setup.normalizedName)
                    }
                    if (existing != null) {
                        mappings[pending.id] = existing.id
                    } else {
                        val id = if (pending.id.isNotBlank() && used.add(pending.id)) pending.id else uniqueId(used)
                        mappings[pending.id] = id
                        val name = if (songs) pending.name else uniqueName(pending.name, usedNames)
                        additions += pending.copy(id = id, name = name, createdAtEpochMillis = now, sortPosition = currentPresets.size + additions.size)
                    }
                }
                if (currentPresets.size + additions.size > PracticePreset.MAX_PRESETS) {
                    result = PracticeStarterResult.PresetLimitReached
                    return@edit
                }
                val steps = normalized.steps.map { it.copy(presetId = mappings[it.presetId] ?: it.presetId) }
                val availableIds = (currentPresets + additions).mapTo(mutableSetOf()) { it.id }
                if (steps.any { it.presetId !in availableIds }) {
                    result = PracticeStarterResult.MissingPreset
                    return@edit
                }
                val saved = source?.copy(
                    name = normalized.name,
                    steps = steps,
                    updatedAtEpochMillis = maxOf(now, source.updatedAtEpochMillis + 1),
                ) ?: PracticeSet(
                    id = uniqueId(used),
                    name = normalized.name,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now,
                    lastStartedAtEpochMillis = null,
                    lastCompletedAtEpochMillis = null,
                    sortPosition = currentSets.size,
                    steps = steps,
                )
                val updatedPresets = currentPresets.map { current -> replaced.firstOrNull { it.id == current.id } ?: current }
                val encodedPresets = PracticePresetCodec.encode(updatedPresets + additions)
                val updatedSets = if (source == null) currentSets + saved else currentSets.map {
                    if (it.id == source.id) saved else it
                }
                val encodedSets = PracticeSetCodec.encode(updatedSets)
                preferences[starterPresetsKey] = storedPresets.preserveUnreadable(encodedPresets)
                preferences[starterSetsKey] = storedSets.preserveUnreadable(encodedSets)
                result = PracticeStarterResult.Saved(saved)
            }
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            PracticeStarterResult.StorageFailure
        }
    }

    private fun uniqueName(base: String, used: MutableSet<String>): String {
        var name = base
        var suffix = 2
        while (!used.add(name)) {
            val ending = " (${suffix++})"
            name = base.take(PracticePreset.MAX_NAME_LENGTH - ending.length).trimEnd() + ending
        }
        return name
    }

    private fun uniqueId(used: MutableSet<String>): String {
        repeat(128) {
            val candidate = nextId()
            if (candidate.isNotBlank() && used.add(candidate)) return candidate
        }
        error("Couldn't create a unique starter ID")
    }
}
