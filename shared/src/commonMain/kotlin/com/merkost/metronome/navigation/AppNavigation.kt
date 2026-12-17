package com.merkost.metronome.navigation

import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.common_try_again
import metronome.shared.generated.resources.cancel
import metronome.shared.generated.resources.practice_finish_failed
import metronome.shared.generated.resources.practice_finish_retry
import metronome.shared.generated.resources.retry
import com.merkost.metronome.components.AppDialog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedContent
import com.merkost.metronome.model.asString
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.merkost.metronome.components.MetronomeMark
import com.merkost.metronome.engine.SoundPreviewController
import com.merkost.metronome.screens.AnimatedSplash
import com.merkost.metronome.screens.WelcomeScreen
import com.merkost.metronome.viewModels.MetronomeViewModel
import org.koin.compose.koinInject
import com.merkost.metronome.screens.MainScreen
import com.merkost.metronome.screens.PracticePresetsScreen
import com.merkost.metronome.screens.PracticeSetsScreen
import com.merkost.metronome.screens.SettingsScreen
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.DesktopAppShell
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

internal val mainNavigationSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(baseClass = androidx.navigation3.runtime.NavKey::class) {
            subclass(serializer = MainDestination.Main.serializer())
            subclass(serializer = MainDestination.Settings.serializer())
            subclass(serializer = MainDestination.PracticePresets.serializer())
            subclass(serializer = MainDestination.PracticeSets.serializer())
        }
    }
}

@Composable
fun AppNavigation() {
    val startsOnContent = LocalAppPresentation.current == AppPresentation.Desktop
    var splashComplete by rememberSaveable { mutableStateOf(startsOnContent) }

    val viewModel: MetronomeViewModel = koinInject()
    val previewController: SoundPreviewController = koinInject()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        previewController.stop()
        viewModel.onOnboardingBackgrounded()
        viewModel.flushManualSetup()
    }
    val finishFailed by remember(viewModel) {
        viewModel.practiceSessionState.map { it.finishFailed }.distinctUntilChanged()
    }.collectAsState(false)
    val onboardingLoaded by viewModel.onboardingLoaded.collectAsState()
    val onboardingVisible by viewModel.onboardingVisible.collectAsState()
    val onboardingLoadError by viewModel.onboardingLoadError.collectAsState()
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = onboardingLoaded to onboardingVisible,
            transitionSpec = { AppAnimations.fadeScaleTransform },
            label = "firstUseNavigation",
        ) { (loaded, welcome) ->
            when {
                !loaded -> Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MetronomeMark(Modifier.size(80.dp), MaterialTheme.colorScheme.primary)
                        onboardingLoadError?.let { error ->
                            Text(error.asString(), style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = viewModel::retryOnboardingLoad) { Text(stringResource(Res.string.common_try_again)) }
                        }
                    }
                }
                welcome -> WelcomeRoute(viewModel, previewController)
                else -> AppNavigationHost()
            }
        }
        if (finishFailed) {
            AppDialog(
                title = stringResource(Res.string.practice_finish_failed),
                text = stringResource(Res.string.practice_finish_retry),
                confirmLabel = stringResource(Res.string.retry),
                dismissLabel = stringResource(Res.string.cancel),
                onConfirm = viewModel::retryPracticeSessionPersistence,
                onDismiss = viewModel::cancelFailedFinish,
            )
        }
        if (!splashComplete) {
            AnimatedSplash(onFinished = { splashComplete = true })
        }
    }
}

@Composable
private fun WelcomeRoute(viewModel: MetronomeViewModel, previewController: SoundPreviewController) {
    val state by viewModel.metronomeState.collectAsState()
    val selectedSound by viewModel.onboardingInitialSound.collectAsState()
    val isSaving by viewModel.onboardingSaving.collectAsState()
    val error by viewModel.onboardingError.collectAsState()
    val hearing by previewController.activeSound.collectAsState()
    DisposableEffect(previewController) { onDispose { previewController.stop() } }
    val finish = {
        previewController.stop()
        viewModel.completeOnboarding(state.rhythm, selectedSound, startPlaying = false)
    }
    WelcomeScreen(
        isSaving = isSaving,
        error = error?.asString(),
        onComplete = finish,
        onSkip = finish,
        hearing = hearing != null,
        onHearBar = {
            if (hearing != null) previewController.stop()
            else previewController.preview(selectedSound, bpm = state.rhythm)
        },
    )
}

