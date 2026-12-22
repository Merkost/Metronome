package com.merkost.metronome.ui

import androidx.compose.ui.test.assertIsDisplayed
import kotlin.test.assertFalse
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.merkost.metronome.gig.StageFocus
import com.merkost.metronome.gig.StageBeats
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.model.UiText
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSessionState
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.practiceSets.ResolvedPracticeStep
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.screens.GigPickerAction
import com.merkost.metronome.screens.GigSetlistContent
import com.merkost.metronome.screens.GigStage
import com.merkost.metronome.screens.GigStageActions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.merkost.metronome.screens.GigStageState
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.ui.theme.Typography
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.practice_set_deleted
import metronome.shared.generated.resources.practice_set_saved
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class GigStageRenderingTest {
    private fun preset(name: String, bpm: Int, meter: TimeSignature = TimeSignature.FOUR_FOUR, subdivision: Subdivision = Subdivision.QUARTER) =
        PracticePreset(name.lowercase(), name, 0L, null, false, 0, bpm, meter, subdivision, meter.defaultBeats, false)

    private fun session(index: Int, pending: Int? = null, notes: Boolean = true, cued: Int? = null, startedAt: Long = 0L): ActivePracticeSession {
        val songs = listOf(
            Triple("Midnight Train", 92, TimeSignature.FOUR_FOUR),
            Triple("Blue in Green", 66, TimeSignature.THREE_FOUR),
            Triple("Chasing Light", 128, TimeSignature.FOUR_FOUR),
            Triple("Last Waltz", 84, TimeSignature.SIX_EIGHT),
        )
        val steps = songs.mapIndexed { i, (name, bpm, meter) ->
            ResolvedPracticeStep(
                "s$i", preset(name, bpm, meter, if (i == 3) Subdivision.EIGHTH else Subdivision.QUARTER), PracticeStepTarget.None,
                if (notes && i == index) "Count in with hi-hat, key of A, big finish" else "",
            )
        }
        return ActivePracticeSession(
            "id", "set", "Friday Night Set", steps, index, pending, 0L, 0, PracticePlaybackIntent.Paused, false, false, 0L, 0L, gig = true,
            cuedStepIndex = cued, setStartedAtEpochMillis = startedAt,
        )
    }

    private fun androidx.compose.ui.test.ComposeUiTest.assertTitleFits(title: String) {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(title).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        assertFalse(results.single().hasVisualOverflow)
        assertFalse(results.single().splitsAWord(title))
    }

    private fun stage(
        width: Int,
        height: Int,
        name: String,
        dark: Boolean = false,
        scale: Float = 1f,
        rtl: Boolean = false,
        index: Int = 1,
        pending: Int? = null,
        playing: Boolean = true,
        beat: Int = 0,
        countIn: Int = 0,
        locked: Boolean = false,
        settings: GigSettings = GigSettings(),
        cued: Int? = null,
        recovered: Boolean = false,
        warning: Boolean = false,
        calls: MutableList<String> = mutableListOf(),
        check: androidx.compose.ui.test.ComposeUiTest.() -> Unit = {},
    ) = runDesktopComposeUiTest(width = width * 2, height = height * 2, testTimeout = 30.seconds) {
        val scheme = if (dark) AppColorScheme.MELROSE.darkColor else AppColorScheme.BLACKNWHITE.lightColor
        val lock = mutableStateOf(locked)
        val current = session(index, pending, cued = cued, startedAt = if (playing) 1_000L else 0L)
        val preset = current.currentStep.preset
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, scale),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = scheme, typography = Typography) {
                    GigStage(
                        state = GigStageState(
                            metronome = MetronomeState(
                                playing = playing, rhythm = preset.bpm, timeSignature = preset.timeSignature,
                                subdivision = preset.subdivision, beats = preset.beats,
                            ),
                            practice = PracticeSessionState(
                                session = current,
                                isRecovered = recovered,
                                persistenceWarning = warning,
                                pausedAtEpochMillis = if (recovered) 1_000L else null,
                            ),
                            settings = settings,
                            beatIndex = beat,
                            countIn = countIn,
                        ),
                        locked = lock.value,
                        onLockedChange = { lock.value = it },
                        actions = GigStageActions(
                            onTogglePlayback = { calls += "toggle" },
                            onPrevious = { calls += "previous" },
                            onNext = { calls += "next" },
                            onGoNow = { calls += "go" },
                            onCancelCue = { calls += "cancel" },
                            onSelect = { calls += "select $it" },
                            onFinish = { calls += "finish" },
                            onContinue = { calls += "continue" },
                            onRestartSet = { calls += "restart" },
                            onRetryStorage = { calls += "retry" },
                            onSettings = { calls += "settings ${it.focus} ${it.beats}" },
                        ),
                        now = { if (recovered) 1_000L + 2 * 86_400_000L else 1_301_000L },
                        modifier = Modifier.size(width.dp, height.dp).background(scheme.surface).testTag("stage"),
                    )
                }
            }
        }
        waitForIdle()
        System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
            val shot = Image.makeFromBitmap(onNodeWithTag("stage").captureToImage().asSkiaBitmap())
            File(dir, "gig-$name.png").writeBytes(requireNotNull(shot.encodeToData()).bytes)
        }
        check()
    }

    @Test
    fun phoneLight() = stage(360, 720, "phone-light") {
        onNodeWithText("Blue in Green").assertExists()
        onNodeWithText("Friday Night Set").assertExists()
        onNodeWithText("Song 2 of 4").assertExists()
        onNodeWithText("Up next").assertExists()
        onNodeWithText("Chasing Light").assertExists()
        onNodeWithContentDescription("Previous song").assertIsEnabled()
        onNodeWithContentDescription("Next song").assertIsEnabled()
    }

    @Test
    fun phoneDark() = stage(360, 720, "phone-dark", dark = true, beat = 2)

    @Test
    fun smallPhone() = stage(320, 568, "small-phone")

    @Test
    fun largeText() = stage(360, 720, "large-text", scale = 2f)

    @Test
    fun rtlLayout() = stage(360, 720, "rtl", rtl = true)

    @Test
    fun landscapePhone() = stage(740, 360, "landscape", dark = true)

    @Test
    fun tablet() = stage(1024, 720, "tablet")

    @Test
    fun countIn() = stage(360, 720, "count-in", beat = -1, countIn = 3)

    @Test
    fun lastSong() = stage(360, 720, "last-song", index = 3) {
        onNodeWithText("Last song").assertExists()
        assertEquals(0, onAllNodesWithContentDescription("Next song").fetchSemanticsNodes().size)
        onNodeWithContentDescription("End set").assertIsEnabled()
    }

    @Test
    fun firstSong() = stage(360, 720, "first-song", index = 0) {
        onNodeWithContentDescription("Previous song").assertIsNotEnabled()
    }

    @Test
    fun switchingSong() = stage(360, 720, "switching", pending = 2) {
        onNodeWithText("Changing on the next bar").assertExists()
        onNodeWithContentDescription("Next song").assertIsNotEnabled()
    }

    @Test
    fun hiddenExtras() = stage(360, 720, "bare", settings = GigSettings(showUpNext = false, showNotes = false)) {
        assertEquals(0, onAllNodesWithText("Up next").fetchSemanticsNodes().size)
        assertEquals(0, onAllNodesWithText("Count in with hi-hat, key of A, big finish").fetchSemanticsNodes().size)
    }

    @Test
    fun lockedHidesTransport() = stage(360, 720, "locked", locked = true) {
        onNodeWithContentDescription("Hold to unlock").assertExists()
        onNodeWithText("Stop").assertIsEnabled()
        assertEquals(0, onAllNodesWithContentDescription("Next song").fetchSemanticsNodes().size)
        onNodeWithContentDescription("Leave the stage").assertIsNotEnabled()
    }

    @Test
    fun lockButtonLocks() = stage(360, 720, "lock-tap") {
        onNodeWithContentDescription("Lock the screen").performClick()
        waitForIdle()
        onNodeWithContentDescription("Hold to unlock").assertExists()
    }

    private fun sheet(name: String, dark: Boolean, scale: Float = 1f, height: Int = 1100, content: @androidx.compose.runtime.Composable () -> Unit) =
        runDesktopComposeUiTest(width = 720, height = height, testTimeout = 30.seconds) {
            val scheme = if (dark) AppColorScheme.MELROSE.darkColor else AppColorScheme.BLACKNWHITE.lightColor
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                    MaterialTheme(colorScheme = scheme, typography = Typography) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(360.dp, (height / 2).dp).background(scheme.surface).padding(16.dp).testTag("sheet"),
                        ) { content() }
                    }
                }
            }
            waitForIdle()
            System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
                val shot = Image.makeFromBitmap(onNodeWithTag("sheet").captureToImage().asSkiaBitmap())
                File(dir, "gig-$name.png").writeBytes(requireNotNull(shot.encodeToData()).bytes)
            }
        }

    @Test
    fun pickerLight() = sheet("picker-light", false) {
        val sets = listOf(
            PracticeSet("a", "Friday Night Set", 0, 0, null, null, 0, listOf(
                PracticeSetStep("1", "midnight train", PracticeStepTarget.None),
                PracticeSetStep("2", "blue in green", PracticeStepTarget.None),
            )),
            PracticeSet("b", "Wedding Reception", 0, 0, null, null, 1, listOf(
                PracticeSetStep("1", "gone", PracticeStepTarget.None),
            )),
        )
        GigSetlistContent(sets, listOf(preset("Midnight Train", 92), preset("Blue in Green", 66)), {})
    }

    @Test
    fun pickerEmptyDark() = sheet("picker-empty-dark", true) {
        GigSetlistContent(emptyList(), emptyList(), {})
    }

    @Test
    fun savedConfirmationStaysInThePickerAndTheSetIsImmediatelyPlayable() =
        runDesktopComposeUiTest(width = 640, height = 1136, testTimeout = 30.seconds) {
            val song = preset("Midnight Train", 92)
            val step = PracticeSetStep("1", song.id, PracticeStepTarget.None)
            val set = PracticeSet("a", "Friday Night Set", 0, 0, null, null, 0, listOf(step))
            var action: GigPickerAction? by mutableStateOf(null)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, 2f)) {
                    MaterialTheme(typography = Typography) {
                        if (action == null) {
                            GigSetlistContent(
                                sets = listOf(set),
                                presets = listOf(song),
                                onChoose = { action = it },
                                confirmation = UiText.of(Res.string.practice_set_saved, set.name),
                            )
                        }
                    }
                }
            }
            onNodeWithText("“Friday Night Set” saved").assertIsDisplayed()
            onNodeWithText("Choose a setlist to play.").assertDoesNotExist()
            onNodeWithContentDescription("Play Friday Night Set on stage").assertIsDisplayed().performClick()
            onNodeWithText("“Friday Night Set” saved").assertDoesNotExist()
            assertEquals(GigPickerAction.Start(set), action)
        }

    @Test
    fun deletingTheLastSetShowsConfirmationWithTheEmptyPicker() =
        runDesktopComposeUiTest(width = 640, height = 1136, testTimeout = 30.seconds) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                    MaterialTheme(typography = Typography) {
                        GigSetlistContent(
                            sets = emptyList(),
                            presets = emptyList(),
                            onChoose = {},
                            confirmation = UiText.of(Res.string.practice_set_deleted, "Friday Night Set"),
                        )
                    }
                }
            }
            onNodeWithText("“Friday Night Set” deleted").assertIsDisplayed()
            onNodeWithText("No setlists yet").assertIsDisplayed()
            onNodeWithText("Create a setlist").assertIsDisplayed()
        }

    @Test
    fun hubCard() = sheet("hub", false) {
        com.merkost.metronome.screens.PracticeHubContent(
            com.merkost.metronome.screens.PracticeHubState(3, 2, 15, 0L, gigActive = true), {},
        )
    }

    @Test
    fun hubCardDark() = sheet("hub-dark", true) {
        com.merkost.metronome.screens.PracticeHubContent(
            com.merkost.metronome.screens.PracticeHubState(3, 2, 15, 0L), {},
        )
    }

    @Test
    fun sessionStripReturnsToTheStage() = runDesktopComposeUiTest(width = 720, height = 400, testTimeout = 30.seconds) {
        var returns = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    com.merkost.metronome.screens.GigSessionStrip(session(1), {}, {}, {}, {}, {}, { returns++ })
                }
            }
        }
        onNodeWithText("Song 2 of 4").assertExists()
        onNodeWithText("Blue in Green").assertExists()
        onNodeWithText("Back to stage").performClick()
        waitForIdle()
        assertEquals(1, returns)
    }

    @Test
    fun sessionStripNamesTheIncomingSong() = runDesktopComposeUiTest(width = 720, height = 400, testTimeout = 30.seconds) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    com.merkost.metronome.screens.GigSessionStrip(session(1, pending = 2), {}, {}, {}, {}, {}, {})
                }
            }
        }
        onNodeWithText("Changing on the next bar").assertExists()
        onNodeWithText("Chasing Light").assertExists()
        onNodeWithText("Blue in Green").assertDoesNotExist()
    }

    @Test
    fun gigAsksToEndTheSet() = runDesktopComposeUiTest(width = 720, height = 1100, testTimeout = 30.seconds) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    com.merkost.metronome.screens.FinishSessionDialog(session(3), {}, {})
                }
            }
        }
        onNodeWithText("End the set?").assertExists()
        onNodeWithText("End set").assertExists()
    }

    @Test
    fun readyStageWaitsForStart() {
        val calls = mutableListOf<String>()
        stage(360, 720, "ready", index = 0, playing = false, beat = -1, calls = calls) {
            onNodeWithText("4 songs · ready").assertExists()
            onNodeWithText("Start").performClick()
            waitForIdle()
            assertEquals(listOf("toggle"), calls)
        }
    }

    @Test
    fun cuedSongOffersStopGoNowAndCancel() {
        val calls = mutableListOf<String>()
        stage(360, 720, "cued", index = 0, cued = 1, calls = calls) {
            onNodeWithText("Cued · ready when you stop").assertExists()
            onNodeWithText("Blue in Green").assertExists()
            onNodeWithText("Go now").performClick()
            onNodeWithText("Stop").performClick()
            onNodeWithContentDescription("Cancel the cue").performClick()
            waitForIdle()
            assertEquals(listOf("go", "toggle", "cancel"), calls)
        }
    }

    @Test
    fun cuedOnASmallPhone() = stage(320, 568, "cued-small", index = 0, cued = 1)

    @Test
    fun lockedCueKeepsStopOnly() = stage(360, 720, "cued-locked", index = 0, cued = 1, locked = true) {
        onNodeWithText("Stop").assertExists()
        onNodeWithContentDescription("Hold to unlock").assertExists()
        assertEquals(0, onAllNodesWithText("Go now").fetchSemanticsNodes().size)
        assertEquals(0, onAllNodesWithContentDescription("Cancel the cue").fetchSemanticsNodes().size)
    }

    @Test
    fun recoveredSetAsksWhatToDo() {
        val calls = mutableListOf<String>()
        stage(360, 720, "resume", index = 2, playing = false, beat = -1, recovered = true, calls = calls) {
            onNodeWithText("Paused 2 days ago").assertExists()
            onNodeWithText("Song 3 of 4").assertExists()
            onNodeWithText("Continue the set").performClick()
            onNodeWithText("Start from song 1").performClick()
            onNodeWithText("End set").performClick()
            waitForIdle()
            assertEquals(listOf("continue", "restart", "finish"), calls)
        }
    }

    @Test
    fun recoveredSetFitsASmallPhone() = stage(320, 568, "resume-small", index = 2, playing = false, beat = -1, recovered = true)

    @Test
    fun recoveredSetAtLargeText() = stage(360, 720, "resume-large", index = 2, playing = false, beat = -1, recovered = true, scale = 2f)

    @Test
    fun storageWarningStaysOnTheStage() {
        val calls = mutableListOf<String>()
        stage(360, 720, "storage-warning", warning = true, calls = calls) {
            onNodeWithText("Blue in Green").assertExists()
            onNodeWithContentDescription("Next song").assertExists()
        }
    }

    @Test
    fun headerOpensTheRunningOrder() {
        val calls = mutableListOf<String>()
        stage(360, 720, "order", calls = calls) {
            onNodeWithText("Friday Night Set").performClick()
            waitForIdle()
            onNodeWithText("played").assertExists()
            onNodeWithText("now").assertExists()
            onNodeWithText("Last Waltz").performClick()
            waitForIdle()
            assertEquals(listOf("select 3"), calls)
        }
    }

    @Test
    fun pedalsCueSongsButNeverTouchTempo() {
        val calls = mutableListOf<String>()
        stage(360, 720, "keys", calls = calls) {
            onRoot().performKeyInput {
                pressKey(Key.PageDown)
                pressKey(Key.PageUp)
                pressKey(Key.Spacebar)
                pressKey(Key.DirectionUp)
            }
            waitForIdle()
            assertEquals(listOf("next", "previous", "toggle"), calls)
        }
    }

    @Test
    fun lockedStageIgnoresPedalsButStillStops() {
        val calls = mutableListOf<String>()
        stage(360, 720, "keys-locked", locked = true, calls = calls) {
            onRoot().performKeyInput {
                pressKey(Key.PageDown)
                pressKey(Key.PageUp)
                pressKey(Key.Spacebar)
            }
            waitForIdle()
            assertEquals(listOf("toggle"), calls)
        }
    }

    @Test
    fun holdingEnterUnlocks() = stage(360, 720, "keys-unlock", locked = true) {
        onNodeWithContentDescription("Hold to unlock").requestFocus()
        onNodeWithContentDescription("Hold to unlock").performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1_200L)
        waitForIdle()
        onNodeWithContentDescription("Lock the screen").assertExists()
        assertEquals(0, onAllNodesWithContentDescription("Hold to unlock").fetchSemanticsNodes().size)
    }

    @Test
    fun cuedStripOffersGoNow() = runDesktopComposeUiTest(width = 720, height = 500, testTimeout = 30.seconds) {
        var goes = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    com.merkost.metronome.screens.GigSessionStrip(session(1, cued = 2), {}, {}, {}, { goes++ }, {}, {})
                }
            }
        }
        onNodeWithText("Chasing Light").assertExists()
        onNodeWithText("Go now").performClick()
        waitForIdle()
        assertEquals(1, goes)
    }

    @Test
    fun runningOrderMarksWhereTheSetIs() = sheet("running-order", true) {
        com.merkost.metronome.screens.GigRunningOrderContent(session(1, cued = 3), {}, {})
    }

    @Test
    fun songTitleCanLeadTheStage() = stage(360, 720, "focus-song", settings = GigSettings(focus = StageFocus.Song)) {
        assertTitleFits("Blue in Green")
        onNodeWithText("Stop").assertExists()
    }

    @Test
    fun songFocusFitsASmallPhone() =
        stage(320, 568, "focus-song-small", dark = true, settings = GigSettings(focus = StageFocus.Song, beats = StageBeats.Numbers)) {
            assertTitleFits("Blue in Green")
        }

    @Test
    fun songFocusInLandscape() = stage(740, 360, "focus-song-wide", dark = true, settings = GigSettings(focus = StageFocus.Song)) {
        assertTitleFits("Blue in Green")
        onNodeWithText("Stop").assertIsDisplayed()
    }

    @Test
    fun aLeadingTitleNeverBreaksAWord() =
        stage(390, 800, "title-whole-words", index = 0, settings = GigSettings(focus = StageFocus.Song, beats = StageBeats.Numbers)) {
            assertTitleFits("Midnight Train")
        }

    @Test
    fun aLongTitleShrinksOnASmallPhone() = stage(320, 568, "title-small", index = 0, cued = 1) {
        assertTitleFits("Midnight Train")
    }

    @Test
    fun aTitleShrinksAtTheLargestTextSize() = stage(360, 720, "title-large-text", scale = 2f) {
        assertTitleFits("Blue in Green")
    }

    @Test
    fun beatsCanBeNumbered() = stage(360, 720, "numbers", beat = 1, settings = GigSettings(beats = StageBeats.Numbers)) {
        onNodeWithText("3").assertExists()
    }

    @Test
    fun setTimeCanBeHidden() = stage(360, 720, "no-clock", settings = GigSettings(showSetTime = false)) {
        assertEquals(0, onAllNodesWithText("· 21:40").fetchSemanticsNodes().size)
    }

    @Test
    fun stageOptionsOpenBeforeTheFirstSong() {
        val calls = mutableListOf<String>()
        stage(360, 720, "ready-options", index = 0, playing = false, beat = -1, calls = calls) {
            onNodeWithText("Customize stage").performClick()
            waitForIdle()
            onNodeWithText("Numbers").performClick()
            waitForIdle()
            assertEquals(listOf("settings Tempo Numbers"), calls)
        }
    }

    @Test
    fun stageOptionsPanel() = sheet("options", true, height = 1500) {
        com.merkost.metronome.screens.GigStageOptionsContent(
            GigSettings(beats = StageBeats.Numbers), AppColorScheme.MELROSE, true, {},
        )
    }

    @Test
    fun songsAreAddedByTitleAndTempo() = runDesktopComposeUiTest(width = 720, height = 1600, testTimeout = 30.seconds) {
        val saved = mutableListOf<String>()
        var editor by mutableStateOf(
            com.merkost.metronome.viewModels.PracticeSetEditorState(null, null, "Friday", emptyList(), songs = true),
        )
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.MELROSE.darkColor, typography = Typography) {
                    androidx.compose.material3.Surface {
                        com.merkost.metronome.screens.GigSetlistBuilder(
                            editor,
                            emptyList(),
                            com.merkost.metronome.screens.SetlistBuilderActions(
                                onSaveSong = { _, draft, note -> saved += "${draft.name} ${draft.bpm} $note" },
                            ),
                        )
                    }
                }
            }
        }
        onNodeWithText("Add your first song. A title and a tempo are enough.").assertExists()
        onNodeWithText("Add song").performClick()
        waitForIdle()
        onNodeWithText("Done").assertIsNotEnabled()
        onNodeWithText("Song title").performTextInput("Midnight Train")
        onNodeWithText("Note: key, cue, reminder").performTextInput("Hi-hat")
        shot("builder-song")
        onNodeWithText("Done").performClick()
        waitForIdle()
        assertEquals(listOf("Midnight Train 100 Hi-hat"), saved)
    }

    @Test
    fun setlistBuilderListsSongs() = runDesktopComposeUiTest(width = 720, height = 1400, testTimeout = 30.seconds) {
        val presets = listOf(preset("Midnight Train", 92), preset("Blue in Green", 66, TimeSignature.THREE_FOUR))
        val editor = com.merkost.metronome.viewModels.PracticeSetEditorState(
            "set", 0L, "Friday Night Set",
            listOf(
                PracticeSetStep("1", "midnight train", PracticeStepTarget.None, "Count in with hi-hat"),
                PracticeSetStep("2", "blue in green", PracticeStepTarget.None),
            ),
            songs = true,
        )
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.BLACKNWHITE.lightColor, typography = Typography) {
                    androidx.compose.material3.Surface {
                        com.merkost.metronome.screens.GigSetlistBuilder(editor, presets, com.merkost.metronome.screens.SetlistBuilderActions())
                    }
                }
            }
        }
        onNodeWithText("Midnight Train").assertExists()
        onNodeWithContentDescription("Move Midnight Train up").assertIsNotEnabled()
        onNodeWithContentDescription("Move Midnight Train down").assertIsEnabled()
        shot("builder-list")
    }

    @Test
    fun pastedSongsAreRendered() {
        sheet("paste", false, height = 1500) {
            com.merkost.metronome.screens.PasteSongsContent(
                room = 3,
                onAdd = { _, _ -> },
                initialText = "1. Midnight Train 92\nBlue in Green - 66 - 3/4\nEncore\nLast Waltz 84",
            )
        }
    }

    @Test
    fun pasteDoesNotOfferToRenameAnExistingSetlist() = runDesktopComposeUiTest(width = 720, height = 1500, testTimeout = 30.seconds) {
        val names = mutableListOf<String?>()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.BLACKNWHITE.lightColor, typography = Typography) {
                    com.merkost.metronome.screens.PasteSongsContent(
                        room = 1,
                        setlistName = "Saturday",
                        onAdd = { _, name -> names.add(name) },
                        initialText = "Friday\n1. Opener 92",
                    )
                }
            }
        }
        onNodeWithText("Setlist: Friday").assertDoesNotExist()
        onNodeWithText("Opener").assertExists()
        onNodeWithText("Add songs").performClick()
        assertEquals(listOf<String?>(null), names)
    }

    @Test
    fun pasteSheetAddsWhatItShows() = runDesktopComposeUiTest(width = 720, height = 1500, testTimeout = 30.seconds) {
        val added = mutableListOf<List<com.merkost.metronome.presets.PracticePresetDraft>>()
        var heading: String? = null
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                MaterialTheme(colorScheme = AppColorScheme.BLACKNWHITE.lightColor, typography = Typography) {
                    androidx.compose.foundation.layout.Box(Modifier.size(360.dp, 750.dp).padding(16.dp)) {
                        com.merkost.metronome.screens.PasteSongsContent(
                            room = 3,
                            onAdd = { songs, name ->
                                added += songs
                                heading = name
                            },
                            initialText = "Friday\n1. Midnight Train 92\nBlue in Green 66 (3/4)\nEncore\nLast Waltz 84",
                        )
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Setlist: Friday").assertExists()
        onNodeWithText("3 songs").assertExists()
        onNodeWithText("Midnight Train").assertExists()
        onNodeWithText("No tempo · 100 BPM").assertExists()
        onNodeWithText("Last Waltz").assertDoesNotExist()
        onNodeWithText("Room for 3 more. The rest are left out.").assertExists()
        onNodeWithText("Add songs").performClick()
        waitForIdle()
        assertEquals("Friday", heading)
        assertEquals(listOf("Midnight Train", "Blue in Green", "Encore"), added.single().map { it.name })
        assertEquals(listOf(92, 66, 100), added.single().map { it.bpm })
        assertEquals("3/4", added.single()[1].timeSignature.label)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.shot(name: String) {
        System.getenv("METRONOME_RENDER_DIR")?.let { dir ->
            val image = Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap())
            File(dir, "gig-$name.png").writeBytes(requireNotNull(image.encodeToData()).bytes)
        }
    }
}
