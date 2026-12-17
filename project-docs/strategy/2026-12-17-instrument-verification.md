# Metronome instrument and practice screens · 17 December 2026

Follow-up to the [product review](product-review-2026-12-17.md) of `dev` at `3002575`. The review records the baseline. This page describes the working tree after the fixes.

[Open the interactive screen gallery](../../artifacts/instrument-2026-12-17/index.html). Select a topic, then select an image to inspect it at full resolution. Android images are from a 360 × 640 dp Android 14 emulator. iPhone images are from an iPhone 17 simulator on iOS 27.2. The examples use local test sessions. The gallery includes captures from multiple checks during implementation.

## Screen hierarchy

- **Home** keeps the beats, tempo and Play together, with Practice and Sound above the transport. Tap the number to enter an exact BPM or the tempo name for [six quick speeds and presets](../../artifacts/instrument-2026-12-17/tempo.png). Tap the time signature for [accents, subdivision, count-in and phrase](../../artifacts/instrument-2026-12-17/rhythm.png). The meter and the 40–220 BPM range retain their existing meaning. Optional accent groupings change the pattern without changing the pulse.
- **Practice** opens with the [starter exercise](../../artifacts/instrument-2026-12-17/starter.png), the most recent set or the current session. [Training tools, saved setups and practice data](../../artifacts/instrument-2026-12-17/practice.png) follow. The timer and both trainers each have their own screen. Back returns to the screen that opened a tool or library. Close returns to the instrument.
- **Practice sets** show the sequence first. [Expand a step](../../artifacts/instrument-2026-12-17/step.png) to edit its tempo and target. A new set can use your current setup directly. The [starter](../../artifacts/instrument-2026-12-17/warm-up.png) suggests two minutes each at 60, 72 and 84 BPM. Discarding it leaves the libraries unchanged.
- **Settings** puts audio and playback before [appearance](../../artifacts/instrument-2026-12-17/appearance.png), then practice data and help. Audio stays global when you save a preset. On the web, saving lasts until reload and copying a backup is available.

## Optional controls

| Choice | How to use it | Default |
| --- | --- | --- |
| Tempo | Settings → Appearance → Tempo control → Dial. Compare [Slider](../../artifacts/instrument-2026-12-17/slider.png) and [Dial](../../artifacts/instrument-2026-12-17/dial.png). Both support exact entry, ±1 and tap tempo. | Slider |
| Beat display | Settings → Beat display → Numbers or Pendulum. [Slider](../../artifacts/instrument-2026-12-17/violet-slider.png) and [Dial](../../artifacts/instrument-2026-12-17/violet.png) also work with dark themes. | Dots on a new install. Existing preferences are respected. |
| Music stand | Practice → Music stand. Exit to restore the editor. Entering the view preserves playback state. | Closed |
| Automatic steps | Start a set, tap its progress, then turn on [Advance automatically](../../artifacts/instrument-2026-12-17/automatic.png). A timed target changes on the next bar boundary. A bar target changes after the requested bars. Open-ended steps wait. | Off for every new or recovered session. The last goal pauses automatic playback. |

## Regression checks

The [eight baseline cases](../../artifacts/product-review-2026-12-17/regressions.patch) failed in both focused runs before the changes, eight failures in 58 tests per target. All eight passed on desktop, Android JVM and the iOS simulator. The cases now live in [MetronomePulseIntegrationTest](../../shared/src/commonTest/kotlin/com/merkost/metronome/engine/MetronomePulseIntegrationTest.kt) and [PracticeStepFlowTest](../../shared/src/commonTest/kotlin/com/merkost/metronome/viewModels/PracticeStepFlowTest.kt). Timing cases use controlled time and a recording test player.

| Regression | Result |
| --- | --- |
| Finish while Next is pending | Later standalone playback keeps its own tempo and meter. |
| Choose another preset while Next is pending | Only the matching session and step can acknowledge an advance. |
| Extend an expired timer | +5 min survives closing and [reopening](../../artifacts/instrument-2026-12-17/timer-reopened.png) the sheet after the completion delay. |
| Restart an expired timer | The restarted countdown survives the old dismissal. |
| Stop at bar end | One minute at 120 BPM in 4/4 with a 200 ms startup lead submits 120 primary clicks, down from 124. |
| Live stereo pan | Preview, playback and count-in use the same gains, including when no screen observes the pan. |
| Final count | [One](../../artifacts/instrument-2026-12-17/count-in.png) remains visible through the final count-in beat. |
| Fractional practice time | Ten 1.9-second stretches record 19 seconds. Other tests cover slow writes, retry, day changes and daylight saving. |

