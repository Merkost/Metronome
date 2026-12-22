package com.merkost.metronome.gig

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.flashEnabledFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class StageFocus { Tempo, Song }

enum class StageBeats { Bars, Numbers }

enum class StageFlash { Off, Accent, Beat }

internal fun StageFlash.strength(beats: List<Beat>, index: Int?, bpm: Int, reducedMotion: Boolean): Float? {
    val beat = index?.let(beats::getOrNull)
    return when {
        index == null || beat == null || reducedMotion || this == StageFlash.Off -> 0f
        !flashEnabledFor(bpm, index, beats.size) -> null
        beat == Beat.HIGH -> 1f
        this == StageFlash.Beat && beat != Beat.MUTE -> 0.6f
        else -> null
    }
}

enum class StageLook { Theme, Dark, Contrast }

enum class GigCountIn { Song, Always, Never }

data class GigSettings(
    val keepScreenAwake: Boolean = true,
    val showUpNext: Boolean = true,
    val showNotes: Boolean = true,
    val lockOnStart: Boolean = false,
    val showSetTime: Boolean = true,
    val focus: StageFocus = StageFocus.Tempo,
    val beats: StageBeats = StageBeats.Bars,
    val flash: StageFlash = StageFlash.Accent,
    val look: StageLook = StageLook.Theme,
    val countIn: GigCountIn = GigCountIn.Song,
) {
    fun countsIn(songCountIn: Boolean): Boolean = when (countIn) {
        GigCountIn.Song -> songCountIn
        GigCountIn.Always -> true
        GigCountIn.Never -> false
    }
}

class GigSettingsStore(private val dataStore: DataStore<Preferences>) {
    private companion object {
        val KeepScreenAwake = booleanPreferencesKey("GIG_KEEP_SCREEN_AWAKE")
        val ShowUpNext = booleanPreferencesKey("GIG_SHOW_UP_NEXT")
        val ShowNotes = booleanPreferencesKey("GIG_SHOW_NOTES")
        val LockOnStart = booleanPreferencesKey("GIG_LOCK_ON_START")
        val ShowSetTime = booleanPreferencesKey("GIG_SHOW_SET_TIME")
        val Focus = stringPreferencesKey("GIG_FOCUS")
        val Beats = stringPreferencesKey("GIG_BEATS")
        val Flash = stringPreferencesKey("GIG_FLASH")
        val Look = stringPreferencesKey("GIG_LOOK")
        val CountIn = stringPreferencesKey("GIG_COUNT_IN")
    }

    val settings: Flow<GigSettings> = dataStore.data.map(::read)

    suspend fun update(transform: (GigSettings) -> GigSettings) {
        dataStore.edit { preferences ->
            val next = transform(read(preferences))
            preferences[KeepScreenAwake] = next.keepScreenAwake
            preferences[ShowUpNext] = next.showUpNext
            preferences[ShowNotes] = next.showNotes
            preferences[LockOnStart] = next.lockOnStart
            preferences[ShowSetTime] = next.showSetTime
            preferences[Focus] = next.focus.name
            preferences[Beats] = next.beats.name
            preferences[Flash] = next.flash.name
            preferences[Look] = next.look.name
            preferences[CountIn] = next.countIn.name
        }
    }

    private fun read(preferences: Preferences): GigSettings {
        val defaults = GigSettings()
        return GigSettings(
            keepScreenAwake = preferences[KeepScreenAwake] ?: defaults.keepScreenAwake,
            showUpNext = preferences[ShowUpNext] ?: defaults.showUpNext,
            showNotes = preferences[ShowNotes] ?: defaults.showNotes,
            lockOnStart = preferences[LockOnStart] ?: defaults.lockOnStart,
            showSetTime = preferences[ShowSetTime] ?: defaults.showSetTime,
            focus = preferences.enum(Focus, defaults.focus),
            beats = preferences.enum(Beats, defaults.beats),
            flash = preferences.enum(Flash, defaults.flash),
            look = preferences.enum(Look, defaults.look),
            countIn = preferences.enum(CountIn, defaults.countIn),
        )
    }

    private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, fallback: T): T =
        this[key]?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback
}
