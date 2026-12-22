package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.ChartNoAxesColumn
import com.composables.icons.lucide.CircleHelp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MicVocal
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Timer
import com.merkost.metronome.components.AppDialog
import com.merkost.metronome.components.BeatDisplayPreview
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.components.PageScaffold
import com.merkost.metronome.components.TimestampMillisecondsFormatter
import com.merkost.metronome.components.pageContentWidth
import com.merkost.metronome.engine.SoundPreviewController
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.DEFAULT_BPM
import com.merkost.metronome.model.ThemeMode
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.practiceSummaryLine
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LocalAppPresentation
import com.merkost.metronome.platform.AppVersionProvider
import com.merkost.metronome.platform.HapticProvider
import com.merkost.metronome.platform.PlatformActions
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.viewModels.MetronomeViewModel
import com.merkost.metronome.viewModels.SettingsViewModel
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.about_guide
import metronome.shared.generated.resources.about_guide_description
import metronome.shared.generated.resources.count_in_this_step
import metronome.shared.generated.resources.settings
import metronome.shared.generated.resources.settings_background_playback
import metronome.shared.generated.resources.settings_background_playback_subtitle
import metronome.shared.generated.resources.settings_beat_display
import metronome.shared.generated.resources.settings_beat_display_description
import metronome.shared.generated.resources.settings_beat_flash
import metronome.shared.generated.resources.settings_beat_flash_subtitle
import metronome.shared.generated.resources.settings_beat_motion
import metronome.shared.generated.resources.settings_beat_motion_desktop
import metronome.shared.generated.resources.settings_count_in
import metronome.shared.generated.resources.settings_count_in_subtitle
import metronome.shared.generated.resources.settings_gig
import metronome.shared.generated.resources.settings_gig_description
import metronome.shared.generated.resources.settings_help
import metronome.shared.generated.resources.settings_help_about
import metronome.shared.generated.resources.settings_help_about_description
import metronome.shared.generated.resources.settings_keep_awake
import metronome.shared.generated.resources.settings_keep_awake_subtitle
import metronome.shared.generated.resources.settings_latest_updates
import metronome.shared.generated.resources.settings_playback
import metronome.shared.generated.resources.settings_playback_description
import metronome.shared.generated.resources.settings_playback_description_desktop
import metronome.shared.generated.resources.settings_playback_desktop_note
import metronome.shared.generated.resources.settings_practice_data
import metronome.shared.generated.resources.settings_reset_message
import metronome.shared.generated.resources.settings_reset_statistics
import metronome.shared.generated.resources.settings_reset_title
import metronome.shared.generated.resources.settings_statistics_backups
import metronome.shared.generated.resources.settings_statistics_backups_description
import metronome.shared.generated.resources.settings_style
import metronome.shared.generated.resources.settings_subtitle_desktop
import metronome.shared.generated.resources.whats_new_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private enum class SettingsSheet { Sounds, Practice, About, Guide, AboutGuide, Highlights, AboutHighlights }

internal data class SettingsUiState(
    val colorScheme: AppColorScheme = AppColorScheme.BLACKNWHITE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val tempoDialEnabled: Boolean = false,
    val tempoControlError: UiText? = null,
    val tempoPreviewBpm: Int = DEFAULT_BPM,
    val colorFlash: Boolean = false,
    val backgroundPlay: Boolean = false,
    val hapticEnabled: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val countInEnabled: Boolean = false,
    val inPracticeSession: Boolean = false,
    val liveActivityEnabled: Boolean = true,
    val beatDisplayStyle: BeatDisplayStyle = BeatDisplayStyle.DOTS,
    val stereo: Int = 0,
    val volume: Float = 1f,
    val selectedSound: ClickSound = ClickSound.WOOD,
    val previewSound: ClickSound? = null,
    val playing: Boolean = false,
    val supportsDynamicColor: Boolean = false,
    val supportsHaptics: Boolean = true,
    val version: String = "",
    val previewError: UiText? = null,
    val practiceSummary: String? = null,
    val gig: GigSettings = GigSettings(),
)

