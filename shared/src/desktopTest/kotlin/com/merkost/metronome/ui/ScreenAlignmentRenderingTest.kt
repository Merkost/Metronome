package com.merkost.metronome.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.merkost.metronome.components.AppBottomSheetBody
import com.merkost.metronome.components.MainButtonsRow
import com.merkost.metronome.components.MainShortcuts
import com.merkost.metronome.components.MetronomeBalls
import com.merkost.metronome.components.PageScaffold
import com.merkost.metronome.components.PracticeSetStepRow
import com.merkost.metronome.components.TempoControl
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.toPresetDraft
import com.merkost.metronome.screens.ActiveTrainerContent
import com.merkost.metronome.screens.ConfigTimerContent
import com.merkost.metronome.screens.ExactTempoContent
import com.merkost.metronome.screens.InstrumentHeader
import com.merkost.metronome.screens.InstrumentLayout
import com.merkost.metronome.screens.ManualStepControls
import com.merkost.metronome.screens.PracticeHubContent
import com.merkost.metronome.screens.PracticeHubState
import com.merkost.metronome.screens.PracticeSetEditor
import com.merkost.metronome.screens.SettingsActions
import com.merkost.metronome.screens.SettingsScreenContent
import com.merkost.metronome.screens.SettingsUiState
import com.merkost.metronome.screens.SoundPickerContent
import com.merkost.metronome.screens.TrainerConfigContent
import com.merkost.metronome.screens.WelcomeScreen
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.ui.theme.Typography
import com.merkost.metronome.viewModels.PracticeSetEditorState
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ScreenAlignmentRenderingTest {
    @Test
    fun shortAndroidWelcomeShowsAllFeaturesBeforeTheButtons() = compactWelcome(320, 509)

    @Test
    fun standardAndroidWelcomeShowsAllFeaturesBeforeTheButtons() = compactWelcome(360, 616)

    private fun compactWelcome(width: Int, height: Int) = runDesktopComposeUiTest(width = width * 2, height = height * 2) {
        frame(1f, false) { WelcomeScreen(false, null, {}, {}, onHearBar = {}) }
        save("welcome-short-$width")
        val graphic = onNodeWithTag("welcomeGraphic").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(graphic.height >= 96f)
        val content = onNodeWithTag("welcomeContent").fetchSemanticsNode().boundsInRoot
        val hear = onNodeWithTag("welcomeHear").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val start = onNodeWithTag("welcomeAction").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(hear.left, start.left, 1f)
        assertEquals(hear.right, start.right, 1f)
        assertEquals(16f, start.top - hear.bottom, 1f)
        val tagline = "A steady beat, at your pace."
        textFits(tagline)
        var previous = onNodeWithText(tagline).fetchSemanticsNode().boundsInRoot.bottom
        assertEquals(1, textFits("Find your rhythm.").lineCount)
        listOf("pace", "sound", "practice").forEach { key ->
            val item = onNodeWithTag("welcomeFeature-$key").assertIsDisplayed().fetchSemanticsNode()
            assertEquals(item.size.height.toFloat(), item.boundsInRoot.height, 1f, key)
            assertEquals(hear.left, item.boundsInRoot.left, 1f)
            assertTrue(item.boundsInRoot.top - previous >= 15f, key)
            assertTrue(content.bottom - item.boundsInRoot.bottom >= 15f, key)
            previous = item.boundsInRoot.bottom
        }
    }

    @Test
    fun welcomeUsesOneColumnOnTablets() = welcome(768, false)

    @Test
    fun mirroredWelcomeAlignsWithTheAction() = welcome(320, true)

    private fun welcome(width: Int, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 1780) {
        frame(if (rtl) 2f else 1f, rtl) { WelcomeScreen(false, null, {}, {}, onHearBar = {}) }
        save("welcome-$width")
        val mark = onNodeWithTag("welcomeBrandMark").fetchSemanticsNode().boundsInRoot
        val skip = onNodeWithText("Skip").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val action = onNodeWithTag("welcomeAction").fetchSemanticsNode().boundsInRoot
        val feature = onNodeWithTag("welcomeFeature-pace").fetchSemanticsNode().boundsInRoot
        assertEquals(feature.left, action.left, 1f)
        assertEquals(feature.right, action.right, 1f)
        assertEquals(if (rtl) action.right - 28 else action.left + 28, mark.center.x, 1f)
        assertEquals(if (rtl) action.left else action.right, if (rtl) skip.left else skip.right, 1f)
        assertTrue(skip.height >= 96 && skip.width >= 96)
        textFits("Skip")
    }

    @Test
    fun largeTextUsesACompleteWordmarkOnTallPhones() = home(402, 778, scale = 1.55f)

    @Test
    fun homeHeaderStaysOverTheCentredInstrument() = home(700, 840)

    @Test
    fun wideHomeHeaderAlignsWithBothPanels() = home(1090, 700)

    @Test
    fun landscapeHeaderKeepsItsFullWidth() = home(640, 320, tools = true)

    @Test
    fun narrowHomeHeaderKeepsLargeTextControlsReachable() = home(320, 620, rtl = true)

    @Test
    fun shortHomeIncludesBothShortcutsAtDoubleTextSize() = home(320, 509, rtl = true)

    @Test
    fun extremeTextScalePreservesEachCompactTitle() = home(320, 509, rtl = true, scale = 3.2f)

    @Test
    fun narrowTrainingHeaderKeepsLargeTextControlsReachable() = home(320, 540, rtl = true, tools = true)

    private fun home(width: Int, height: Int, rtl: Boolean = false, tools: Boolean = false, scale: Float = if (rtl) 2f else 1f) =
        runDesktopComposeUiTest(width = width * 2, height = height * 2) {
            frame(scale, rtl) {
                val meter = TimeSignature.SEVEN_EIGHT
                val state = MetronomeState(rhythm = 114, timeSignature = meter, beats = meter.defaultBeats)
                InstrumentLayout(
                    topBar = { InstrumentHeader(null, meter.label, false, tools, {}, {}, {}, {}, {}) },
                    beats = {
                        Box(Modifier.fillMaxWidth().testTag("beats")) {
                            MetronomeBalls(
                                -1, state.beats, false, AppAnimations.standard(), spacingSmall, minimumTouchTargetSize,
                                BallSizeCompact, numbered = true, onBallClicked = { _, _ -> },
                            )
                        }
                    },
                    tempo = { TempoControl(state, 0, false, true, {}, {}, {}, Modifier.fillMaxSize()) },
                    shortcuts = {
                        if (!tools) MainShortcuts(ClickSound.WOOD, {}, {}, Modifier.padding(horizontal = horizontalPadding), it)
                    },
                    transport = {
                        MainButtonsRow(
                            Modifier.padding(horizontal = horizontalPadding, vertical = spacingSmall), false, state.stopWatchState,
                            null, 0L, onPlayPause = {}, onTempoTap = {}, onTimerClick = {},
                        )
                    },
                )
            }
            save(if (scale > 2f) "home-stress" else "home-$width-$height")
            if (!tools) {
                val sound = onNodeWithText("Sound").assertIsDisplayed().fetchSemanticsNode()
                val practice = onNodeWithText("Practice").assertIsDisplayed().fetchSemanticsNode()
                val play = onNodeWithContentDescription("Start metronome").fetchSemanticsNode().boundsInRoot
                for (item in listOf(sound, practice)) {
                    assertEquals(item.size.height.toFloat(), item.boundsInRoot.height, 1f)
                    assertTrue(item.boundsInRoot.height >= 96 && item.boundsInRoot.bottom <= play.top)
                }
                val soundLabel = textFits("Sound")
                val practiceLabel = textFits("Practice")
                assertEquals(1, soundLabel.lineCount)
                assertEquals(1, practiceLabel.lineCount)
                assertEquals(soundLabel.getLineBottom(0) - soundLabel.getLineTop(0), practiceLabel.getLineBottom(0) - practiceLabel.getLineTop(0), 1f)
                if (rtl) {
                    assertEquals("Wood", sound.config[SemanticsProperties.StateDescription])
                    assertEquals("Timer & trainers", practice.config[SemanticsProperties.StateDescription])
                } else {
                    textFits("Timer & trainers")
                    textFits("Wood")
                }
            }
            val beats = onNodeWithTag("beats").fetchSemanticsNode().boundsInRoot
            val settings = onNodeWithContentDescription("Settings").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val controls = (if (tools) listOf("Practice", "Sound") else listOf("Presets")) + listOf("Settings", "Open rhythm")
            val bounds = controls.map { onNodeWithContentDescription(it).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
            textFits("7/8")
            if (rtl) onNodeWithContentDescription("Metronome").assertIsDisplayed() else textFits("Metronome")
            assertEquals(if (rtl) beats.left + 56 else beats.right - 56, settings.center.x, 1f)
            assertTrue(bounds.all { it.width >= 96 && it.height >= 96 && it.bottom <= beats.top }, "$bounds")
            assertTrue(bounds.sortedBy { it.left }.zipWithNext().none { (a, b) -> a.overlaps(b) })
        }

    @Test
    fun warmUpKeepsTheTempoAndDurationUnitsOnTheirNumbers() = runDesktopComposeUiTest(width = 640, height = 1520) {
        frame(3.2f, false) {
            AppBottomSheetBody("Practice", {}) { PracticeHubContent(PracticeHubState(0, 0, 5, 0)) {} }
        }
        save("warmup-units")
        val text = onNodeWithText("60 → 72", substring = true, useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        val layout = textFits(text)
        assertEquals(layout.getLineForOffset(text.indexOf("84")), layout.getLineForOffset(text.indexOf("BPM")))
        assertEquals(layout.getLineForOffset(text.lastIndexOf("6")), layout.getLineForOffset(text.indexOf("min")))
    }

    @Test
    fun soundPreviewKeepsTheTempoWithItsUnit() = runDesktopComposeUiTest(width = 640, height = 1520) {
        frame(3.2f, false) {
            AppBottomSheetBody("Click sound", {}) { SoundPickerContent(ClickSound.WOOD, null, {}, {}) }
        }
        save("sound-units")
        val text = onNodeWithText("Choose a sound", substring = true, useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        val layout = textFits(text)
        assertEquals(layout.getLineForOffset(text.indexOf("100")), layout.getLineForOffset(text.indexOf("BPM")))
    }

    @Test
    fun oversizedPracticeHeadingKeepsTheWordTogether() = sheetTitle("Practice", false)

    @Test
    fun oversizedSoundHeadingLeavesRoomForTheList() = sheetTitle("Click sound", false)

    @Test
    fun oversizedTrainerHeadingKeepsBackAndCloseCentred() = sheetTitle("Tempo trainer", true)

    private fun sheetTitle(title: String, back: Boolean) = runDesktopComposeUiTest(width = 640, height = 920) {
        frame(3.2f, false) {
            AppBottomSheetBody(title, {}, onBack = if (back) ({}) else null) {
                Text("Controls", modifier = Modifier.testTag("controls"))
            }
        }
        save("heading-" + title.substringBefore(' ').lowercase())
        val label = onNodeWithText(title).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val close = onNodeWithContentDescription("Close $title").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val controls = onNodeWithTag("controls").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val layout = textFits(title)
        assertTrue(layout.lineCount <= title.split(' ').size)
        assertTrue(label.height <= 192f, "$title takes ${label.height / 2} dp")
        assertEquals(label.center.y, close.center.y, 1f)
        assertTrue(controls.top - label.bottom >= 15f)
        if (back) {
            val navigation = onNodeWithContentDescription("Back").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(navigation.center.y, close.center.y, 1f)
        }
    }

    @Test
    fun centredTabletToolbarFollowsItsPage() = header(768, 1f, false, "Practice sets", "Save")

    @Test
    fun compactHeaderKeepsItsActionAtTheContentEdge() = header(360, 1f, false, "Create set", "Save")

    @Test
    fun longLocalizedHeaderKeepsBothLabelsInMirroredLargeText() =
        header(320, 2f, true, "Modifier la séquence", "Enregistrer")

    private fun header(width: Int, scale: Float, rtl: Boolean, heading: String, action: String) =
        runDesktopComposeUiTest(width = width * 2, height = 740) {
            frame(scale, rtl) {
                PageScaffold(
                    title = heading,
                    onBack = {},
                    actions = {
                        Button(onClick = {}, modifier = Modifier.heightIn(min = minimumTouchTargetSize)) { Text(action) }
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                        Text(
                            "Steps",
                            Modifier.widthIn(max = maxContentWidth).fillMaxWidth().padding(horizontal = horizontalPadding).testTag("body"),
                        )
                    }
                }
            }
            save("toolbar-$width")
            val body = onNodeWithTag("body").fetchSemanticsNode().boundsInRoot
            val back = onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot
            val save = onNodeWithText(action).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val title = onNodeWithText(heading).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            textFits(heading)
            textFits(action)
            assertTrue(save.height >= 96 && back.height >= 96 && back.width >= 96, "Back $back, save $save")
            assertEquals(if (rtl) body.left else body.right, if (rtl) save.left else save.right, 1f)
            assertTrue(back.center.x in body.left..body.right, "Back must follow the content column $body, actual $back")
            assertTrue(title.bottom <= body.top && title.width > 0)
            assertTrue(!title.overlaps(save) && !back.overlaps(save))
        }

    @Test
    fun editedTempoKeepsOnlyTheRemainingDetailsInTheSubtitle() =
        stepSummary("77 BPM · 4/4", false, "Eighths · 2 min")

    @Test
    fun reorderingKeepsTheDurationAndItsUnitTogether() =
        stepSummary("Build the pulse", true, "77 BPM · 4/4 · Eighths\n2 min")

    private fun stepSummary(name: String, moving: Boolean, expected: String) =
        runDesktopComposeUiTest(width = 648, height = 380) {
            frame(1f, false) {
                val state = MetronomeState()
                val preset = PracticePreset(
                    "a", name, 0, null, false, 0, 77, state.timeSignature, Subdivision.EIGHTH, state.beats, false,
                )
                Box(Modifier.fillMaxWidth()) {
                    PracticeSetStepRow(
                        1, PracticeSetStep("step", preset.id, PracticeStepTarget.Duration(2)), preset,
                        moving, true, true, {}, {}, {}, {}, expanded = false, onToggle = {}, onEditTempo = {},
                    )
                }
            }
            save(if (moving) "step-moving" else "step-tempo")
            onNodeWithText(name, useUnmergedTree = true).assertIsDisplayed()
            textFits(expected)
        }

    @Test
    fun setEditorActionsFollowTheStepColumn() = editor(360, false)

    @Test
    fun setEditorActionsRespectMirroredLargeText() = editor(320, true)

    private fun editor(width: Int, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 1670) {
        val state = MetronomeState()
        val preset = PracticePreset("a", "Easy start", 0, null, false, 0, 60, state.timeSignature, state.subdivision, state.beats, false)
        val presets = listOf(preset, preset.copy(id = "b", name = "Full speed", bpm = 114))
        val steps = presets.map { PracticeSetStep(it.id, it.id, PracticeStepTarget.Bars(8)) }
        val editor = mutableStateOf(PracticeSetEditorState("set", 0, "Warm-up", steps))
        frame(if (rtl) 2f else 1f, rtl) {
            PracticeSetEditor(
                editor = editor.value,
                presets = presets,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onNameChanged = {},
                onSave = {},
                setup = state.toPresetDraft(false, "Warm-up"),
                onAddCurrent = {},
                onSetStepTempo = { _, _, _ -> },
                onAddPreset = {},
                onRemoveStep = {},
                onMoveStep = { _, _ -> },
                onTargetChange = { _, _ -> },
                onNoteChange = { _, _ -> },
                onReorderingChanged = { editor.value = editor.value.copy(isReordering = it) },
            )
        }
        save("editor-$width")
        val add = onNodeWithText("Add step").fetchSemanticsNode().boundsInRoot
        val save = onNodeWithText("Save").fetchSemanticsNode().boundsInRoot
        val stepsTitle = onNodeWithText("2 steps").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val reorder = onNodeWithText("Reorder").assertIsDisplayed()
        val text = onNodeWithText("Reorder", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val edge = if (rtl) add.left else add.right
        assertEquals(edge, if (rtl) save.left else save.right, 1f)
        assertEquals(edge, if (rtl) text.left else text.right, 1f, "Reorder label")
        assertEquals(stepsTitle.center.y, text.center.y, 2f)
        assertTrue(reorder.fetchSemanticsNode().boundsInRoot.height >= 96)
        listOf("2 steps", "Reorder", "Save", "Edit set").forEach { textFits(it) }
        val separator = if (rtl) "\n" else " · "
        for (label in listOf("2 steps", "60 BPM · 4/4${separator}8 bars", "114 BPM · 4/4${separator}8 bars")) {
            assertEquals(TextDirection.ContentOrLtr, textFits(label).layoutInput.style.textDirection, label)
        }
        reorder.performClick()
        waitForIdle()
        val done = onNodeWithText("Done", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(edge, if (rtl) done.left else done.right, 1f, "Done label")
        onNodeWithText("Done").performClick()
        onNodeWithText("Reorder").assertIsDisplayed()
    }

    @Test
    fun settingsShareAnIconAndTextColumn() = settings(360, false)

    @Test
    fun mirroredSettingsKeepTheSameInsets() = settings(680, true)

    private fun settings(width: Int, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 2100) {
        frame(if (rtl) 1.5f else 1f, rtl) {
            SettingsScreenContent(SettingsUiState(supportsDynamicColor = true, practiceSummary = "6 min practised"), SettingsActions(), {})
        }
        save("settings-$width")
        val labels = listOf("Audio", "Playback", "Beat display", "Statistics & backups", "Practice guide", "What's new", "About", "Open web app", "Suby")
        val positions = labels.map { label ->
            val item = onNodeWithText(label, useUnmergedTree = true)
            item.performScrollTo().assertIsDisplayed()
            val bounds = item.fetchSemanticsNode().boundsInRoot
            if (rtl) bounds.right else bounds.left
        }
        save("links-$width")
        for ((title, edge) in labels.zip(positions)) {
            assertEquals(positions.first(), edge, 1f, "Start of $title")
        }
    }

    @Test
    fun largeTextKeepsCountsBesideTheirLabelsWhenThereIsSpace() = runDesktopComposeUiTest(width = 804, height = 1748) {
        frame(1.55f, false) {
            AppBottomSheetBody("Practice", {}) { PracticeHubContent(PracticeHubState(16, 8, 5, 0)) {} }
        }
        save("practice-402")
        for ((title, value) in listOf("Practice sets" to "8", "Presets" to "16")) {
            val label = onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val count = onNodeWithText(value, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals(label.center.y, count.center.y, 1f, title)
            assertTrue(count.left - label.right >= 15f)
        }
    }

    @Test
    fun practiceToolsAndLibraryShareLabelEdges() = practice(360, false)

    @Test
    fun practiceToolsAndLibraryKeepMirroredLabelsAligned() = practice(320, true)

    private fun practice(width: Int, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 2880) {
        frame(if (rtl) 2f else 1f, rtl) {
            AppBottomSheetBody("Practice", {}) {
                PracticeHubContent(PracticeHubState(2, 1, 5, 5 * 60_000, timerActive = true)) {}
            }
        }
        save("practice-$width")
        val labels = listOf("Timer", "Tempo trainer", "Practice sets", "Presets", "Practice data")
        val positions = labels.map { label ->
            val bounds = onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            if (rtl) bounds.right else bounds.left
        }
        labels.zip(positions).forEach { (label, x) -> assertEquals(positions.first(), x, 1f, label) }
        val timer = onNodeWithText("Timer").fetchSemanticsNode().boundsInRoot
        val stand = onNodeWithText("Music stand").fetchSemanticsNode().boundsInRoot
        if (!rtl) assertEquals(timer.height, stand.height, 1f)
        assertTrue(!timer.overlaps(stand))
        labels.forEach { textFits(it) }
    }

    @Test
    fun trainerLabelsDoNotBreakBesideTheSteppersOnNarrowPhones() =
        runDesktopComposeUiTest(width = 640, height = 1910) {
            frame(1.25f, false) {
                AppBottomSheetBody("Tempo trainer", {}, onBack = {}) { TrainerConfigContent(99, 4, false, null) {} }
            }
            save("stepper-label-320")
            listOf("Start", "Target").forEach { label ->
                val text = textFits(label)
                assertEquals(1, text.lineCount, label)
                val bounds = onNodeWithText(label).fetchSemanticsNode().boundsInRoot
                val minus = onNodeWithContentDescription("$label, Decrease").fetchSemanticsNode().boundsInRoot
                val plus = onNodeWithContentDescription("$label, Increase").fetchSemanticsNode().boundsInRoot
                if (bounds.bottom <= minus.top) {
                    assertEquals((minus.center.x + plus.center.x) / 2, bounds.center.x, 1f)
                    assertTrue(minus.top - bounds.bottom >= 8f)
                } else {
                    assertEquals(minus.center.y, bounds.center.y, 1f)
                    assertTrue(minus.left - bounds.left - text.getLineRight(0) >= 15f)
                }
            }
        }

    @Test
    fun threeDigitTemposHaveSidePaddingAtDoubleTextSize() = steppers(320, 2f)

    @Test
    fun regularSteppersKeepTheSameWidthWhenCrossingOneHundred() = steppers(360, 1f)

    private fun steppers(width: Int, scale: Float) = runDesktopComposeUiTest(width = width * 2, height = 2470) {
        frame(scale, false) {
            AppBottomSheetBody("Tempo trainer", {}, onBack = {}) { TrainerConfigContent(99, 4, false, null) {} }
        }
        fun checkEntry(name: String, bpm: Int) = onNodeWithContentDescription("$name, Tempo $bpm BPM. Enter exact tempo")
            .assertIsDisplayed().let { node ->
                val bounds = node.fetchSemanticsNode().boundsInRoot
                val image = node.captureToImage()
                val pixels = IntArray(image.width * image.height)
                image.readPixels(pixels)
                val columns = pixels.indices.filter { (pixels[it] and 255) < 96 && (pixels[it] ushr 24) > 192 }
                    .map { it % image.width }
                assertTrue(columns.isNotEmpty())
                val left = columns.min()
                val right = image.width - 1 - columns.max()
                assertTrue(left >= 8 && right >= 8, "$bpm has $left and $right pixels of ink padding in $bounds")
                assertTrue(bounds.width >= 96 && bounds.height >= 96)
                bounds
            }
        save("stepper-$width")
        val before = checkEntry("Start", 99)
        val target = checkEntry("Target", 139)
        assertEquals(before.left, target.left, 1f)
        assertEquals(before.right, target.right, 1f)
        onNodeWithContentDescription("Start, Increase").performClick()
        waitForIdle()
        save("stepper-changed-$width")
        assertEquals(before, checkEntry("Start", 100))
        listOf("Start", "Target").forEach { name ->
            val minus = onNodeWithContentDescription("$name, Decrease").fetchSemanticsNode().boundsInRoot
            val plus = onNodeWithContentDescription("$name, Increase").fetchSemanticsNode().boundsInRoot
            assertTrue(minus.width >= 96 && plus.width >= 96)
            assertEquals(before.center.x, (minus.center.x + plus.center.x) / 2f, 1f)
        }
    }

    @Test
    fun manualTrainerActionsAlignInTwoColumns() = manualActions(360, 1f, false)

    @Test
    fun manualTrainerUsesTheSameStackingThresholdAsStopAndReset() = manualActions(320, 1.3f, true)

    @Test
    fun manualTrainerKeepsTheNextStepFirstInLargeText() = manualActions(320, 2f, false)

    private fun manualActions(width: Int, scale: Float, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 850) {
        var steps = 0
        frame(scale, rtl) {
            AppBottomSheetBody("Tempo trainer", {}, onBack = {}) {
                ManualStepControls(
                    config = GradualTempoConfig(100, 180, stepMode = TempoStepMode.MANUAL),
                    currentBpm = 120,
                    onStepForward = { steps++ },
                    onStepBack = { steps-- },
                )
            }
        }
        save("manual-trainer-$scale")
        listOf("Next step", "Step back").forEach { label -> assertEquals(1, textFits(label).lineCount, label) }
        val next = onNodeWithText("Next step").assertIsDisplayed()
        val back = onNodeWithText("Step back").assertIsDisplayed()
        val forward = next.fetchSemanticsNode().boundsInRoot
        val previous = back.fetchSemanticsNode().boundsInRoot
        assertTrue(forward.height >= 104f && previous.height >= 104f)
        if (scale >= 1.3f) {
            assertEquals(36f, forward.left, 1f)
            assertEquals(width * 2 - 36f, forward.right, 1f)
            assertEquals(16f, previous.top - forward.bottom, 1f)
        } else {
            assertEquals(forward.center.y, previous.center.y, 1f)
            assertEquals(forward.width, previous.width, 1f)
            assertEquals(16f, forward.left - previous.right, 1f)
        }
        next.performClick()
        assertEquals(1, steps)
        back.performClick()
        assertEquals(0, steps)
    }

    @Test
    fun activeTempoAndUnitStayTogetherInTheCentre() = activeTrainer(360, 1f)

    @Test
    fun activeTempoAndUnitStayTogetherAtDoubleTextSize() = activeTrainer(320, 2f)

    private fun activeTrainer(width: Int, scale: Float) = runDesktopComposeUiTest(width = width * 2, height = 2000) {
        frame(scale, false) {
            AppBottomSheetBody("Tempo trainer", {}, onBack = {}) {
                ActiveTrainerContent(
                    config = GradualTempoConfig(100, 220),
                    currentBpm = 120,
                    currentBar = 41,
                    isPlaying = true,
                    gapRunning = false,
                    onStepForward = {},
                    onStepBack = {},
                    onStopKeep = {},
                    onStopReset = {},
                    onEdit = {},
                )
            }
        }
        save("active-trainer-$width")
        assertEquals(1, textFits("BPM").lineCount)
        val value = onNodeWithContentDescription("120").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val unit = onNodeWithText("BPM").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(value.center.y, unit.center.y, 1f)
        assertEquals(width * 2 - unit.right, value.left, 1f)
        assertEquals(16f, unit.left - value.right, 1f)
        assertTrue(value.left >= 36f)
        val stop = onNodeWithText("Stop, keep", substring = true).fetchSemanticsNode()
        val stopText = onNodeWithText("Stop, keep", substring = true, useUnmergedTree = true).fetchSemanticsNode()
        val label = stopText.config[SemanticsProperties.Text].single().text
        val result = textFits(label)
        assertEquals(result.getLineForOffset(label.indexOf("120")), result.getLineForOffset(label.indexOf("BPM")))
        assertTrue(stopText.boundsInRoot.top - stop.boundsInRoot.top >= 15f)
        assertTrue(stop.boundsInRoot.bottom - stopText.boundsInRoot.bottom >= 15f)
        assertTrue(stopText.boundsInRoot.left - stop.boundsInRoot.left >= 15f)
        val hint = if (width == 320) "100 → 220\n+2 every 4 bars" else "100 → 220 · +2 every 4 bars"
        val rule = textFits(hint)
        assertEquals(TextAlign.Center, rule.layoutInput.style.textAlign)
        assertEquals(if (width == 320) 2 else 1, rule.lineCount)
    }

    @Test
    fun trainingSheetKeepsBackCloseAndMusicalValuesAligned() =
        runDesktopComposeUiTest(width = 640, height = 2576) {
            frame(2f, true) {
                AppBottomSheetBody("Tempo trainer", {}, onBack = {}) { TrainerConfigContent(114, 4, false, null) {} }
            }
            save("trainer-320")
            val close = onNodeWithContentDescription("Close Tempo trainer").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val back = onNodeWithContentDescription("Back").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(640f - close.center.x, back.center.x, 1f)
            assertEquals(close.center.y, back.center.y, 1f)
            assertTrue(listOf(close, back).all { it.width >= 96 && it.height >= 96 })
            textFits("Tempo trainer")
            val plus = textFits("+5")
            assertEquals(TextDirection.ContentOrLtr, plus.layoutInput.style.textDirection)
            assertTrue(plus.getBoundingBox(0).left < plus.getBoundingBox(1).left)
            val swap = onNodeWithContentDescription("Swap start and target tempos")
            val size = swap.fetchSemanticsNode().boundsInRoot
            assertTrue(size.height >= 96 && size.width >= 96, "$size")
            swap.performClick()
            val minus = textFits("−5")
            assertTrue(minus.getBoundingBox(0).left < minus.getBoundingBox(1).left)
        }

    @Test
    fun timerStatisticsKeepLongValuesSeparated() = timer(320, 1.2f, 12746)

    @Test
    fun shortTimerStatisticsKeepTheOutsideEdges() = timer(360, 1f, 39)

    private fun timer(width: Int, scale: Float, total: Int) = runDesktopComposeUiTest(width = width * 2, height = 1780) {
        frame(scale, false) {
            AppBottomSheetBody("Practice timer", {}, onBack = {}) {
                ConfigTimerContent(false, 5, 8 * 60_000L, 89, (total * 60L + 29L) * 60_000L, {})
            }
        }
        save("timer-$width")
        val items = listOf("8 min", "89 days", "$total h 29 min")
        val bounds = items.map {
            onNodeWithText(it, useUnmergedTree = true).performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        for (item in items) assertEquals(1, textFits(item).lineCount, "Wrap in $item")
        if (width == 360) {
            assertEquals(bounds.first().top, bounds.last().top, 1f)
            assertEquals(36f, bounds.first().left, 1f)
            assertEquals(684f, bounds.last().right, 1f)
        } else assertTrue(bounds.zipWithNext().all { (a,b) -> b.top >= a.bottom })
    }

    @Test
    fun tempoAdjustmentsUseTheWidthOfTheField() = exact(360, 1f, false)

    @Test
    fun mirroredTempoAdjustmentsStayBalancedAtDoubleTextSize() = exact(320, 2f, true)

    private fun exact(width: Int, scale: Float, rtl: Boolean) = runDesktopComposeUiTest(width = width * 2, height = 1400) {
        frame(scale, rtl) {
            AppBottomSheetBody("Set tempo", {}) { ExactTempoContent(114, {}, {}) }
        }
        save("exact-$width")
        val actions = listOf("−5", "÷2", "×2", "+5").map { label ->
            textFits(label)
            onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        }
        val inset = horizontalPadding.value * 2
        assertTrue(actions.all { it.width >= 96 && it.height >= 96 }, "$actions")
        assertTrue(actions.all { kotlin.math.abs(it.width - actions.first().width) <= 1f }, "$actions")
        actions.groupBy { it.top }.values.forEach { row ->
            assertEquals(inset, row.minOf { it.left }, 1f)
            assertEquals(width * 2 - inset, row.maxOf { it.right }, 1f)
            assertTrue(row.sortedBy { it.left }.zipWithNext().all { (left, right) -> right.left - left.right >= 15f })
        }
    }

    private fun ComposeUiTest.frame(scale: Float, rtl: Boolean, content: @Composable () -> Unit) {
        setContent {
            val scheme = if (rtl) AppColorScheme.MELROSE.darkColor else AppColorScheme.BLACKNWHITE.lightColor
            CompositionLocalProvider(
                LocalDensity provides Density(2f, scale),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = scheme, typography = Typography) {
                    Surface(Modifier.fillMaxSize().testTag("screen"), content = content)
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.textFits(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue(it(results))
        }
        val layout = results.single()
        assertTrue(!layout.multiParagraph.didExceedMaxLines && layout.multiParagraph.height <= layout.size.height + 1f, "Height of $text ${layout.multiParagraph.height}, ${layout.size}")
        assertTrue(layout.getLineEnd(layout.lineCount - 1, visibleEnd = true) == text.length)
        assertTrue((0 until layout.lineCount).none { layout.isLineEllipsized(it) })
        return layout
    }

    private fun ComposeUiTest.save(name: String) {
        System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
            val image = Image.makeFromBitmap(onNodeWithTag("screen").captureToImage().asSkiaBitmap())
            File(dir, "$name.png").writeBytes(requireNotNull(image.encodeToData()).bytes)
        }
    }
}
