package com.merkost.metronome.viewModels

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import com.merkost.metronome.model.PracticeWeek
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.gig.GigSettingsStore
import com.merkost.metronome.model.ThemeMode
import com.merkost.metronome.model.AppDatastore
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.ui.theme.AppColorScheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SettingsViewModel(
    private val appDatastore: AppDatastore,
    private val gigSettingsStore: GigSettingsStore,
) : ViewModel() {

    val themeMode = appDatastore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), ThemeMode.SYSTEM)
    val colorScheme = appDatastore.colorScheme
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppColorScheme.BLACKNWHITE)
    val colorFlash = appDatastore.colorFlash
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val backgroundPlay = appDatastore.backgroundPlay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val todayTime = appDatastore.todayPracticeTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0L)
    val totalTime = appDatastore.totalTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0L)
    val currentStereo = appDatastore.stereoSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)
    val clickVolume = appDatastore.clickVolume
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 1f)
    val selectedSound = appDatastore.selectedSound
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), ClickSound.WOOD)
    val hapticEnabled = appDatastore.hapticEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val keepScreenAwake = appDatastore.keepScreenAwake
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)
    val practiceStreak = appDatastore.practiceStreak
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)

    val practiceWeek: StateFlow<PracticeWeek?> = appDatastore.practiceWeek
        .map<PracticeWeek, PracticeWeek?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    val beatDisplayStyle = appDatastore.beatDisplayStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), BeatDisplayStyle.DOTS)
    val liveActivityEnabled = appDatastore.liveActivityEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)

    val gigSettings = gigSettingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), GigSettings())

    fun onGigSettingsChanged(settings: GigSettings) {
        viewModelScope.launch { gigSettingsStore.update { settings } }
    }

    fun onColorFlashChanged(b: Boolean) {
        viewModelScope.launch {
            appDatastore.saveColorFlash(b)
        }
    }

    fun onBackgroundPlayChanged(b: Boolean) {
        viewModelScope.launch {
            appDatastore.saveBackgroundPlay(b)
        }
    }

    fun onHapticChanged(enabled: Boolean) {
        viewModelScope.launch {
            appDatastore.saveHapticEnabled(enabled)
        }
    }

    fun onKeepScreenAwakeChanged(enabled: Boolean) {
        viewModelScope.launch {
            appDatastore.saveKeepScreenAwake(enabled)
        }
    }

    fun onLiveActivityChanged(enabled: Boolean) {
        viewModelScope.launch {
            appDatastore.saveLiveActivityEnabled(enabled)
        }
    }

    fun onBeatDisplayStyleChanged(style: BeatDisplayStyle) {
        viewModelScope.launch {
            appDatastore.saveBeatDisplayStyle(style)
        }
    }

    fun onThemeModeChanged(mode: ThemeMode) {
        viewModelScope.launch { appDatastore.saveThemeMode(mode) }
    }

    fun onColorSchemeChanged(it: AppColorScheme) {
        viewModelScope.launch {
            appDatastore.saveColorScheme(it)
        }
    }

    fun onSoundChanged(sound: ClickSound) {
        viewModelScope.launch {
            appDatastore.saveSelectedSound(sound)
        }
    }

    fun onClickVolumeChanged(volume: Float) {
        viewModelScope.launch {
            appDatastore.saveClickVolume(volume.coerceIn(0f, 1f))
        }
    }

    fun onStereoChanged(stereo: Float) {
        viewModelScope.launch {
            appDatastore.saveStereo(stereo.roundToInt().coerceIn(-5, 5))
        }
    }

    fun resetTotalTime() {
        viewModelScope.launch {
            appDatastore.resetTime()
        }
    }
}