internal enum class LibraryParent { Practice, Tempo }

@Composable
private fun AppNavigationHost() {
    val backStack = rememberNavBackStack(
        mainNavigationSavedStateConfiguration,
        MainDestination.Main,
    )
    val navigator = remember(backStack) { AppNavigator(backStack) }
    val presentation = LocalAppPresentation.current
    val commands = LocalAppCommands.current
    val desktop = presentation == AppPresentation.Desktop
    var previewStarter by rememberSaveable { mutableStateOf(false) }
    val desktopNavigationGuard = remember { DesktopNavigationGuard() }
    var libraryParent by rememberSaveable { mutableStateOf<LibraryParent?>(null) }
    fun open(destination: MainDestination, parent: LibraryParent? = null) {
        if (desktop) {
            desktopNavigationGuard.navigate(
                current = backStack.lastOrNull() as? MainDestination ?: MainDestination.Main,
                destination = destination,
            ) {
                libraryParent = parent
                navigateDesktop(backStack, destination)
            }
        } else {
            libraryParent = parent
            navigator.navigate(destination)
        }
    }
    val navigate: (MainDestination) -> Unit = { open(it) }
    val goBack: () -> Unit = {
        if (desktop) open(MainDestination.Main, libraryParent) else navigator.goBack()
    }
    LaunchedEffect(commands, desktop) {
        if (desktop) {
            commands.collect { command ->
                when (command) {
                    is AppCommand.Navigate -> navigate(command.destination)
                    is AppCommand.RequestExit -> desktopNavigationGuard.leave(
                        backStack.lastOrNull() as? MainDestination ?: MainDestination.Main,
                        command.proceed,
                    )
                    AppCommand.Back -> goBack()
                }
            }
        }
    }
    val content: @Composable () -> Unit = {
        NavDisplay(
            backStack = backStack,
            onBack = goBack,
            transitionSpec = { if (desktop) AppAnimations.fadeThroughRoute else AppAnimations.forwardNavigation() },
            popTransitionSpec = { if (desktop) AppAnimations.fadeThroughRoute else AppAnimations.backwardNavigation() },
            predictivePopTransitionSpec = { if (desktop) AppAnimations.fadeThroughRoute else AppAnimations.backwardNavigation() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<MainDestination.Main> {
                    MainScreen(
                        returnTo = libraryParent.takeIf { backStack.lastOrNull() == MainDestination.Main },
                        onReturned = { libraryParent = null },
                        onSettingsClicked = { navigate(MainDestination.Settings) },
                        onPresetsClicked = { parent -> open(MainDestination.PracticePresets, parent) },
                        onPracticeSetsClicked = { open(MainDestination.PracticeSets, LibraryParent.Practice) },
                        onWarmUpClicked = {
                            previewStarter = true
                            open(MainDestination.PracticeSets, LibraryParent.Practice)
                        },
                    )
                }
                entry<MainDestination.PracticePresets> {
                    PracticePresetsScreen(
                        upPress = goBack,
                        onApplied = { navigate(MainDestination.Main) },
                        onOpenPracticeSets = {
                            if (desktop) navigate(MainDestination.PracticeSets) else navigator.navigateBackToOrPush(MainDestination.PracticeSets)
                        },
                    )
                }
                entry<MainDestination.PracticeSets> {
                    PracticeSetsScreen(
                        upPress = goBack,
                        previewStarter = previewStarter,
                        onPreviewHandled = { previewStarter = false },
                        onStart = { navigate(MainDestination.Main) },
                        onOpenPresets = {
                            if (desktop) navigate(MainDestination.PracticePresets) else navigator.navigateBackToOrPush(MainDestination.PracticePresets)
                        },
                    )
                }
                entry<MainDestination.Settings> {
                    SettingsScreen(upPress = goBack)
                }
            },
        )
    }
    if (desktop) {
        CompositionLocalProvider(LocalDesktopNavigationGuard provides desktopNavigationGuard) {
            DesktopAppShell(
                selectedDestination = backStack.lastOrNull() as? MainDestination ?: MainDestination.Main,
                onNavigate = navigate,
                playing = koinInject<MetronomeViewModel>().isPlaying.collectAsState().value,
                content = content,
            )
        }
    } else {
        content()
    }
}
