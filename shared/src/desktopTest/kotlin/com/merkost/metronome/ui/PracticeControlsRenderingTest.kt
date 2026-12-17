package com.merkost.metronome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.TrendingUp
import com.merkost.metronome.components.PracticeHistory
import com.merkost.metronome.components.PracticeSessionStrip
import com.merkost.metronome.components.StatusStrip
import com.merkost.metronome.components.StatusStripAction
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.PracticeLog
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSessionState
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.practiceSets.ResolvedPracticeStep
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.screens.MusicStand
import com.merkost.metronome.screens.MusicStandState
import com.merkost.metronome.screens.PracticeSessionContent
import com.merkost.metronome.screens.SessionStorageWarning
import com.merkost.metronome.screens.TrainerConfigContent
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.ui.theme.Typography
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class PracticeControlsRenderingTest {
    @Test
    fun historySupportsTouchKeyboardAndScreenReaders() = history(rtl = false)

    @Test
    fun historyMirrorsDaysAtDoubleTextSize() = history(rtl = true)

    private fun history(rtl: Boolean) = runDesktopComposeUiTest(width = 640, height = 920, testTimeout = 20.seconds) {
        val data = mutableStateOf(PracticeLog.week(mapOf(4L to 640_000L, 5L to 900_000L, 6L to 421_000L, 7L to 19_200L), 7L))
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, if (rtl) 2f else 1f),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    PracticeHistory(data.value, Modifier.testTag("week"))
                }
            }
        }
        val chart = onNodeWithContentDescription("This week")
        fun check(label: String) {
            waitForIdle()
            assertEquals(label, chart.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        }
        check("Today, 19 s")
        onNodeWithContentDescription("Next day").assertIsNotEnabled()
        onNodeWithContentDescription("Previous day").performClick()
        check("Wednesday, 7 min")
        System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
            val image = Image.makeFromBitmap(onNodeWithTag("week").captureToImage().asSkiaBitmap())
            val name = if (rtl) "week-rtl.png" else "week.png"
            File(dir, name).writeBytes(requireNotNull(image.encodeToData()).bytes)
        }
        chart.performTouchInput { click(Offset(width * if (rtl) 0.95f else 0.05f, centerY)) }
        check("Monday, 10 min")
        onNodeWithContentDescription("Previous day").assertIsNotEnabled()
        chart.checkVisibleKeyboardFocus()
        chart.performKeyInput { pressKey(if (rtl) Key.DirectionLeft else Key.DirectionRight) }
        check("Tuesday, 15 min")
        chart.performSemanticsAction(SemanticsActions.SetProgress) { change ->
            assertFalse(change(Float.NaN))
            assertTrue(change(6f))
        }
        check("Today, 19 s")
        data.value = PracticeLog.week(mapOf(8L to 19_500L), 8L)
        check("Today, 19 s")
        onAllNodesWithText("19 s").assertCountEquals(2)
        data.value = PracticeLog.week(emptyMap(), 11L)
        check("Today, 0 min")
        onNodeWithContentDescription("Previous day").assertIsNotEnabled()
        onNodeWithContentDescription("Next day").assertIsNotEnabled()
    }

    @Test
    fun standHidesEditorsAndKeepsPlaybackReachable() = stand("stand", 360, 592)

    @Test
    fun standFitsAShortLandscapeWindow() = stand("stand-wide", 640, 290)

    @Test
    fun standMirrorsStepsAtDoubleTextSize() = stand("stand-rtl", 320, 500, scale = 2f)

    private fun stand(name: String, width: Int, height: Int, scale: Float = 1f) =
        runDesktopComposeUiTest(width = width * 2, height = height * 2, testTimeout = 20.seconds) {
            val playing = MetronomeState(rhythm = 114, playing = true, timeSignature = TimeSignature.SEVEN_EIGHT, beats = TimeSignature.SEVEN_EIGHT.defaultBeats)
            val state = mutableStateOf(MusicStandState(playing, beatIndex = 0, practice = PracticeSessionState(session(), autoAdvance = true)))
            var pauses = 0
            var advances = 0
            var exits = 0
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(2f, scale),
                    LocalLayoutDirection provides if (scale > 1f) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                        MusicStand(
                            state.value,
                            onExit = { exits++ },
                            onTogglePlayback = { pauses++ },
                            onPrevious = {},
                            onNext = { advances++ },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface).testTag("stand"),
                        )
                    }
                }
            }
            fun checkTargets() {
                for (label in listOf("Exit music stand", "Pause metronome", "Previous step", "Next step")) {
                    val bounds = onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot
                    assertTrue(bounds.width >= 95 && bounds.height >= 95, "$label $bounds")
                }
            }
            checkTargets()
            val titles = mutableListOf<TextLayoutResult>()
            onNodeWithText("Music stand").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                assertTrue(it(titles))
            }
            val title = titles.single()
            assertTrue(!title.hasVisualOverflow && title.getLineEnd(title.lineCount - 1, visibleEnd = true) == title.layoutInput.text.length)
            onNodeWithContentDescription("Beat 1, accented").assertIsDisplayed()
            onNodeWithText("114 BPM · 7/8").assertIsDisplayed()
            onNodeWithText("Next: 132 BPM", substring = true).assertIsDisplayed()
            onAllNodesWithContentDescription("Adjust tempo").assertCountEquals(0)
            onAllNodesWithContentDescription("Tap to set tempo").assertCountEquals(0)
            onNodeWithContentDescription("Previous step").assertIsNotEnabled()
            System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
                val image = Image.makeFromBitmap(onNodeWithTag("stand").captureToImage().asSkiaBitmap())
                File(dir, "$name.png").writeBytes(requireNotNull(image.encodeToData()).bytes)
            }
            onNodeWithContentDescription("Next step").performClick()
            onNodeWithContentDescription("Pause metronome").performClick()
            state.value = state.value.copy(practice = PracticeSessionState(session().copy(currentStepIndex = 1)))
            onNodeWithText("Seven beat climb", substring = true).assertIsDisplayed()
            onNodeWithContentDescription("Next step").assertIsNotEnabled()
            state.value = state.value.copy(countIn = 1, resting = true)
            onNodeWithContentDescription("Count-in · 1").assertIsDisplayed()
            state.value = MusicStandState(playing, beatIndex = 3, resting = true, timerMillis = 59_500L)
            onNodeWithContentDescription("Time left, 1:00").assertIsDisplayed()
            onNodeWithContentDescription("The click is resting. Keep the pulse.").assertIsDisplayed()
            onAllNodesWithContentDescription("Beat ", substring = true).assertCountEquals(0)
            onAllNodesWithContentDescription("Next step").assertCountEquals(0)
            state.value = state.value.copy(
                resting = false, trainer = GradualTempoConfig(114, 132, 2, 4, TempoStepMode.MANUAL),
            )
            onNodeWithContentDescription("Step back").assertIsNotEnabled()
            onNodeWithContentDescription("Next step").performClick()
            state.value = MusicStandState(playing.copy(playing = false))
            onNodeWithContentDescription("Start metronome").assertIsDisplayed()
            onNodeWithContentDescription("Exit music stand").performClick()
            assertEquals(listOf(1, 2, 1), listOf(pauses, advances, exits))
        }

    @Test
    fun sessionStripShowsSecondPrecisionAndKeepsActionsSeparate() = runDesktopComposeUiTest(width = 720, height = 620) {
        val current = mutableStateOf(session())
        var opened = 0
        var previous = 0
        var next = 0
        var finish = 0
        var retries = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(typography = Typography) {
                    Column(Modifier.fillMaxSize().padding(horizontalPadding)) {
                        SessionStorageWarning(onRetry = { retries++ })
                        PracticeSessionStrip(
                            session = current.value,
                            modifier = Modifier.testTag("session-strip"),
                            isRecovered = false,
                            autoAdvance = true,
                            onPrevious = { previous++ },
                            onNext = { next++ },
                            onFinish = { finish++ },
                            onOpen = { opened++ },
                        )
                    }
                }
            }
        }
        onNodeWithText("Retry").performClick()
        assertEquals(1, retries)
        onNodeWithContentDescription("Previous step").assertIsNotEnabled()
        onNodeWithText("Step 1 of 2 · 0:19 / 1:00").assertIsDisplayed().performClick()
        onNodeWithText("Next: 132 BPM · 7/8 · Auto").assertIsDisplayed()
        assertEquals(1, opened)
        onNodeWithTag("session-strip").performTouchInput { click(Offset(centerX, height - 20f)) }
        assertEquals(2, opened)
        onNodeWithContentDescription("Next step").performClick()
        assertEquals(1, next)
        current.value = current.value.copy(pendingStepIndex = 1)
        waitForIdle()
        onNodeWithContentDescription("Next step").assertIsNotEnabled()
        onNodeWithText("Changing at the next bar", substring = true).assertIsDisplayed()
        current.value = session().copy(currentStepIndex = 1, elapsedMillis = 0L)
        waitForIdle()
        onNodeWithContentDescription("Previous step").performClick()
        onNodeWithContentDescription("Finish session").performClick()
        assertEquals(1, previous)
        assertEquals(1, finish)
        assertEquals(1, next)
        assertEquals(2, opened)
    }

    @Test
    fun finalStepHasOneFinishAndAReachableAutoSwitchAtLargeText() = runDesktopComposeUiTest(width = 640, height = 1060) {
        val auto = mutableStateOf(false)
        var finishes = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
                        .verticalScroll(rememberScrollState()).padding(horizontalPadding)) {
                        PracticeSessionContent(
                            session().copy(currentStepIndex = 1, targetReached = true),
                            isRecovered = false,
                            onPrevious = {},
                            onTogglePlayback = {},
                            onNext = {},
                            onRestart = {},
                            onRequestFinish = { finishes++ },
                            autoAdvance = auto.value,
                            onAutoAdvance = { auto.value = it },
                        )
                    }
                }
            }
        }
        onNodeWithText("Target reached").performScrollTo().assertIsDisplayed()
        val control = onNodeWithContentDescription("Advance automatically", substring = true)
        control.performScrollTo().assertIsOff().performClick()
        waitForIdle()
        control.assertIsOn()
        onAllNodesWithText("Finish session").assertCountEquals(1)
        onNodeWithText("Finish session").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, finishes)
    }

    @Test
    fun trainerCanStartAtTheUpperLimitAndReverseWithAnAccurateEstimate() = runDesktopComposeUiTest(width = 720, height = 1152) {
        var started: GradualTempoConfig? = null
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(typography = Typography) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontalPadding)) {
                        TrainerConfigContent(220, 4, false, null, onStartTrainer = { started = it })
                    }
                }
            }
        }
        onNodeWithContentDescription("Target, Tempo 180 BPM. Enter exact tempo").assertIsDisplayed()
        onNodeWithContentDescription("Swap start and target tempos").performClick()
        onNodeWithContentDescription("Start, Tempo 180 BPM. Enter exact tempo").assertIsDisplayed()
        onNodeWithContentDescription("Target, Tempo 220 BPM. Enter exact tempo").assertIsDisplayed()
        onNodeWithText("+5").performScrollTo().performClick()
        onNodeWithText("1 bar").performScrollTo().performClick()
        onNodeWithText("8 bars · ≈ 0:10").performScrollTo().assertIsDisplayed()
        onNodeWithText("Start trainer & play").performScrollTo().performClick()
        assertEquals(GradualTempoConfig(180, 220, 5, 1), started)
    }

    @Test
    fun trainerActionsStayReachableBesideLargeLocalizedText() = runDesktopComposeUiTest(width = 640, height = 1080) {
        var advanced = 0
        var stopped = 0
        var edited = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(typography = Typography) {
                    StatusStrip(
                        icon = Lucide.TrendingUp,
                        title = "114 → 132 BPM",
                        caption = "Schritt 01 von 10",
                        progress = 0.1f,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { edited++ },
                        onStop = { stopped++ },
                        description = "Trainer",
                        stopLabel = "Stop",
                        action = StatusStripAction(Lucide.ChevronUp, "Advance") { advanced++ },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
            }
        }
        for (label in listOf("Trainer", "Advance", "Stop")) {
            val target = onNodeWithContentDescription(label)
            val bounds = target.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.width >= 95 && bounds.height >= 95, "$label needs 48 dp. $bounds")
            target.performClick()
        }
        assertEquals(listOf(1, 1, 1), listOf(advanced, stopped, edited))
    }

    private fun session(): ActivePracticeSession {
        val meter = TimeSignature.SEVEN_EIGHT
        val first = PracticePreset(
            "a", "First", 0L, null, false, 0, 114, meter, Subdivision.QUARTER, meter.defaultBeats, false,
        )
        return ActivePracticeSession(
            id = "session",
            sourceSetId = "set",
            setName = "Seven beat climb",
            steps = listOf(
                ResolvedPracticeStep("one", first, PracticeStepTarget.Duration(1)),
                ResolvedPracticeStep("two", first.copy(id = "b", name = "Second", bpm = 132), PracticeStepTarget.Bars(8)),
            ),
            currentStepIndex = 0,
            pendingStepIndex = null,
            elapsedMillis = 19_500L,
            completedBars = 3,
            playbackIntent = PracticePlaybackIntent.Running,
            targetReached = false,
            currentStepEdited = false,
            startedAtEpochMillis = 0L,
            lastCheckpointAtEpochMillis = 0L,
        )
    }
}
