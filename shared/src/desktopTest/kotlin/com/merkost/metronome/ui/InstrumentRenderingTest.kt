package com.merkost.metronome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.MainButtonsRow
import com.merkost.metronome.components.MainShortcuts
import com.merkost.metronome.components.MetronomeBalls
import com.merkost.metronome.components.TempoControl
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.screens.InstrumentLayout
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.ui.theme.Typography
import org.jetbrains.skia.Image
import java.io.File
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class InstrumentRenderingTest {
    @Test
    fun defaultSliderOnCompactPhone() = instrument(360, 528, "slider", dial = false)

    @Test
    fun sliderFitsLandscape() = instrument(640, 256, "slider-wide", dial = false, meter = TimeSignature.SEVEN_EIGHT)

    @Test
    fun sliderAtLargeText() = instrument(320, 500, "slider-rtl", dial = false, scale = 2f, dark = true)

    @Test
    fun compactPhone() = instrument(360, 528, "compact")

    @Test
    fun wideWindow() = instrument(880, 492, "wide", dark = true)

    @Test
    fun tallPhone() = instrument(402, 710, "tall", dark = true)

    @Test
    fun scaledRtl() = instrument(320, 500, "rtl", scale = 2f)

    @Test
    fun sevenEight() = instrument(360, 528, "seven", meter = TimeSignature.SEVEN_EIGHT)

    @Test
    fun landscapePhone() = instrument(640, 256, "landscape", meter = TimeSignature.SEVEN_EIGHT)

    @Test
    fun shortPhoneKeepsTheTempoControlsAlignedWithTheShortcuts() = instrument(360, 476, "short")

    @Test
    fun minimumSingleRowWidthPreservesEveryBeatTarget() = instrument(336, 528, "seven-minimum", meter = TimeSignature.SEVEN_EIGHT)

    @Test
    fun shortSliderKeepsSevenBeatsAndBothActionsInView() =
        instrument(320, 445, "slider-compact-seven", scale = 2f, meter = TimeSignature.SEVEN_EIGHT, dial = false)

    @Test
    fun shortDialKeepsSevenBeatsAndBothActionsInView() =
        instrument(320, 445, "dial-compact-seven", scale = 2f, meter = TimeSignature.SEVEN_EIGHT)

    @Test
    fun narrowLargeMeter() = instrument(320, 500, "seven-rtl", scale = 2f, meter = TimeSignature.SEVEN_EIGHT)

    private fun instrument(
        width: Int,
        height: Int,
        name: String,
        dark: Boolean = false,
        dial: Boolean = true,
        scale: Float = 1f,
        meter: TimeSignature = TimeSignature.FOUR_FOUR,
    ) = runDesktopComposeUiTest(width = width * 2, height = height * 2, testTimeout = 30.seconds) {
        val state = mutableStateOf(MetronomeState(rhythm = 114, timeSignature = meter, beats = meter.defaultBeats))
        val scheme = if (dark) AppColorScheme.MELROSE.darkColor else AppColorScheme.BLACKNWHITE.lightColor
        var exact = 0
        var options = 0
        var tap = 0
        var timer = 0
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, scale),
                LocalLayoutDirection provides if (scale > 1f) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = scheme, typography = Typography) {
                    val model = state.value
                    val compact = model.beats.size > 5
                    InstrumentLayout(
                        beats = {
                            MetronomeBalls(
                                selectedIndex = -1,
                                numbered = true,
                                beats = model.beats,
                                isPlaying = model.playing,
                                animSpec = AppAnimations.standard(),
                                indicatorSize = if (compact) minimumTouchTargetSize else CircleSize,
                                arrangementSpacing = if (compact) spacingSmall else spacingLarge,
                                ballSize = if (compact) BallSizeCompact else BallSize,
                                modifier = Modifier.padding(horizontal = if (compact) 0.dp else horizontalPadding),
                                onBallClicked = { _, _ -> },
                            )
                        },
                        tempo = {
                            TempoControl(
                                dial = dial,
                                state = model,
                                countIn = 0,
                                resting = false,
                                onTempoChange = { state.value = model.copy(rhythm = it.roundToInt()) },
                                onExactTempo = { exact++ },
                                onOptions = { options++ },
                                modifier = Modifier.fillMaxSize(),
                            )
                        },
                        shortcuts = { MainShortcuts(ClickSound.WOOD, {}, {}, Modifier.padding(horizontal = horizontalPadding), it) },
                        transport = {
                            MainButtonsRow(
                                Modifier.padding(horizontal = horizontalPadding, vertical = spacingSmall),
                                model.playing, model.stopWatchState, null, 0L,
                                onPlayPause = { state.value = model.copy(playing = !it) },
                                onTempoTap = { tap++ },
                                onTimerClick = { timer++ },
                            )
                        },
                        modifier = Modifier.size(width.dp, height.dp).background(scheme.surface).testTag("instrument"),
                    )
                }
            }
        }
        waitForIdle()
        val frame = onNodeWithTag("instrument")
        System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
            val shot = Image.makeFromBitmap(frame.captureToImage().asSkiaBitmap())
            File(dir, "$name.png").writeBytes(requireNotNull(shot.encodeToData()).bytes)
        }
        val bounds = frame.fetchSemanticsNode().boundsInRoot
        fun checkTarget(label: String, target: Rect) {
            assertTrue(target.width >= 94f && target.height >= 94f, "$label must be fully accessible. $target")
            assertTrue(target.left >= bounds.left && target.right <= bounds.right && target.top >= bounds.top && target.bottom <= bounds.bottom)
        }
        val play = onNodeWithContentDescription("Start metronome").assertHasClickAction()
        checkTarget("Play", play.fetchSemanticsNode().boundsInRoot)
        for (title in listOf("Practice", "Sound")) {
            checkTarget(title, onNodeWithText(title).assertHasClickAction().fetchSemanticsNode().boundsInRoot)
        }
        if (width < 560) {
            val tempoControls = listOf("Decrease tempo by 1 BPM", "Increase tempo by 1 BPM")
                .map { onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }.sortedBy { it.left }
            val timer = onNodeWithContentDescription("Open practice timer").fetchSemanticsNode().boundsInRoot
            val tapTempo = onNodeWithContentDescription("Tap to set tempo").fetchSemanticsNode().boundsInRoot
            val expectedInset = horizontalPadding.value * 2
            assertEquals(bounds.left + expectedInset, tempoControls.first().left, 1f, "Tempo start edge")
            assertEquals(bounds.right - expectedInset, tempoControls.last().right, 1f, "Tempo end edge")
            assertEquals(bounds.center.x, play.fetchSemanticsNode().boundsInRoot.center.x, 1f)
            assertEquals(bounds.center.x, (timer.center.x + tapTempo.center.x) / 2, 1f)
            val elapsed = onNodeWithText("0:00", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tapping = onNodeWithText("Tap tempo", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals(elapsed.center.y, tapping.center.y, 1f, "Transport labels")
            if (meter == TimeSignature.SEVEN_EIGHT && width >= 336) {
                val beats = (1..7).map { onNodeWithContentDescription("Beat $it").fetchSemanticsNode().boundsInRoot }
                    .sortedBy { it.left }
                assertTrue(beats.all { it.width >= 96 && it.height >= 96 && it.top == beats.first().top })
                assertTrue(beats.zipWithNext().all { (a, b) -> b.left >= a.right })
                val inset = minOf(spacingSmall.value * 2, (bounds.width - beats.sumOf { it.width.toDouble() }.toFloat()) / 2)
                assertTrue(beats.first().left >= bounds.left + inset, "Beat gutter $inset, actual ${beats.first()}")
                assertEquals(bounds.center.x, (beats.first().left + beats.last().right) / 2, 1f)
            }
        }
        val timerTop = onNodeWithContentDescription("Open practice timer").iconTop()
        val tapTop = onNodeWithContentDescription("Tap to set tempo").iconTop()
        assertEquals(timerTop, tapTop, 4f, "Timer and tap icons must stay level at font scale $scale")
        val exactTempo = onNodeWithContentDescription("Tempo 114 BPM. Enter exact tempo").assertHasClickAction()
        checkTarget("Tempo", exactTempo.fetchSemanticsNode().boundsInRoot)
        exactTempo.performClick()
        onNodeWithContentDescription("Moderato. Open tempo controls").performClick()
        assertEquals(1, exact)
        assertEquals(1, options)
        if (dial) {
            val adjust = onNodeWithContentDescription("Adjust tempo")
            val range = adjust.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(114f, range.current)
            assertEquals(179, range.steps)
            adjust.performSemanticsAction(SemanticsActions.SetProgress) { update ->
                assertFalse(update(Float.NaN))
                assertFalse(update(114.1f))
            }
            adjust.checkVisibleKeyboardFocus()
            adjust.performKeyInput { pressKey(Key.MoveEnd) }
            waitForIdle()
            assertEquals(220, state.value.rhythm)
            onNodeWithContentDescription("Increase tempo by 1 BPM").assertIsNotEnabled()
            adjust.performKeyInput { pressKey(Key.MoveHome) }
            waitForIdle()
            assertEquals(40, state.value.rhythm)
            onNodeWithContentDescription("Decrease tempo by 1 BPM").assertIsNotEnabled()
            adjust.performTouchInput {
                swipe(Offset(centerX, 24f), Offset(this.width * 0.86f, this.width * 0.24f))
            }
            waitForIdle()
            assertTrue(state.value.rhythm in 166..178, "Drag selected ${state.value.rhythm}")
            adjust.performSemanticsAction(SemanticsActions.SetProgress) { it(137.2f) }
            waitForIdle()
            assertEquals(137, state.value.rhythm)
        } else {
            onAllNodesWithContentDescription("Adjust tempo").assertCountEquals(0)
            val slider = onNodeWithContentDescription("Tempo, 114 BPM")
            checkTarget("Slider", slider.fetchSemanticsNode().boundsInRoot)
            val range = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(114f, range.current)
            assertEquals(179, range.steps)
            slider.performSemanticsAction(SemanticsActions.SetProgress) { it(137.2f) }
            waitForIdle()
            assertEquals(137, state.value.rhythm)
            val changed = onNodeWithContentDescription("Tempo, 137 BPM")
            assertEquals(137f, changed.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
        }
        onNodeWithContentDescription("Decrease tempo by 1 BPM").performClick()
        waitForIdle()
        assertEquals(136, state.value.rhythm)
        onNodeWithContentDescription("Increase tempo by 1 BPM").performClick()
        waitForIdle()
        assertEquals(137, state.value.rhythm)
        onNodeWithContentDescription("Open practice timer").performClick()
        onNodeWithContentDescription("Tap to set tempo").performClick()
        assertEquals(1, timer)
        assertEquals(1, tap)
        val beforeScroll = play.fetchSemanticsNode().boundsInRoot
        for (title in listOf("Practice", "Sound")) {
            val item = onNodeWithText(title).assertHasClickAction()
            if (scale > 1f) item.performScrollTo()
            checkTarget(title, item.fetchSemanticsNode().boundsInRoot)
            assertEquals(beforeScroll, play.fetchSemanticsNode().boundsInRoot)
        }
        play.performClick()
        waitForIdle()
        assertTrue(state.value.playing)
    }
}

@OptIn(ExperimentalTestApi::class)
private fun SemanticsNodeInteraction.iconTop(): Float {
    val image = captureToImage()
    val pixels = IntArray(image.width * image.height)
    image.readPixels(pixels)
    val top = pixels.indexOfFirst { kotlin.math.abs((it and 255) - (pixels.first() and 255)) > 64 }
    assertTrue(top >= 0 && top < image.width * image.height / 2)
    return fetchSemanticsNode().boundsInRoot.top + top / image.width
}

@OptIn(ExperimentalTestApi::class)
internal fun SemanticsNodeInteraction.checkVisibleKeyboardFocus() {
    val before = captureToImage()
    val first = IntArray(before.width * before.height)
    before.readPixels(first)
    requestFocus().assertIsFocused()
    val after = captureToImage()
    assertEquals(before.width, after.width)
    assertEquals(before.height, after.height)
    val second = IntArray(first.size)
    after.readPixels(second)
    val changed = first.indices.count { first[it] != second[it] }
    assertTrue(changed >= minOf(before.width, before.height), "Focus changed only $changed pixels")
}
