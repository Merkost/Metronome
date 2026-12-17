package com.merkost.metronome.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.merkost.metronome.screens.SettingsAppearancePanel
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LocalAppPresentation
import com.merkost.metronome.navigation.MainDestination
import com.merkost.metronome.screens.SettingsActions
import com.merkost.metronome.screens.SettingsScreenContent
import com.merkost.metronome.screens.SettingsUiState
import com.merkost.metronome.ui.theme.AppColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class DesktopSettingsRenderingTest {
    @Test
    fun sixPalettesFitInACompactRowWithoutShrinkingTheTouchTargets() = runDesktopComposeUiTest(width = 720, height = 1000) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme {
                    Box(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
                        SettingsAppearancePanel(SettingsUiState(supportsDynamicColor = true), SettingsActions())
                    }
                }
            }
        }
        val bounds = listOf("System", "Mono", "Violet", "Blue", "Mint", "Pink").map { name ->
            val choice = hasContentDescription("$name colour scheme")
            onNode(choice and hasText(name)).assertDoesNotExist()
            onNode(choice).assertHasClickAction().fetchSemanticsNode().boundsInRoot
        }
        assertEquals(1, bounds.map { it.top }.distinct().size)
        assertTrue(bounds.all { it.width >= 96f && it.height >= 96f })
        assertTrue(bounds.zipWithNext().all { (left, right) -> left.right < right.left })
    }

    @Test
    fun sliderAndDotsAreIndependentDefaultsAndAllOtherStylesCanBeReversed() = runDesktopComposeUiTest(
        width = 640,
        height = 1040,
        testTimeout = 30.seconds,
    ) {
        val state = mutableStateOf(SettingsUiState(tempoPreviewBpm = 114))
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 2f)) {
                MaterialTheme {
                    SettingsScreenContent(
                        state = state.value,
                        actions = SettingsActions(
                            onTempoDial = { state.value = state.value.copy(tempoDialEnabled = it) },
                            onBeatDisplay = { state.value = state.value.copy(beatDisplayStyle = it) },
                        ),
                        upPress = {},
                    )
                }
            }
        }
        fun choice(label: String) = onNode(hasText(label)).performScrollTo().assertIsDisplayed()
        choice("Slider").assertIsSelected()
        choice("Dial").assertIsNotSelected().performClick()
        choice("Dial").assertIsSelected()
        choice("Beat display").performClick()
        choice("Dots").assertIsSelected()
        choice("Numbers").performClick()
        choice("Numbers").assertIsSelected()
        choice("Slider").performClick()
        choice("Numbers").assertIsSelected()
        choice("Pendulum").performClick()
        choice("Pendulum").assertIsSelected()
        choice("Dots").performClick()
        choice("Dots").assertIsSelected()
        choice("Slider").assertIsSelected()
    }

    @Test
    fun desktopSettingsKeepCountInAndMotionChoicesWithoutUnsupportedMobileControls() = runDesktopComposeUiTest(
        width = 1000,
        height = 900,
        effectContext = object : MotionDurationScale { override val scaleFactor = 1f },
        testTimeout = 30.seconds,
    ) {
        setContent {
            CompositionLocalProvider(LocalAppPresentation provides AppPresentation.Desktop, LocalDensity provides Density(1f, 1.5f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor) {
                    DesktopAppShell(MainDestination.Settings, {}) {
                        SettingsScreenContent(
                            state = SettingsUiState(supportsHaptics = false, version = "1.5.0"),
                            actions = SettingsActions(),
                            upPress = {},
                        )
                    }
                }
            }
        }
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        onNode(hasText("Beat haptics"), useUnmergedTree = true).assertDoesNotExist()
        onNode(hasText("Playback")).performScrollTo().performClick()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        onNode(hasContentDescription("Count-in. One bar before playback")).performScrollTo().assertIsDisplayed()
        listOf("Keep screen awake", "Background playback", "Live Activity", "Live Activities").forEach { label ->
            onNode(hasText(label), useUnmergedTree = true).assertDoesNotExist()
        }
        onNode(hasText("Beat display")).performScrollTo().performClick()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        onNode(hasText("Choose how each beat moves.")).performScrollTo().assertIsDisplayed()
        onNode(hasText("Animations follow your device's motion preference.")).assertDoesNotExist()
    }
}
