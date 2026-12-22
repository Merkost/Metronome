package com.merkost.metronome.di

import com.merkost.metronome.platform.AndroidMotionPreferences
import com.merkost.metronome.platform.MotionPreferences
import com.merkost.metronome.logging.CrashlyticsTree
import com.merkost.metronome.logging.ReleaseLogTreeProvider

import com.merkost.metronome.engine.MetronomePlayer
import com.merkost.metronome.engine.MetronomePlayerAndroid
import com.merkost.metronome.platform.AndroidAppVersionProvider
import com.merkost.metronome.platform.AndroidAudioFocusController
import com.merkost.metronome.platform.AndroidPlatformActions
import com.merkost.metronome.platform.AppVersionProvider
import com.merkost.metronome.platform.AudioFocusController
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.platform.HapticProviderAndroid
import com.merkost.metronome.platform.LiveActivityController
import com.merkost.metronome.platform.NoopLiveActivityController
import com.merkost.metronome.platform.AudioOutputStatus
import com.merkost.metronome.platform.AndroidAudioOutputStatus
import com.merkost.metronome.platform.PlatformActions
import com.merkost.metronome.platform.createDataStore
import com.merkost.metronome.review.AndroidInAppReviewRequester
import com.merkost.metronome.review.CurrentActivityProvider
import com.merkost.metronome.review.InAppReviewRequester
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

val androidModule = module {
    single<ReleaseLogTreeProvider> {
        ReleaseLogTreeProvider {
            if (Firebase.apps(androidContext()).isEmpty()) null else CrashlyticsTree()
        }
    }
    single { createDataStore(androidContext()) }
    single<MetronomePlayer> { MetronomePlayerAndroid(androidContext()) }
    single<MetronomePlayer>(named("soundPreview")) { MetronomePlayerAndroid(androidContext()) }
    single<AudioOutputStatus> { AndroidAudioOutputStatus(androidContext()) }
    single<MotionPreferences> { AndroidMotionPreferences(androidContext()) }
    single<PlatformActions> { AndroidPlatformActions(androidContext()) }
    single<AppVersionProvider> { AndroidAppVersionProvider(androidContext()) }
    single<HapticProvider> { HapticProviderAndroid(androidContext()) }
    single<LiveActivityController> { NoopLiveActivityController() }
    single<AudioFocusController> { AndroidAudioFocusController(androidContext()) }
    single<AudioFocusController>(named("soundPreview")) { AndroidAudioFocusController(androidContext(), android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) }
    single { CurrentActivityProvider(androidContext() as android.app.Application) }
    single<InAppReviewRequester> { AndroidInAppReviewRequester(get()) }
}