internal data class SettingsActions(
    val onColorScheme: (AppColorScheme) -> Unit = {},
    val onTheme: (ThemeMode) -> Unit = {},
    val onTempoDial: (Boolean) -> Unit = {},
    val onColorFlash: (Boolean) -> Unit = {},
    val onBackgroundPlay: (Boolean) -> Unit = {},
    val onHaptic: (Boolean) -> Unit = {},
    val onKeepScreenAwake: (Boolean) -> Unit = {},
    val onCountIn: (Boolean) -> Unit = {},
    val onLiveActivity: (Boolean) -> Unit = {},
    val onGig: (GigSettings) -> Unit = {},
    val onBeatDisplay: (BeatDisplayStyle) -> Unit = {},
    val onStereo: (Float) -> Unit = {},
    val onVolume: (Float) -> Unit = {},
    val onSoundPicker: () -> Unit = {},
    val onPreview: () -> Unit = {},
    val onPractice: () -> Unit = {},
    val onGuide: () -> Unit = {},
    val onWhatsNew: () -> Unit = {},
    val onAbout: () -> Unit = {},
    val onWeb: () -> Unit = {},
    val onSuby: () -> Unit = {},
)

@Composable
fun SettingsScreen(upPress: () -> Unit) {
    val viewModel: SettingsViewModel = koinViewModel()
    val metronome: MetronomeViewModel = koinInject()
    val platformActions: PlatformActions = koinInject()
    val hapticProvider: HapticProvider = koinInject()
    val appVersionProvider: AppVersionProvider = koinInject()
    val soundPreview: SoundPreviewController = koinInject()
    val uriHandler = LocalUriHandler.current
    val desktop = LocalAppPresentation.current == AppPresentation.Desktop
    val colorScheme by viewModel.colorScheme.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val colorFlash by viewModel.colorFlash.collectAsState()
    val backgroundPlay by viewModel.backgroundPlay.collectAsState()
    val hapticEnabled by viewModel.hapticEnabled.collectAsState()
    val keepScreenAwake by viewModel.keepScreenAwake.collectAsState()
    val tempoDialEnabled by metronome.tempoDialEnabled.collectAsState()
    val tempoControlError by metronome.tempoControlError.collectAsState()
    val metronomeState by metronome.metronomeState.collectAsState()
    val countInEnabled by metronome.countInEnabled.collectAsState()
    val practiceSession by metronome.practiceSessionState.collectAsState()
    val liveActivityEnabled by viewModel.liveActivityEnabled.collectAsState()
    val gigSettings by viewModel.gigSettings.collectAsState()
    val beatDisplayStyle by viewModel.beatDisplayStyle.collectAsState()
    val totalTime by viewModel.totalTime.collectAsState()
    val todayTime by viewModel.todayTime.collectAsState()
    val practiceStreak by viewModel.practiceStreak.collectAsState()
    val practiceWeek by viewModel.practiceWeek.collectAsState()
    val currentStereo by viewModel.currentStereo.collectAsState()
    val clickVolume by viewModel.clickVolume.collectAsState()
    val selectedSound by viewModel.selectedSound.collectAsState()
    val previewSound by soundPreview.activeSound.collectAsState()
    val previewError by soundPreview.errorMessage.collectAsState()
    val playing by metronome.isPlaying.collectAsState()
    var activeSheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var showResetConfirmation by rememberSaveable { mutableStateOf(false) }
    var showBackgroundPlayPermission by rememberSaveable { mutableStateOf(false) }
    val version = appVersionProvider.getAppVersion()?.versionName.orEmpty()

    DisposableEffect(soundPreview) {
        onDispose { soundPreview.stop() }
    }
    LaunchedEffect(playing) {
        if (playing) soundPreview.stop()
    }
    LaunchedEffect(clickVolume, currentStereo) {
        soundPreview.updateOutput(clickVolume, currentStereo)
    }
    if (!desktop && showBackgroundPlayPermission && backgroundPlay) {
        BackgroundPlayPermissionCheck(true)
    }

    val preview: (ClickSound) -> Unit = { sound ->
        if (previewSound == sound) soundPreview.stop()
        else if (!playing) soundPreview.preview(sound, volume = clickVolume, pan = currentStereo)
    }
    when (activeSheet) {
        SettingsSheet.Sounds -> SoundPickerSheet(
            selectedSound = selectedSound,
            previewSound = previewSound,
            errorMessage = previewError,
            previewEnabled = !playing,
            onSelect = { soundPreview.stop(); viewModel.onSoundChanged(it) },
            onPreview = preview,
            onDismiss = {
                soundPreview.stop()
                activeSheet = null
            },
        )
        SettingsSheet.Practice -> SettingsPracticeSheet(
            todayTime = todayTime,
            totalTime = totalTime,
            practiceStreak = practiceStreak,
            playing = playing,
            onReset = { showResetConfirmation = true },
            onDismiss = { activeSheet = null },
            week = practiceWeek,
        )
        SettingsSheet.About -> SettingsAboutSheet(
            version = version,
            onGuide = { activeSheet = SettingsSheet.AboutGuide },
            onWhatsNew = { activeSheet = SettingsSheet.AboutHighlights },
            onContact = platformActions::contactSupport,
            onRate = platformActions::rateApp,
            onWebsite = { uriHandler.openUri("https://metronome.merkost.dev/") },
            onPrivacy = { uriHandler.openUri("https://metronome.merkost.dev/privacy.html") },
            onDismiss = { activeSheet = null },
        )
        SettingsSheet.Guide -> SettingsGuideSheet(onDismiss = { activeSheet = null })
        SettingsSheet.AboutGuide -> SettingsGuideSheet(onDismiss = { activeSheet = null }, onBack = { activeSheet = SettingsSheet.About })
        SettingsSheet.AboutHighlights -> WhatsNewSheet(onDismiss = { activeSheet = null }, onBack = { activeSheet = SettingsSheet.About })
        SettingsSheet.Highlights -> WhatsNewSheet(onDismiss = { activeSheet = null })
        null -> Unit
    }
    if (showResetConfirmation) {
        AppDialog(
            title = stringResource(Res.string.settings_reset_title),
            text = stringResource(Res.string.settings_reset_message, TimestampMillisecondsFormatter.formatHuman(totalTime)),
            confirmLabel = stringResource(Res.string.settings_reset_statistics),
            destructive = true,
            onConfirm = {
                if (!playing) viewModel.resetTotalTime()
                showResetConfirmation = false
            },
            onDismiss = { showResetConfirmation = false },
        )
    }

    SettingsScreenContent(
        state = SettingsUiState(
            colorScheme = colorScheme,
            themeMode = themeMode,
            colorFlash = colorFlash,
            backgroundPlay = backgroundPlay,
            hapticEnabled = hapticEnabled,
            keepScreenAwake = keepScreenAwake,
            tempoDialEnabled = tempoDialEnabled,
            tempoControlError = tempoControlError,
            tempoPreviewBpm = metronomeState.rhythm,
            countInEnabled = countInEnabled,
            inPracticeSession = practiceSession.session != null,
            liveActivityEnabled = liveActivityEnabled,
            beatDisplayStyle = beatDisplayStyle,
            stereo = currentStereo,
            volume = clickVolume,
            selectedSound = selectedSound,
            previewSound = previewSound,
            playing = playing,
            supportsDynamicColor = platformActions.isDynamicColorSupported(),
            supportsHaptics = !desktop && hapticProvider.isSupported,
            version = version,
            previewError = previewError,
            practiceSummary = practiceSummaryLine(totalTime, practiceStreak)?.asString(),
            gig = gigSettings,
        ),
        actions = SettingsActions(
            onColorScheme = viewModel::onColorSchemeChanged,
            onTheme = viewModel::onThemeModeChanged,
            onTempoDial = metronome::onTempoDialChanged,
            onColorFlash = viewModel::onColorFlashChanged,
            onBackgroundPlay = {
                viewModel.onBackgroundPlayChanged(it)
                showBackgroundPlayPermission = it
            },
            onHaptic = viewModel::onHapticChanged,
            onKeepScreenAwake = viewModel::onKeepScreenAwakeChanged,
            onCountIn = metronome::onCountInChanged,
            onLiveActivity = viewModel::onLiveActivityChanged,
            onGig = viewModel::onGigSettingsChanged,
            onBeatDisplay = viewModel::onBeatDisplayStyleChanged,
            onStereo = viewModel::onStereoChanged,
            onVolume = viewModel::onClickVolumeChanged,
            onSoundPicker = {
                soundPreview.stop()
                activeSheet = SettingsSheet.Sounds
            },
            onPreview = { preview(selectedSound) },
            onPractice = { activeSheet = SettingsSheet.Practice },
            onGuide = { activeSheet = SettingsSheet.Guide },
            onWhatsNew = { activeSheet = SettingsSheet.Highlights },
            onAbout = { activeSheet = SettingsSheet.About },
            onWeb = { uriHandler.openUri("https://metronome.merkost.dev/app/") },
            onSuby = { uriHandler.openUri("https://subyapp.com/") },
        ),
        upPress = upPress,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreenContent(
    state: SettingsUiState,
    actions: SettingsActions,
    upPress: () -> Unit,
) {
    val desktop = LocalAppPresentation.current == AppPresentation.Desktop
    PageScaffold(
        title = stringResource(Res.string.settings),
        subtitle = if (desktop) state.practiceSummary ?: stringResource(Res.string.settings_subtitle_desktop) else null,
        onBack = upPress,
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = pageContentWidth())
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = horizontalPadding, end = horizontalPadding, top = if (desktop) 0.dp else spacingSmall, bottom = spacingLarge),
                verticalArrangement = Arrangement.spacedBy(spacingMedium),
            ) {
                SettingsSoundPanel(state, actions)
                SettingsDisclosure(
                    title = stringResource(Res.string.settings_playback),
                    description = stringResource(if (desktop) Res.string.settings_playback_description_desktop else Res.string.settings_playback_description),
                    icon = Lucide.Timer,
                ) {
                    SettingsSwitch(
                        stringResource(Res.string.settings_count_in),
                        state.countInEnabled,
                        actions.onCountIn,
                        stringResource(if (state.inPracticeSession) Res.string.count_in_this_step else Res.string.settings_count_in_subtitle),
                    )
                    if (!desktop) {
                        SettingsSwitch(stringResource(Res.string.settings_keep_awake), state.keepScreenAwake, actions.onKeepScreenAwake, stringResource(Res.string.settings_keep_awake_subtitle))
                        SettingsSwitch(stringResource(Res.string.settings_background_playback), state.backgroundPlay, actions.onBackgroundPlay, stringResource(Res.string.settings_background_playback_subtitle))
                        LiveActivitySettingsRow(state.liveActivityEnabled, actions.onLiveActivity)
                    } else {
                        Text(stringResource(Res.string.settings_playback_desktop_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SettingsDisclosure(
                    title = stringResource(Res.string.settings_gig),
                    description = stringResource(Res.string.settings_gig_description),
                    icon = Lucide.MicVocal,
                ) {
                    GigStageOptionsContent(state.gig, state.colorScheme, !desktop, actions.onGig)
                }
                SettingsAppearancePanel(state, actions)
                SettingsDisclosure(
                    title = stringResource(Res.string.settings_beat_display),
                    description = stringResource(Res.string.settings_beat_display_description),
                    icon = Lucide.SlidersHorizontal,
                ) {
                    SettingsRow(stringResource(Res.string.settings_style)) {
                        ChoiceGrid(
                            labels = BeatDisplayStyle.entries.map { stringResource(it.labelRes) },
                            selectedIndex = state.beatDisplayStyle.ordinal,
                            onSelect = { actions.onBeatDisplay(BeatDisplayStyle.entries[it]) },
                        )
                    }
                    BeatDisplayPreview(state.beatDisplayStyle)
                    SettingsSwitch(stringResource(Res.string.settings_beat_flash), state.colorFlash, actions.onColorFlash, stringResource(Res.string.settings_beat_flash_subtitle))
                    Text(stringResource(if (desktop) Res.string.settings_beat_motion_desktop else Res.string.settings_beat_motion), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SettingsGroup(stringResource(Res.string.settings_practice_data)) {
                    state.practiceSummary?.takeIf { !desktop }?.let { summary ->
                        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SettingsLink(stringResource(Res.string.settings_statistics_backups), stringResource(Res.string.settings_statistics_backups_description), Lucide.ChartNoAxesColumn, actions.onPractice)
                }
                SettingsGroup(stringResource(Res.string.settings_help)) {
                    SettingsLink(stringResource(Res.string.about_guide), stringResource(Res.string.about_guide_description), Lucide.BookOpen, actions.onGuide)
                    SettingsLink(stringResource(Res.string.whats_new_title), stringResource(Res.string.settings_latest_updates), Lucide.Sparkles, actions.onWhatsNew)
                    SettingsLink(stringResource(Res.string.settings_help_about), stringResource(Res.string.settings_help_about_description), Lucide.CircleHelp, actions.onAbout)
                    SettingsWebCard(actions.onWeb)
                }
                SettingsSubyCard(actions.onSuby)
                Text(
                    "Metronome${state.version.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}",
                    modifier = Modifier.fillMaxWidth().padding(top = spacingSmall),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    MaterialTheme(colorScheme = AppColorScheme.MELROSE.lightColor) {
        SettingsScreenContent(SettingsUiState(colorScheme = AppColorScheme.MELROSE, version = "1.4.0"), SettingsActions(), {})
    }
}

@Preview
@Composable
private fun SettingsScreenDarkPreview() {
    MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor) {
        SettingsScreenContent(SettingsUiState(colorScheme = AppColorScheme.MELROSE, version = "1.4.0"), SettingsActions(), {})
    }
}
