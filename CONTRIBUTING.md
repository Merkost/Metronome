# Contributing to Metronome

Musicians, translators and developers are welcome. You can help by describing a rehearsal, correcting one phrase or fixing a bug.

## Ideas and problems

[Email an idea privately](mailto:merkostdev%2Bmetronome@gmail.com?subject=Idea%20for%20Metronome) or use the [support page](https://metronome.merkost.dev/support). For a public discussion, [suggest a feature](https://github.com/Merkost/Metronome/issues/new?template=suggestion.yml) or [report a problem](https://github.com/Merkost/Metronome/issues/new?template=bug.yml) on GitHub. Leave personal information and private setlists out of public reports.

For timing problems, include your device, operating system, output device, tempo, meter and what you heard. Mention whether the screen was locked or you switched apps.

## Translations

Start with the [English strings](shared/src/commonMain/composeResources/values/strings.xml). Edit the matching [locale](shared/src/commonMain/composeResources), preserving placeholders such as `%1$d`. Add new strings to English and all ten translations. Run `python3 tools/check-translations.py`.

## Code

1. Follow the [build guide](README.md#build) and create a branch from `dev`. For larger changes, a short discussion early on can save time.
2. Read the [project conventions](AGENTS.md). Keep shared behavior in Kotlin, platform services behind interfaces wired with Koin, and wording in string resources.
3. Add tests for changed behavior and run the [checks](README.md#checks). If you touch playback, describe how you verified the beat. Include light and dark screenshots for visual changes.
4. Open a pull request against `dev`. Summarize the user-visible change and say which targets you tested. Keep credentials, signing files, build logs and packaged releases out of the patch.

## Web checks

Install Chrome and Node.js 22. Run each Gradle build separately. The web build uses Compose 1.13.0 so the browser can find the current controls after a dialog closes. Leave `-PwebBuild=true` off native builds.

```bash
npm ci --prefix web/design-review
./gradlew -PwebBuild=true :shared:wasmJsBrowserDistribution
node tools/check-web-app.mjs
```

The check runs the local bundle in a fresh Chrome session. It opens and closes Practice, pastes three songs, starts the set and checks that Stop leaves the next song ready. The deployment workflow runs it before publishing.

To refresh the README artwork after changing the website screenshots, run `node tools/render-readme.mjs`.

Source contributions use the [Apache License 2.0](LICENSE). Include the source and licensing terms for any new media.
