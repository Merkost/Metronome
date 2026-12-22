package com.merkost.metronome.di

import com.merkost.metronome.logging.CrashlyticsTree
import com.merkost.metronome.logging.ReleaseLogTreeProvider

import com.merkost.metronome.engine.MetronomePlayer
import com.merkost.metronome.engine.MetronomePlayerIos
import com.merkost.metronome.platform.AppVersionProvider
import com.merkost.metronome.platform.AudioFocusController
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.platform.HapticProviderIos
import com.merkost.metronome.platform.IosAppVersionProvider
import com.merkost.metronome.platform.IosAudioFocusController
import com.merkost.metronome.platform.IosPlatformActions
import com.merkost.metronome.platform.AudioOutputStatus
import com.merkost.metronome.platform.IosMotionPreferences
import com.merkost.metronome.platform.MotionPreferences
import com.merkost.metronome.platform.IosAudioOutputStatus
import com.merkost.metronome.platform.PlatformActions
import com.merkost.metronome.platform.createDataStore
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import org.koin.core.qualifier.named
import org.koin.dsl.module

val iosModule = module {
    single<ReleaseLogTreeProvider> {
        ReleaseLogTreeProvider { if (Firebase.apps().isEmpty()) null else CrashlyticsTree() }
    }
    single { createDataStore() }
    single<MetronomePlayer> { MetronomePlayerIos() }
    single<MetronomePlayer>(named("soundPreview")) { MetronomePlayerIos() }
    single<AudioOutputStatus> { IosAudioOutputStatus() }
    single<MotionPreferences> { IosMotionPreferences() }
    single<PlatformActions> { IosPlatformActions() }
    single<AppVersionProvider> { IosAppVersionProvider() }
    single<HapticProvider> { HapticProviderIos() }
    single<AudioFocusController> { IosAudioFocusController() }
    single<AudioFocusController>(named("soundPreview")) { IosAudioFocusController() }
}