## What was exercised

- On Android, a seven-beat set went from [114 BPM, four of eight bars](../../artifacts/instrument-2026-12-17/running.png) to [132 BPM](../../artifacts/instrument-2026-12-17/second.png) and [paused at the last target](../../artifacts/instrument-2026-12-17/complete.png) at 0:55. The automatic switch was off at the start of the next run. A [recovered session](../../artifacts/instrument-2026-12-17/recovered.png) reopened paused. [Music stand](../../artifacts/instrument-2026-12-17/stand-android.png) showed bar progress, the next tempo and step controls.
- Android navigation checks covered returning from each trainer, the timer and the set and preset libraries. Adding a third step brought the target controls into view. Discarding the edit preserved the two saved steps. Switching between Mono and Mint updated the selected state with a single accessible name per palette. Switching back to Slider and Dots preserved tempo and accents.
- On iPhone, [before](../../artifacts/instrument-2026-12-17/before-relaunch.png) and [after](../../artifacts/instrument-2026-12-17/after-relaunch.png) cold launch, the manual setup showed 114 BPM and an accented second beat. A subsequent launch restored 7/8, triplets, Studio, Dial, Numbers and dark Violet. The warm-up preview could be discarded with zero saved sets and presets. [Music stand](../../artifacts/instrument-2026-12-17/stand-iphone.png) opened paused, started, counted beats, paused and exited.
- Desktop Compose rendering tests include [landscape](../../artifacts/instrument-2026-12-17/wide.png), [short landscape](../../artifacts/instrument-2026-12-17/stand-wide.png), [narrow right-to-left layout](../../artifacts/instrument-2026-12-17/rtl.png) and [double-size text with mirrored controls](../../artifacts/instrument-2026-12-17/stand-rtl.png). The stand test checks the last visible character of its heading as well as target sizes.

## Verification

| Check | Result |
| --- | --- |
| Shared desktop tests | 512 passed |
| Android JVM tests | 432 passed |
| iOS simulator tests | 518 passed |
| Builds | Android debug APK, desktop Kotlin compilation, unsigned iOS simulator app and Wasm development webpack bundle succeeded. |
| Translation checker | 20 locale files, zero errors. Four pre-existing warnings concern “each bar” in Spanish and French singular forms of `trainer_rule_every_bars` and `trainer_gap_off_fallback`. |
| Audio and tooling | All eight WAV assets checked matched across platforms. Six web audio tests and 35 Python tooling tests passed. The release-verifier cases used the existing signed 1.4.0 fixture. |
| Working tree | `git diff --check` passed. |

Platform suites overlap. The three iOS checks that failed on the baseline now pass. The beat test verifies separate name and state. The palette now wraps to keep all choices reachable at double text size. The sound histogram tests measure bar heights relative to the available contrast in each image, retaining the pixel tolerance and distinctness checks. The iOS project also removes the duplicate Wood resource reference. Kotlin/Native emitted debug-cache warnings during linking.

### Repeating the checks

Use the [baseline setup commands](../../artifacts/product-review-2026-12-17/verification.md) to prepare the iOS SDK objects from the native build and the pinned bundletool. The eight regression cases are already in the test sources.

```sh
./gradlew --max-workers=4 :shared:desktopTest :shared:testDebugUnitTest :shared:compileKotlinWasmJs :androidApp:assembleDebug :desktopApp:compileKotlin
./gradlew --max-workers=4 -PiosTestSdkDirectory="$REVIEW_DIR/test-sdk" :shared:iosSimulatorArm64Test
./gradlew --max-workers=4 :shared:wasmJsBrowserDevelopmentWebpack
python3 tools/check-translations.py
python3 -B tools/check-native-sounds.py
node --test tools/tests/native-web-audio.test.mjs
METRONOME_RELEASE_TEST_BUNDLETOOL="$BUNDLETOOL_JAR" python3 -B -m unittest discover -s tools/tests -p 'test_*.py'
git diff --check
```

**Verification limits.** Speaker and headphone timing, haptics, lock-screen behavior, interruptions on real phones and spoken TalkBack or VoiceOver output still need device testing. Desktop and web checks cover compilation, rendering tests or bundling, with no live browser or packaged desktop walkthrough. Translation checks cover structure and placeholders. Native-language review and store release testing remain open.
