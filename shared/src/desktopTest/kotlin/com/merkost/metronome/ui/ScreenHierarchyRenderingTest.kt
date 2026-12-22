package com.merkost.metronome.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.AppBottomSheetBody
import com.merkost.metronome.components.PracticeSetStepRow
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.screens.PracticeHubAction
import com.merkost.metronome.screens.PracticeHubContent
import com.merkost.metronome.screens.PracticeHubState
import com.merkost.metronome.screens.PracticeTool
import com.merkost.metronome.screens.RhythmContent
import com.merkost.metronome.screens.SettingsActions
import com.merkost.metronome.screens.SettingsScreenContent
import com.merkost.metronome.screens.SettingsUiState
import com.merkost.metronome.screens.TempoChoices
import com.merkost.metronome.screens.TempoChoicesContent
import com.merkost.metronome.ui.theme.Typography
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ScreenHierarchyRenderingTest {
    @Test
    fun scrolledSheetKeepsTitleAndDismissalVisible() = runDesktopComposeUiTest(width = 640, height = 860) {
        var closes = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1.5f)) {
                MaterialTheme(typography = Typography) {
                    AppBottomSheetBody("Practice", { closes++ }) {
                        repeat(24) { Text("Line $it", Modifier.fillMaxWidth().heightIn(min = 48.dp)) }
                    }
                }
            }
        }
        onNodeWithText("Line 23").performScrollTo().assertIsDisplayed()
        onNodeWithText("Practice").assertIsDisplayed()
        onNodeWithContentDescription("Close Practice").assertIsDisplayed().performClick()
        assertEquals(1, closes)
    }

    @Test
    fun relatedSettingsAreTogetherAndHistoryFollowsInstrumentControls() = runDesktopComposeUiTest(width = 400, height = 2300) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MaterialTheme(typography = Typography) {
                    SettingsScreenContent(SettingsUiState(practiceSummary = "Recent practice"), SettingsActions(), {})
                }
            }
        }
        val labels = listOf("Audio", "Playback", "Appearance", "Beat display", "Practice data", "Recent practice", "Help")
        val positions = labels.map { onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertTrue(positions.zipWithNext().all { (a, b) -> a < b }, labels.zip(positions).toString())
    }

    @Test
    fun rhythmOwnsTheOptionalPhraseAccent() = runDesktopComposeUiTest(width = 720, height = 1800) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(typography = Typography) {
                    AppBottomSheetBody("Rhythm", {}) {
                        RhythmContent(MetronomeState(), -1, false, {}, {}, {}, { _, _ -> }, {})
                    }
                }
            }
        }
        onNodeWithText("Phrase").performScrollTo().performClick()
        onNodeWithText("Accents the first bar of each phrase").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backAndCloseAreIndependentInANestedTool() = runDesktopComposeUiTest(width = 640, height = 550) {
        var closes = 0
        var backs = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(typography = Typography) {
                    AppBottomSheetBody("Tempo trainer", { closes++ }, onBack = { backs++ }) {
                        repeat(20) { Text("Line $it", Modifier.fillMaxWidth().heightIn(min = 48.dp)) }
                    }
                }
            }
        }
        onNodeWithText("Line 19").performScrollTo().assertIsDisplayed()
        onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        assertEquals(1, backs)
        assertEquals(0, closes)
        onNodeWithContentDescription("Close Tempo trainer").assertIsDisplayed().performClick()
        assertEquals(1, backs)
        assertEquals(1, closes)
    }

    @Test
    fun allPracticeDestinationsFitOnAShortPhone() = practiceDestinations(false)

    @Test
    fun everyPracticeDestinationRemainsReachableAtDoubleSizeInRtl() = practiceDestinations(true)

    private fun practiceDestinations(large: Boolean) = runDesktopComposeUiTest(width = if (large) 640 else 720, height = 1200) {
        val actions = mutableListOf<PracticeHubAction>()
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, if (large) 2f else 1f),
                LocalLayoutDirection provides if (large) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(typography = Typography) {
                    AppBottomSheetBody("Practice", {}) {
                        PracticeHubContent(PracticeHubState(0, 0, 5, 0), actions::add)
                    }
                }
            }
        }
        val destinations = listOf(
            "Try a warm-up" to PracticeHubAction.WarmUp,
            "Timer" to PracticeTool.Timer,
            "Music stand" to PracticeHubAction.MusicStand,
            "Tempo trainer" to PracticeTool.TempoTrainer,
            "Gap trainer" to PracticeTool.GapTrainer,
            "Gig mode" to PracticeHubAction.Gig,
            "Practice sets" to PracticeHubAction.Sets,
            "Presets" to PracticeHubAction.Presets,
            "Practice data" to PracticeTool.Data,
        )
        destinations.forEach { (label, _) ->
            val target = onNodeWithText(label)
            if (large) target.performScrollTo()
            val bounds = target.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.width >= 96f && bounds.height >= 96f, "$label $bounds")
            if (!large) assertTrue(bounds.height == target.fetchSemanticsNode().size.height.toFloat(), "$label $bounds")
            target.performClick()
        }
        assertEquals(destinations.map { it.second }, actions)
    }

    @Test
    fun tempoShowsSpeedsWithUnitsAndASeparatePathToSavedSetups() = runDesktopComposeUiTest(width = 720, height = 1160) {
        var tempo = 0
        var manage = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(typography = Typography) {
                    AppBottomSheetBody("Tempo", {}) {
                        TempoChoicesContent(TempoChoices(110), { tempo = it }, {}, {}, { manage++ })
                    }
                }
            }
        }
        listOf("Tempo trainer", "Gap trainer", "Practice sets", "Subdivision", "Phrase").forEach {
            onAllNodesWithText(it).assertCountEquals(0)
        }
        val andante = onNodeWithContentDescription("Andante · 80 BPM").assertIsDisplayed()
        assertTrue(!andante.fetchSemanticsNode().config.contains(SemanticsProperties.Text))
        andante.performClick()
        assertEquals(80, tempo)
        onNodeWithText("Manage presets").performClick()
        assertEquals(1, manage)
    }

    @Test
    fun aNewTargetBringsBothSteppersIntoView() = runDesktopComposeUiTest(width = 648, height = 800) {
        val state = MetronomeState()
        val preset = PracticePreset("a", "Easy start", 0, null, false, 0, 60, state.timeSignature, state.subdivision, state.beats, false)
        val target = mutableStateOf<PracticeStepTarget>(PracticeStepTarget.None)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(typography = Typography) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.height(172.dp))
                        PracticeSetStepRow(
                            0, PracticeSetStep("first", "a", target.value), preset, false, false, true,
                            { target.value = it }, {}, {}, {}, expanded = true, onToggle = {}, onEditTempo = {},
                        )
                    }
                }
            }
        }
        onNodeWithText("Bars").performScrollTo().assertIsDisplayed().performClick()
        waitForIdle()
        for (action in listOf("Decrease", "Increase")) {
            val bounds = onNodeWithContentDescription("Bars, $action").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.height >= 96f, "$action $bounds")
        }
    }

    @Test
    fun aSetOpensAsASequenceBeforeShowingTheTargetEditor() = runDesktopComposeUiTest(width = 720, height = 960) {
        val state = MetronomeState()
        val expanded = mutableStateOf(false)
        val preset = PracticePreset("a", "Easy start", 0, null, false, 0, 60, state.timeSignature, state.subdivision, state.beats, false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(typography = Typography) {
                    PracticeSetStepRow(
                        0, PracticeSetStep("first", "a", PracticeStepTarget.Duration(2)), preset,
                        false, false, true, {}, {}, {}, {},
                        expanded = expanded.value, onToggle = { expanded.value = !expanded.value }, onEditTempo = {},
                    )
                }
            }
        }
        onNodeWithText("Easy start").assertIsDisplayed()
        onAllNodesWithText("Target").assertCountEquals(0)
        onNodeWithText("60 BPM · 4/4 · 2 min").assertIsDisplayed()
        onNodeWithText("Easy start").performClick()
        onNodeWithText("Target").assertIsDisplayed()
        onNodeWithContentDescription("Change tempo for step 1").assertIsDisplayed()
        onNodeWithText("Easy start").performClick()
        onAllNodesWithText("Target").assertCountEquals(0)
    }
}
