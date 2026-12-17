# Verification record · 17 December 2026

[Return to the recommendations](../../project-docs/strategy/product-review-2026-12-17.md)

Review of `dev` at `300257528f9299c8598a51a0dccbf1bc085d4990`. The examples use local debug builds, an iPhone 17 simulator on iOS 27.2 and a fresh Android 14 emulator at 720 × 1280 px and 320 dpi. Playback during the Android timer check used zero in-app click volume. Screenshots establish what the UI displayed. No physical audio, haptics, screen reader, store or deployed-site claims are based on these checks.

## Baseline

| Check | Result |
| --- | --- |
| Android JVM tests | 388 passed |
| Desktop tests | 438 passed |
| iOS simulator tests | 471 passed and 3 failed on each of two runs |
| Builds | Android debug APK and unsigned iOS simulator app built. Wasm Kotlin compiled. |
| Native sound checker | Four newer sounds and their four accent variants passed |
| Web audio tests | 6 passed |
| Tooling tests | 35 passed, including four verification tests against the existing signed 1.4.0 fixture with the repository-pinned bundletool 1.18.3 |
| Translations | 20 locale files checked. Zero errors and four missing-placeholder warnings for the singular forms of `trainer_rule_every_bars` and `trainer_gap_off_fallback` in Spanish and French. These phrases express “each bar” in words. Native review remains open. |

The platform suites share common tests. The package fixture exercises the verifier only. The separate [asset comparison](audio.json) uses decoded sample amplitudes and the strongest 10 ms RMS window for each channel, preserving the source sample rate. All eleven Android files matched the iOS and web copies byte for byte. The measurements do not establish perceived loudness or output timing.

## Reproductions in shared code

The [test-only patch](regressions.patch) applies cleanly to the reviewed revision and is left unapplied. The final run applied it to a temporary copy of the common test sources. A Gradle init script pointed the two test tasks at that copy. The focused suites were [MetronomePulseIntegrationTest](../../shared/src/commonTest/kotlin/com/merkost/metronome/engine/MetronomePulseIntegrationTest.kt) and [PracticeStepFlowTest](../../shared/src/commonTest/kotlin/com/merkost/metronome/viewModels/PracticeStepFlowTest.kt). On both Android JVM and desktop, all 50 existing cases passed and the eight new cases produced identical failures.

| Case | Expected | Observed |
| --- | --- | --- |
| Next then Finish, ordinary Play and first bar callback | 100 BPM | 140 BPM |
| Select the first preset while Next is pending | Unedited step and playback agree | Step 140 BPM, playback 100 BPM |
| +5 min after the completion delay, close, advance 1 s | 299,000 ms | 0 ms |
| Restart after the completion delay, close, advance 1 s | 59,000 ms | 0 ms |
| Stop after one minute in 4/4 at 120 BPM with a 200 ms lead | 120 submitted clicks | 124 submitted clicks |
| Fully right pan, left-channel gain | 0.0 | 1.0 |
| Count-in at 0, 500, 1,000 and 1,500 ms | 4, 3, 2, 1 | 4, 3, 2, 0 |
| Ten 1.9 s intervals separated by 0.1 s pauses | 19,000 ms saved | 10,000 ms saved |

[The bar callback](../../shared/src/commonMain/kotlin/com/merkost/metronome/viewModels/MetronomeViewModel.kt#L936) currently acknowledges the pending index for any applied preset. The preset action is wired through the [tempo sheet](../../shared/src/commonMain/kotlin/com/merkost/metronome/screens/MainScreen.kt#L1081).

## Existing iOS failures

These are baseline failures. Isolated diagnostic copies of three tests passed with the following changes to the checks. The original failures remain open.

1. [Rhythm](../../shared/src/iosTest/kotlin/com/merkost/metronome/screens/HomeRhythmLayoutTest.kt#L173) could not locate the combined content description. Checking `ContentDescription = Beat 1` and `StateDescription = accented` together allowed the remaining tap, subdivision and count-in assertions to pass.
2. [Appearance](../../shared/src/iosTest/kotlin/com/merkost/metronome/screens/SettingsAppearanceRenderingTest.kt#L392) checked the clipped bounds at double text size. A focused check measured 39 × 132 dp visible out of 60 × 132 dp, then 60 × 132 dp after scrolling horizontally. Pink selected successfully. Preserve the original stability assertions and test reachability after scrolling.
3. [Sound picker](../../shared/src/iosTest/kotlin/com/merkost/metronome/screens/SoundPickerRenderingTest.kt#L377) counts pixels differing from the background by over 0.1. Tint changes affect this absolute cutoff. A diagnostic threshold at 15% of each image’s maximum channel contrast gave zero pixels of maximum column-height change for Wood, one for Rim and zero for all other profiles. Keep the separate painted-ink and pairwise-distinction checks.

## Commands

Run from the repository root. For the native checks, `SIMULATOR_ID` refers to an available arm64 simulator and `REVIEW_DIR` to a fresh scratch directory. `BUNDLETOOL_JAR` is the official 1.18.3 artifact checked against the [pinned digest](../../tools/verify-android-release.py#L20).

```sh
./gradlew :shared:testDebugUnitTest :shared:desktopTest :shared:compileKotlinWasmJs :androidApp:assembleDebug --console=plain --continue --rerun-tasks --max-workers=4
xcodebuild -project iosApp/Metronome.xcodeproj -scheme Metronome -configuration Debug -destination "platform=iOS Simulator,id=$SIMULATOR_ID" -derivedDataPath "$REVIEW_DIR/NativeBuild" -onlyUsePackageVersionsFromResolvedFile -jobs 4 CODE_SIGNING_ALLOWED=NO build
python3 -B tools/testing/package-ios-test-sdk.py --derived-data "$REVIEW_DIR/NativeBuild" --output-directory "$REVIEW_DIR/test-sdk"
./gradlew --console=plain --max-workers=4 -PiosTestSdkDirectory="$REVIEW_DIR/test-sdk" :shared:iosSimulatorArm64Test
python3 tools/check-translations.py
python3 -B tools/check-native-sounds.py
node --test tools/tests/native-web-audio.test.mjs
METRONOME_RELEASE_TEST_BUNDLETOOL="$BUNDLETOOL_JAR" python3 -B -m unittest discover -s tools/tests -p 'test_*.py'
git apply --check artifacts/product-review-2026-12-17/regressions.patch
```

To repeat the eight failures, run the following in a disposable copy of the reviewed revision.

```sh
git apply artifacts/product-review-2026-12-17/regressions.patch
./gradlew --continue :shared:desktopTest --tests '*MetronomePulseIntegrationTest' --tests '*PracticeStepFlowTest' :shared:testDebugUnitTest --tests '*MetronomePulseIntegrationTest' --tests '*PracticeStepFlowTest'
```
