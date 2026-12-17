package com.merkost.metronome.model

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.merkost.metronome.ui.theme.AppColorScheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

class AppDatastoreImpl(
    private val dataStore: DataStore<Preferences>,
    private val currentEpochDay: () -> Long = {
        Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()
    },
) : AppDatastore {

    companion object {
        private val TOTAL_TIME = longPreferencesKey("TOTAL_TIME")
        private val STEREO = intPreferencesKey("STEREO")
        private val CLICK_VOLUME = floatPreferencesKey("CLICK_VOLUME")
        private val COLOR_SCHEME = intPreferencesKey("COLOR_SCHEME")
        private val COLOR_FLASH = booleanPreferencesKey("COLOR_FLASH")
        private val BACKGROUND_PLAY = booleanPreferencesKey("BACKGROUND_PLAY")
        private val SELECTED_SOUND = stringPreferencesKey("SELECTED_SOUND")
        private val HAPTIC_ENABLED = booleanPreferencesKey("HAPTIC_ENABLED")
        private val ONBOARDING_COMPLETE = booleanPreferencesKey("ONBOARDING_COMPLETE")
        private val LAST_SEEN_RELEASE_VERSION = stringPreferencesKey("LAST_SEEN_RELEASE_VERSION")
        private val THEME_MODE = stringPreferencesKey("THEME_MODE")
        private val TIME_SIGNATURE = stringPreferencesKey("TIME_SIGNATURE")
        private val LAST_BPM = intPreferencesKey("LAST_BPM")
        private val BEAT_PATTERNS = TimeSignature.entries.associateWith { stringPreferencesKey("BEAT_PATTERN_${it.name}") }
        private val TRAINER_START_BPM = intPreferencesKey("TRAINER_START_BPM")
        private val TRAINER_END_BPM = intPreferencesKey("TRAINER_END_BPM")
        private val TRAINER_INCREMENT = intPreferencesKey("TRAINER_INCREMENT")
        private val TRAINER_BARS_PER_STEP = intPreferencesKey("TRAINER_BARS_PER_STEP")
        private val TRAINER_STEP_MODE = stringPreferencesKey("TRAINER_STEP_MODE")
        private val LAST_TIMER_MINUTES = intPreferencesKey("LAST_TIMER_MINUTES")
        private val STOP_WHEN_TIMER_ENDS = booleanPreferencesKey("STOP_WHEN_TIMER_ENDS")
        private val SUBDIVISION = stringPreferencesKey("SUBDIVISION")
        private val PHRASE_LENGTH = intPreferencesKey("PHRASE_LENGTH")
        private val GAP_PLAY_BARS = intPreferencesKey("GAP_PLAY_BARS")
        private val GAP_MUTE_BARS = intPreferencesKey("GAP_MUTE_BARS")
        private val KEEP_SCREEN_AWAKE = booleanPreferencesKey("KEEP_SCREEN_AWAKE")
        private val COUNT_IN_ENABLED = booleanPreferencesKey("COUNT_IN_ENABLED")
        private val TEMPO_DIAL_ENABLED = booleanPreferencesKey("TEMPO_DIAL_ENABLED")
        private val BEAT_DISPLAY_STYLE = stringPreferencesKey("BEAT_DISPLAY_STYLE")
        private val SAVED_TEMPOS = stringPreferencesKey("SAVED_TEMPOS")
        private val TODAY_TIME = longPreferencesKey("TODAY_TIME")
        private val TODAY_DAY = longPreferencesKey("TODAY_DAY")
        private val STREAK_DAYS = intPreferencesKey("STREAK_DAYS")
        private val LAST_PRACTICE_DAY = longPreferencesKey("LAST_PRACTICE_DAY")
        private val PRACTICE_LOG = stringPreferencesKey("PRACTICE_LOG")
        private val LIVE_ACTIVITY_ENABLED = booleanPreferencesKey("live_activity_enabled")
    }

    override val colorScheme: Flow<AppColorScheme> = dataStore.data
        .map { preferences ->
            kotlin.runCatching { AppColorScheme.entries[preferences[COLOR_SCHEME] ?: AppColorScheme.BLACKNWHITE.ordinal] }
                .getOrDefault(AppColorScheme.BLACKNWHITE)
        }

    override val colorFlash = dataStore.data
        .map { preferences ->
            preferences[COLOR_FLASH] ?: false
        }
    override val backgroundPlay = dataStore.data
        .map { preferences ->
            preferences[BACKGROUND_PLAY] ?: false
        }
    override val stereoSettings = dataStore.data.map { preferences ->
        (preferences[STEREO] ?: 0).coerceIn(-5..5)
    }

    override val stereo = stereoSettings.map { stereoGains(it) }

    override val clickVolume = dataStore.data
        .map { preferences ->
            (preferences[CLICK_VOLUME] ?: 1f).coerceIn(0f, 1f)
        }

    override suspend fun saveClickVolume(volume: Float) {
        dataStore.edit { preferences ->
            preferences[CLICK_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    override val totalTime = dataStore.data
        .map { preferences ->
            preferences[TOTAL_TIME] ?: 0L
        }

    override suspend fun saveStereo(value: Int) {
        dataStore.edit { preferences ->
            preferences[STEREO] = value
        }
    }

    override suspend fun saveColorScheme(colorScheme: AppColorScheme) {
        dataStore.edit { preferences ->
            preferences[COLOR_SCHEME] = colorScheme.ordinal
        }
    }

    override suspend fun saveColorFlash(colorFlash: Boolean) {
        dataStore.edit { preferences ->
            preferences[COLOR_FLASH] = colorFlash
        }
    }

    override suspend fun saveBackgroundPlay(backgroundPlay: Boolean) {
        dataStore.edit { preferences ->
            preferences[BACKGROUND_PLAY] = backgroundPlay
        }
    }

    override suspend fun addPracticeTime(millisByDay: Map<Long, Long>) {
        val days = millisByDay.keys.filter { millisByDay.getValue(it) > 0L }.sorted()
        if (days.isEmpty()) return
        dataStore.edit { preferences ->
            var log = PracticeLog.parse(preferences[PRACTICE_LOG])
            for (day in days) {
                val duration = millisByDay.getValue(day)
                preferences[TOTAL_TIME] = (preferences[TOTAL_TIME] ?: 0L) + duration
                val base = if (preferences[TODAY_DAY] == day) preferences[TODAY_TIME] else log[day]
                val dayTotal = (base ?: 0L) + duration
                preferences[TODAY_DAY] = day
                preferences[TODAY_TIME] = dayTotal
                log = PracticeLog.add(log, day, duration)
                val lastDay = preferences[LAST_PRACTICE_DAY]
                if (dayTotal >= PracticeLog.MIN_PRACTICE_MILLIS && (lastDay == null || day > lastDay)) {
                    val streak = preferences[STREAK_DAYS] ?: 0
                    preferences[STREAK_DAYS] = if (lastDay == day - 1) streak + 1 else 1
                    preferences[LAST_PRACTICE_DAY] = day
                }
            }
            preferences[PRACTICE_LOG] = PracticeLog.encode(log)
        }
    }

    override suspend fun resetTime() {
        dataStore.edit { preferences ->
            preferences[TOTAL_TIME] = 0L
            preferences[TODAY_TIME] = 0L
            preferences[STREAK_DAYS] = 0
            preferences.remove(LAST_PRACTICE_DAY)
            preferences.remove(PRACTICE_LOG)
        }
    }

    override val todayPracticeTime: Flow<Long> = dataStore.data
        .map { preferences ->
            if (preferences[TODAY_DAY] == currentEpochDay()) {
                preferences[TODAY_TIME] ?: 0L
            } else {
                0L
            }
        }

    override val practiceWeek: Flow<PracticeWeek> = dataStore.data
        .map { preferences -> PracticeLog.week(PracticeLog.parse(preferences[PRACTICE_LOG]), currentEpochDay()) }

    override val practiceStreak: Flow<Int> = dataStore.data
        .map { preferences ->
            val lastDay = preferences[LAST_PRACTICE_DAY] ?: return@map 0
            val today = currentEpochDay()
            if (lastDay == today || lastDay == today - 1) {
                preferences[STREAK_DAYS] ?: 0
            } else {
                0
            }
        }

    override val savedTempos: Flow<List<SavedTempo>> = dataStore.data
        .map { preferences ->
            decodeSavedTempos(preferences[SAVED_TEMPOS])
        }

    override suspend fun addSavedTempo(tempo: SavedTempo) {
        dataStore.edit { preferences ->
            val current = decodeSavedTempos(preferences[SAVED_TEMPOS])
            if (tempo in current) return@edit
            preferences[SAVED_TEMPOS] = (listOf(tempo) + current)
                .take(SavedTempo.MAX_SAVED)
                .joinToString("\n") { it.encode() }
        }
    }

    override suspend fun removeSavedTempo(tempo: SavedTempo) {
        dataStore.edit { preferences ->
            val current = decodeSavedTempos(preferences[SAVED_TEMPOS])
            preferences[SAVED_TEMPOS] = (current - tempo).joinToString("\n") { it.encode() }
        }
    }

    private fun decodeSavedTempos(raw: String?): List<SavedTempo> =
        (raw ?: "").split("\n").mapNotNull { SavedTempo.decode(it) }

    override val selectedSound: Flow<ClickSound> = dataStore.data
        .map { preferences ->
            kotlin.runCatching {
                ClickSound.valueOf(preferences[SELECTED_SOUND] ?: ClickSound.WOOD.name)
            }.getOrDefault(ClickSound.WOOD)
        }

    override suspend fun saveSelectedSound(sound: ClickSound) {
        dataStore.edit { preferences ->
            preferences[SELECTED_SOUND] = sound.name
        }
    }

    override val hapticEnabled: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[HAPTIC_ENABLED] ?: false
        }

    override suspend fun saveHapticEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[HAPTIC_ENABLED] = enabled
        }
    }

    override val onboardingComplete: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[ONBOARDING_COMPLETE] ?: false
        }

    override suspend fun saveOnboardingComplete(complete: Boolean) {
        dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETE] = complete
        }
    }

    override val themeMode: Flow<ThemeMode> = dataStore.data
        .map { preferences -> ThemeMode.fromStorageKey(preferences[THEME_MODE]) }

    override suspend fun saveThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.storageKey
        }
    }

    override val lastSeenReleaseVersion: Flow<String?> = dataStore.data
        .map { preferences ->
            preferences[LAST_SEEN_RELEASE_VERSION]
        }

    override suspend fun saveLastSeenReleaseVersion(version: String) {
        dataStore.edit { preferences ->
            preferences[LAST_SEEN_RELEASE_VERSION] = version
        }
    }

    override val manualSetup = dataStore.data.map { preferences ->
        val meter = TimeSignature.entries.firstOrNull { it.name == preferences[TIME_SIGNATURE] }
        val subdivision = Subdivision.entries.firstOrNull { it.name == preferences[SUBDIVISION] }
        val patterns = buildMap {
            for ((signature, key) in BEAT_PATTERNS) {
                val names = preferences[key]?.split(',') ?: continue
                if (names.size != signature.defaultBeats.size) continue
                val beats = names.mapNotNull { name -> Beat.entries.firstOrNull { it.name == name } }
                if (beats.size == names.size) put(signature, beats)
            }
        }
        ManualSetup(
            bpm = preferences[LAST_BPM]?.takeIf { it in MIN_BPM..MAX_BPM } ?: DEFAULT_BPM,
            timeSignature = meter ?: TimeSignature.FOUR_FOUR,
            subdivision = subdivision ?: Subdivision.QUARTER,
            patterns = patterns,
        )
    }

    override suspend fun saveManualSetup(setup: ManualSetup) {
        dataStore.edit { preferences ->
            preferences[LAST_BPM] = setup.bpm
            preferences[TIME_SIGNATURE] = setup.timeSignature.name
            preferences[SUBDIVISION] = setup.subdivision.name
            for ((signature, key) in BEAT_PATTERNS) {
                val pattern = setup.patterns[signature]
                if (pattern == null) preferences.remove(key)
                else preferences[key] = pattern.joinToString(",") { it.name }
            }
        }
    }

    override val lastTrainerConfig: Flow<GradualTempoConfig?> = dataStore.data
        .map { preferences ->
            val start = preferences[TRAINER_START_BPM] ?: return@map null
            val end = preferences[TRAINER_END_BPM] ?: return@map null
            GradualTempoConfig(
                startBpm = start.coerceIn(MIN_BPM, MAX_BPM),
                endBpm = end.coerceIn(MIN_BPM, MAX_BPM),
                increment = (preferences[TRAINER_INCREMENT] ?: 2).coerceAtLeast(1),
                barsPerStep = (preferences[TRAINER_BARS_PER_STEP] ?: 4).coerceAtLeast(1),
                stepMode = TempoStepMode.fromStorageKey(preferences[TRAINER_STEP_MODE]),
            )
        }

    override suspend fun saveLastTrainerConfig(config: GradualTempoConfig) {
        dataStore.edit { preferences ->
            preferences[TRAINER_START_BPM] = config.startBpm
            preferences[TRAINER_END_BPM] = config.endBpm
            preferences[TRAINER_INCREMENT] = config.increment
            preferences[TRAINER_BARS_PER_STEP] = config.barsPerStep
            preferences[TRAINER_STEP_MODE] = config.stepMode.name
        }
    }

    override val phraseLength: Flow<Int> = dataStore.data
        .map { preferences -> (preferences[PHRASE_LENGTH] ?: 0).takeIf { it in PHRASE_LENGTHS } ?: 0 }

    override suspend fun savePhraseLength(bars: Int) {
        dataStore.edit { preferences ->
            preferences[PHRASE_LENGTH] = bars.takeIf { it in PHRASE_LENGTHS } ?: 0
        }
    }

    override val lastTimerMinutes: Flow<Int> = dataStore.data
        .map { preferences ->
            (preferences[LAST_TIMER_MINUTES] ?: 15).coerceIn(1, 120)
        }

    override suspend fun saveLastTimerMinutes(minutes: Int) {
        dataStore.edit { preferences ->
            preferences[LAST_TIMER_MINUTES] = minutes
        }
    }

    override val stopWhenTimerEnds: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[STOP_WHEN_TIMER_ENDS] ?: false }

    override suspend fun saveStopWhenTimerEnds(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[STOP_WHEN_TIMER_ENDS] = enabled
        }
    }

    override val lastGapConfig: Flow<GapTrainerConfig?> = dataStore.data
        .map { preferences ->
            val playBars = preferences[GAP_PLAY_BARS] ?: return@map null
            val muteBars = preferences[GAP_MUTE_BARS] ?: return@map null
            GapTrainerConfig(
                playBars = playBars.coerceAtLeast(1),
                muteBars = muteBars.coerceAtLeast(1),
            )
        }

    override suspend fun saveLastGapConfig(config: GapTrainerConfig) {
        dataStore.edit { preferences ->
            preferences[GAP_PLAY_BARS] = config.playBars
            preferences[GAP_MUTE_BARS] = config.muteBars
        }
    }

    override val keepScreenAwake: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[KEEP_SCREEN_AWAKE] ?: true
        }

    override suspend fun saveKeepScreenAwake(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEEP_SCREEN_AWAKE] = enabled
        }
    }

    override val countInEnabled: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[COUNT_IN_ENABLED] ?: false
        }

    override suspend fun saveCountInEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[COUNT_IN_ENABLED] = enabled
        }
    }

    override val tempoDialEnabled = dataStore.data.map { it[TEMPO_DIAL_ENABLED] ?: false }

    override suspend fun saveTempoDialEnabled(enabled: Boolean) {
        dataStore.edit { it[TEMPO_DIAL_ENABLED] = enabled }
    }

    override val beatDisplayStyle: Flow<BeatDisplayStyle> = dataStore.data
        .map { preferences ->
            kotlin.runCatching {
                BeatDisplayStyle.valueOf(preferences[BEAT_DISPLAY_STYLE] ?: BeatDisplayStyle.DOTS.name)
            }.getOrDefault(BeatDisplayStyle.DOTS)
        }

    override suspend fun saveBeatDisplayStyle(style: BeatDisplayStyle) {
        dataStore.edit { preferences ->
            preferences[BEAT_DISPLAY_STYLE] = style.name
        }
    }

    override val liveActivityEnabled: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[LIVE_ACTIVITY_ENABLED] ?: true
        }

    override suspend fun saveLiveActivityEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[LIVE_ACTIVITY_ENABLED] = enabled
        }
    }
}
