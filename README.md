<p align="center">
  <a href="https://metronome.merkost.dev/">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset=".github/assets/metronome-dark.png">
      <img src=".github/assets/metronome-light.png" width="100%" alt="Metronome — Precise timing. Better practice. Practice at 80 BPM or cue the next song on stage.">
    </picture>
  </a>
</p>

<p align="center">
  <strong><a href="https://metronome.merkost.dev/app/">Open web app</a></strong>
  &nbsp; · &nbsp; <a href="https://apps.apple.com/app/id6761737690">iPhone, iPad &amp; Mac</a>
  &nbsp; · &nbsp; <a href="https://play.google.com/store/apps/details?id=com.merkost.metronome">Android</a>
  &nbsp; · &nbsp; <a href="https://metronome.merkost.dev/support">Support</a>
</p>

**Metronome** is a free, open-source metronome for practice and live sets. Tap a tempo, choose which beats to accent, and save the setups you use most. No ads or account required.

## From practice to the stage

- **Find the groove.** Tap along to a recording, adjust the tempo from 40 to 220 BPM and choose a meter, subdivision and click sound.
- **Build speed.** Start slowly and let the tempo trainer raise the pace every few bars. Set a timer for the session.
- **Test your timing.** Use the gap trainer to silence the click for a few bars. Listen for where you land when it comes back.
- **Play a set.** Keep the song title, tempo and a short note in view. Cue the next song while you play, or lock the controls to avoid accidental changes.

### Try Gig mode

Open the [web app](https://metronome.merkost.dev/app/) and choose **Practice → Gig mode → Create a setlist → Paste songs**. Copy this set into the text field.

```text
Friday Night Set

1. Midnight Train - 92 BPM, 4/4
2. Blue in Green - 66 BPM, 3/4
3. Chasing Light - 128 BPM, 4/4
```

Choose **Add songs**, then **Save**. Open the set and press **Start**. Tap **Next** to cue *Blue in Green*. **Stop** leaves it ready for your next start. **Go now** switches songs on the next bar.

> Gig mode is available on the web and in this source tree, ahead of the 1.7.0 store release. Reloading the web app clears its settings, presets and setlists. Keep a copy of your set.

## Build

Use JDK 21 and Android SDK Platform 37. The Gradle wrapper is included. A shallow clone skips the large release history.

```bash
git clone --depth 1 --branch dev https://github.com/Merkost/Metronome.git
cd Metronome
```

| Target | Run from the project root |
| --- | --- |
| macOS | `./gradlew :desktopApp:run` |
| Web | `./gradlew -PwebBuild=true :shared:wasmJsBrowserDevelopmentRun` |
| Android | `./gradlew :androidApp:assembleDebug` |
| iOS | Open [Metronome.xcodeproj](iosApp/Metronome.xcodeproj) in Xcode, select the Metronome scheme and run on a simulator. |

Firebase is optional. Android and iOS build without private configuration files. To use your own Firebase project, supply `androidApp/google-services.json` or `iosApp/iosApp/GoogleService-Info.plist` locally. Keep both out of Git.

### How it fits together

[Kotlin Multiplatform and Compose](shared/src/commonMain) share the beat engine, screens, state and translations. Koin connects them to [Android](shared/src/androidMain), [iOS](shared/src/iosMain), [desktop](shared/src/desktopMain) and [web](shared/src/wasmJsMain) audio and storage. The [website](docs) is served separately from the Kotlin/Wasm app.

### Checks

```bash
./gradlew :shared:testDebugUnitTest :shared:desktopTest
python3 tools/check-translations.py
node --test tools/tests/*.test.mjs
```

The [web checks](CONTRIBUTING.md#web-checks) run the production bundle in Chrome and play through the sample setlist.

## Get involved

[Email an idea privately](mailto:merkostdev%2Bmetronome@gmail.com?subject=Idea%20for%20Metronome), [suggest a feature publicly](https://github.com/Merkost/Metronome/issues/new?template=suggestion.yml) or [report a bug](https://github.com/Merkost/Metronome/issues/new?template=bug.yml). A description of what you were playing and what got in the way is a useful starting point.

[Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md) · [Roadmap](project-docs/strategy/ROADMAP.md) · [Project documentation](project-docs/README.md)

## License

Copyright 2023–2026 Merkost. The source code is available under the [Apache License 2.0](LICENSE).

The code license excludes the Metronome name and logo, store artwork, third-party marks and bundled sound recordings. Redistribution rights for the Wood, Click and Classic recordings are unverified. Use your own artwork and sounds when distributing a fork. [Inter](docs/fonts/inter-OFL.txt) and [Roboto](docs/fonts/roboto-OFL.txt) have separate font licenses.
