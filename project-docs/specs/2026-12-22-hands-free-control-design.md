# Hands-Free Control Design

The first step is a hardware trial. Test on a Pixel with permission, preserving the current install. Use a wired or USB-C headset and a Bluetooth headset. No remote-control support is advertised yet.

## Purpose

A musician on stage has both hands busy. This feature lets them start, stop and change songs from a headset button, a Bluetooth remote, the lock screen, the system media controls or a foot pedal, with the same result as the buttons on the stage. It adds no account, network use or pairing screen, and nothing starts by itself.

## Outcomes

- Every source sends one of six commands, and each command has one meaning in each state of the app.
- In Gig mode, Next while playing only cues a song. No remote press can switch songs while the click plays, or end the set.
- The lock screen shows the song, its tempo and meter, and what comes next.
- An interruption never moves the set to another song and never restarts the click on stage.
- A foot pedal works in its common keyboard modes, and one press never counts twice.
- No store text claims headset or pedal support on a platform until real hardware has passed there.

## Chosen sequence

| Step | Work | Size | Depends on |
| --- | --- | --- | --- |
| 1 | Confirm media button routing on a real Android phone and choose the branch below | Small | A phone and two headsets |
| 2 | Shared command and press rules, with JVM tests | Medium | The gig playback fixes |
| 3 | Android media session, metadata and window controller | Medium | Step 2 |
| 4 | Silent track on Android, if step 1 calls for it | Small | Steps 1 and 3 |
| 5 | Pedal keys and stage focus | Small | Step 2 |
| 6 | iOS remote commands and session mode, behind a setting that is off by default | Large | Step 2 |
| 7 | Hardware pass and pedal test sheet, then store text | Medium | All of the above, and a pedal |

`2026-12-22-gig-playback-fixes-design.md` comes first. It separates an interruption from Stop, guards a recovered set and keeps the gig playing while the app is hidden. All three correct Gig mode even without a headset. Android and iOS can ship in separate releases.

## Starting point

### Verified in code

- `MetronomeService.kt` creates a framework `MediaSession` with `onPlay`, `onPause` and `onStop`. It has no next or previous, no `MediaButtonReceiver`, and `MainActivity.kt` never attaches a media controller to its window.
- `MetronomePlayerAndroid` plays through `SoundPool` only.
- `IosAudioSessionLease` always sets the playback category with `mixWithOthers`. It sets the category only when nobody holds the lease, and `MetronomePlayerIos` holds it from launch until the first Stop. There is no `MPRemoteCommandCenter` or Now Playing code. The Live Activity can only toggle playback.
- `PracticeSessionController.next` and `previous` cue a song when a gig is playing, and change it at once when it is stopped. In an ordinary set they change the step on the next bar while playing. Stop lands on the cued song.
- `GigStage.kt` handles Page Up, Page Down and Space when the key is released, on every platform. Arrows and Enter are not handled. Outside the stage, playback keys work only in the macOS app.
- The stage lock and the end-the-set prompt are Compose state in `MainScreen.kt`, so a service cannot see them.
- Both platforms already stop the click when a headset disconnects. A short focus loss pauses it and resumes within 30 seconds.

### Verified in official sources

- From Android 8, a media button goes to the last app with a media session that played audio locally ([media buttons](https://developer.android.com/media/legacy/media-buttons)).
- Android does not count `SoundPool` as playing. `PlaybackActivityMonitor` drops its start events with the note "SoundPool not ready for state reporting", in the Android 8, 12, 14, 15 and 16 sources and on the main branch ([source](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/audio/PlaybackActivityMonitor.java)). The emulator result is therefore expected on phones too, and is not specific to Android 17.
- A player muted through its own volume is not counted as playing either ([source](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/media/java/android/media/AudioPlaybackConfiguration.java)).
- The framework turns two quick presses of a play/pause button into Next and has no triple press. A third press becomes a separate play or pause ([source](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/media/java/android/media/session/MediaSession.java)).
- From Android 13, the buttons in the system media controls come from the `PlaybackState` actions, not from the notification ([media controls](https://developer.android.com/media/implement/surfaces/mobile)).
- An iOS app can become the Now Playing app only if it handles a remote command and its audio session does not mix ([WWDC22](https://developer.apple.com/videos/play/wwdc2022/110338/)). Activating such a session interrupts other apps' audio ([mixWithOthers](https://developer.apple.com/documentation/avfaudio/avaudiosession/categoryoptions-swift.struct/mixwithothers)).
- The newer NowPlaying framework needs iOS 27 and must not be combined with `MPRemoteCommandCenter` ([NowPlaying](https://developer.apple.com/documentation/nowplaying)).
- AirTurn's PEDpro sends Up and Down arrows by default, with Page Up/Page Down and Space/Enter as other modes ([manual](https://cdn.shopify.com/s/files/1/1109/4160/files/apps_PEDpro-Manual-English.pdf)). Its PED repeats the key action when held for more than two seconds ([manual](https://cdn.shopify.com/s/files/1/1109/4160/files/apps_PED-Manual-English.pdf)).

### Existing defects this work fixes

Found by reading the code, not reproduced on a device. Two related defects, an interruption that moves the set and Play on a recovered gig, belong to `2026-12-22-gig-playback-fixes-design.md`.

- A pedal that sends arrows, the PEDpro default, cannot change songs on the stage. On Android the arrows probably move focus between stage buttons instead, which has not been tried.
- Closing the end-the-set prompt does not explicitly return keyboard focus to the stage.

## Existing behaviour retained

- On-screen buttons, cue rules, Go now, count-in options and the set clock do not change.
- The lock blocks song changes and leaving the stage, never Start and Stop.
- `MetronomeEngine` timing, the Live Activity layout and the Android notification lifecycle do not change.
- Swiping the app away on Android still ends playback. A headset press never launches the app, so no `MediaButtonReceiver` is added.

## Step 1: real-phone confirmation

Use one physical Android phone, a wired or USB-C headset, and a Bluetooth headset. Play a song in another music app first, then start the click. Press play/pause with the stage visible, with the screen locked, and with another app in front and Background playback on. Each time, record what happened, the "Media button session" line from `adb shell dumpsys media_session`, and the state of our player in `adb shell dumpsys audio`.

- **Presses reach the app in every case:** add only the callbacks and rules below.
- **Presses are lost or go to the other music app (expected):** add the silent track described under Android, then repeat the check.
- **Still lost with the silent track:** ship the system media controls and pedal keys, make no headset claim on Android, and return to this when an `AudioTrack` click renderer exists. Do not rewrite the audio engine for this feature alone.

## Command rules

The commands are Play, Pause, Toggle, Stop, Next and Previous. `MetronomeViewModel.onRemoteCommand` is the only entry for the media session, notification actions, iOS remote commands, the Live Activity and stage keys. A pure function decides the result from the current state. "Playing" includes the count-in. Pause and Stop always do the same thing.

| State | Play | Pause, Stop | Next | Previous |
| --- | --- | --- | --- | --- |
| Main metronome, stopped | Start | Nothing | Nothing | Nothing |
| Main metronome, playing | Nothing | Stop | Nothing | Nothing |
| Practice Set, stopped | Start the current step | Nothing | Next step at once, silent | Previous step at once, silent |
| Practice Set, playing | Nothing | Stop | Next step on the next bar | Previous step on the next bar |
| Gig, stopped | Start the current song | Nothing | Select the next song, silent | Select the previous song, silent |
| Gig, playing | Nothing | Stop on this song | Cue the next song | Cue the previous song |
| Gig, song cued | Nothing | Stop and land on the cued song | Move the cue one song on | Move the cue one song back |
| Gig, Go now waiting for the bar | Nothing | Stop and land on that song | Nothing | Nothing |

- Toggle means Play when stopped and Pause when playing. For a session, playing is read from `playbackIntent`, so two quick commands cannot act on an old state.
- Play never means Go now. A hands-free song change is Next, Stop, then Play.
- Moving the cue back to the current song cancels it, as today.
- In a Practice Set, Next and Previous do nothing while a step change is already waiting for the bar.
- Stop during a count-in stops at once. The next Play begins the count-in again. Next and Previous during a count-in follow the playing rows.
- On the last song or step, Next does nothing. It never opens the prompt and never ends the set. On the first, Previous does nothing.
- While the end-the-set prompt is open, Play, Pause, Toggle and Stop work and the prompt stays open. Next and Previous do nothing. No remote command confirms or cancels the prompt.
- While the stage is locked, Next and Previous do nothing from any source, and the system shows them as unavailable.
- While a recovered gig set is asking whether to continue, every command is ignored. A recovered ordinary set resumes on Play, as its on-screen button does.
- Commands are ignored during the welcome screens and while a session is finishing. A command that arrives before saved state has loaded waits for it.
- Next and Previous never change tempo, trainers, timers or saved tempos.

The lock and prompt state move from `MainScreen.kt` into the view model so that these rules hold when the stage is not on screen.

## Press rules

- **One press** is Toggle, **two** is Next and **three** is Previous. This matches what [recent AirPods](https://support.apple.com/102628) send.
- iOS and most Bluetooth headsets are assumed to count presses themselves and send a finished command. The app counts only on Android, for `KEYCODE_HEADSETHOOK` and `KEYCODE_MEDIA_PLAY_PAUSE`, by overriding `onMediaButtonEvent`. Without this, a triple press would cue a song and then stop the click.
- A press is counted on key down, and a held button counts once. The count closes 300 ms after the last press, or immediately on the third. Further presses are ignored until 300 ms pass without one.
- Counting delays Start and Stop by 300 ms, the same wait the framework uses. When neither Next nor Previous is available, a single press acts at once.
- Toggle, Next or Previous from a headset, remote or pedal is dropped if the same command arrived less than 300 ms earlier. Every arrival restarts that window, including dropped ones, so a bouncing or repeating pedal acts once. Play, Pause and Stop are not filtered, and neither are on-screen buttons or the Live Activity.

## Interruptions

The first three rules are built by `2026-12-22-gig-playback-fixes-design.md` and repeated here because headset commands depend on them.

- A stop the musician did not ask for keeps the current song and cancels the cue. This covers calls, other audio focus loss, a lost headset, an audio failure and the Android stop on leaving the app. `PracticeSessionController.pause` receives the reason. A change already confirmed with Go now still lands.
- In Gig mode the click never resumes by itself, because it would return out of phase with the band. The musician presses Play.
- Outside Gig mode, the resume within 30 seconds stays. Pause or Stop from any source while it is pending cancels it.
- Brief ducking still lowers the click to 40 percent and restores it, in every mode.
- When a headset disconnects, the click stops and stays stopped after it reconnects. It never moves to the speaker. Losing a pedal or a remote that carries no audio does not stop the click.
- Play during a call stays stopped if the system refuses audio focus or session activation.

## System metadata

| State | Title | Second line | Album field |
| --- | --- | --- | --- |
| Main metronome | `120 BPM` | `Metronome · 4/4` | Empty |
| Practice Set | Step name | `92 BPM · 4/4` | `Step 2 of 5 · set name` |
| Gig | Song name | `92 BPM · 4/4 · Up next: Blue in Green` | `Song 2 of 9 · set name` |
| Gig, cued | Song name | `92 BPM · 4/4 · Cued: Blue in Green` | `Song 2 of 9 · set name` |
| Gig, last song | Song name | `92 BPM · 4/4 · Last song` | `Song 9 of 9 · set name` |

- Tempo comes first on the second line so that it survives truncation. Up next follows the existing "Show the next song" option. A cue is always shown.
- Notes, duration, position and artwork are never published. Metadata changes only when the song, tempo, meter, cue or playing state changes, not on each beat.
- **Android:** title, artist and album in `MediaMetadata`. The notification uses the same title and second line. This applies in every mode.
- **iOS:** title, artist, album and a playback rate of 1 or 0, only in Gig mode with the setting on. On iOS 18 and later the entry is [excluded from suggestions](https://developer.apple.com/documentation/mediaplayer/mpnowplayinginfopropertyexcludefromsuggestions), so songs stay out of Journal and Siri suggestions.
- **macOS and web:** no system metadata and no media keys. Keyboard and pedal keys still work on the stage.
- The common state uses `UiText`. New strings are added to all eleven string files.

## Android

- `PlaybackState` offers Next and Previous only when the rules allow them. The session gains `onSkipToNext` and `onSkipToPrevious`.
- The notification gains Previous and Next actions during a session, for Android 12 and earlier.
- `MainActivity` attaches a media controller for the session while the service is connected. Keys delivered to the visible window then reach the session, whichever app played last. Bluetooth headset buttons take a [system route](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/android/app/src/com/android/bluetooth/audio_util/MediaPlayerList.java) and still depend on step 1.
- If step 1 calls for it, `MetronomeService` plays a looping `AudioTrack` of zero samples while the click is playing, next to the existing wake lock. It uses media attributes, full track volume and no audio focus of its own. If it cannot start, the click continues. It is removed once the click itself uses `AudioTrack`.
- There is no setting. The app already takes full audio focus on Android, so remote control costs the musician nothing.

## iOS

- Add a `RemoteControls` interface with a Koin binding, and an implementation in `iosMain` that uses `MPRemoteCommandCenter` and `MPNowPlayingInfoCenter`. The NowPlaying framework is rejected because the app supports iOS versions before 27. Unavailable commands are disabled rather than failing.
- `GigSettings` gains `remoteControl`, default **off**. The row appears only on iOS, in Stage options: "Headset and lock screen controls", with "Stops audio from other apps during the set".
- Off is the default because the cost lands on stage. A band that plays backing tracks from another app would lose them on the first Start after an update.
- The main metronome and ordinary Practice Sets keep the mixing session and have no headset control on iOS. The Live Activity remains their lock screen control.
- With the setting on, the non-mixing session begins at the first Start of a set, not when the stage opens. It is held through Stop, by one extra lease owner, so the app can stay the Now Playing app between songs.
- The session returns to mixing when the set ends or the setting is turned off. Remote commands and metadata are removed, and other apps are told they may resume.
- `IosAudioSessionLease` applies a requested mode whenever it differs from the current one. A mode changes only while the click is stopped, so switching the setting mid-song takes effect at the next Start.

## Pedal keys and focus

| Key on the stage | Command |
| --- | --- |
| Page Up, Up, Left | Previous |
| Page Down, Down, Right | Next |
| Space | Toggle |
| Enter, numpad Enter | Next |

- Left and Right follow the pedal, not the text direction, so they do not swap in right-to-left layouts.
- A two-switch pedal in Space/Enter mode can run a whole set: Next, Stop, Play. In arrow or page mode it can only choose songs, and the guide text says so once a pedal has passed.
- Keys keep acting on release, as on-screen buttons do. A held key then acts once on a normal keyboard, and the 300 ms window covers pedals that repeat full presses. Move to key down only if the test sheet shows a noticeable delay.
- Combinations with Shift, Ctrl, Alt or Meta are ignored, as today. Tab still moves between stage buttons. Space and Enter press a focused button and do not also reach the stage.
- While a sheet or the prompt is open, keys belong to it and the stage ignores them. Headset and lock screen commands still work.
- The prompt opens with focus on Cancel, so a stray Space or Enter cannot end the set.
- The stage takes focus back when a sheet or prompt closes, when the app returns to the front, and when a focused button disappears.

## Pedal test sheet

One row per pedal, mode and platform. No physical pedal has been tried, so the sheet starts empty. A pedal passes when every check works ten times in a row.

| Pedal and firmware | Mode | Platform and OS | Keys sent | Down-to-up time | Repeat when held | Next, Previous | Start, Stop | First press after touching the screen | After sheet and prompt | After reconnect | Pass |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| | Up/Down | Android | | | | | | | | | |
| | Page Up/Down | Android | | | | | | | | | |
| | Space/Enter | Android | | | | | | | | | |
| | Up/Down | iOS | | | | | | | | | |
| | Page Up/Down | iOS | | | | | | | | | |
| | Space/Enter | iOS | | | | | | | | | |

## Tests on the JVM

Common tests, run with `./gradlew :shared:testDebugUnitTest`:

- Every cell of the command table, plus count-in, last song, prompt, lock, recovery, welcome and finishing.
- Next while playing never sets `pendingStepIndex` in a gig, and no command sequence ends a set.
- One, two, three and four presses with a controlled clock, a held button, and the immediate path when Next and Previous are unavailable. The 300 ms window for bounce, a held repeating pedal, and two deliberate presses.
- A system stop keeps the song and drops the cue. A musician's Stop still lands on the cue.
- No automatic resume in a gig, and a pending resume cancelled by Pause.
- Metadata for each row above, with "Show the next song" on and off.
- The key table, including modifiers and key down events. Extend `AppPresentationTest`, `GigCueTest` and `PlaybackFocusCoordinatorTest`.

Media session routing, the iOS audio session and real focus behaviour are not covered by these tests.

## Before hardware testing

- **Safe to build:** the shared rules, Android callbacks, metadata and window controller, pedal keys and focus, and the iOS code with its setting hidden in release builds.
- **Wait for hardware:** releasing the silent track, showing the iOS setting, and any store, website or What's New text about headsets, remotes or pedals. Each claim names only the platforms that passed.

## To confirm on hardware

- The step 1 result, on a second phone brand if one is available.
- Whether the silent track changes click timing or battery use. Record the click with and without it.
- Whether one, two and three presses arrive as expected from a wired headset, a USB-C headset, AirPods and one other Bluetooth headset, on both platforms.
- On iOS, whether Play works from the lock screen after the set has been stopped for 10 seconds, 1 minute and 10 minutes, and whether changing the session mode delays or drops the first click.
- How Now Playing and the Live Activity look together, and whether missing duration shows a misleading progress bar.
- A real incoming call, declined and answered, with a song playing and with a song cued.
- Whether iPhone and iPad deliver arrow and page keys to the stage, and whether the first pedal press after a touch is lost on Android.

## Boundaries with other specs

- `2026-12-22-gig-playback-fixes-design.md` owns the stop reason, the recovered-set guard, the service lifetime and the foreground start. Play from a headset needs all of them while the app is hidden. This spec does not change them.
- In `2026-12-22-song-sections-design.md` and `2026-12-22-band-sync-design.md`, Next and Previous still mean songs.
- A band sync follower ignores Next and Previous. That spec must also say what Play, Pause and Toggle do on a follower's headset. Changes received from the leader must not pass through the press rules.

## Out of scope

Pedal keys on the main screen of phones, MIDI, pedal SDKs, a key mapping screen, long-press actions, volume keys, voice control, spoken or audible confirmation of a cue, watch apps, song controls in the Live Activity, macOS and web media keys, resuming after a restart from the system media controls, and a new audio engine.

## Decisions

- Locking the stage blocks Next and Previous from every source. Start and Stop stay available.
- Use 300 ms as the initial press interval and measure missed and duplicate commands on real hardware.
- Make iOS controls opt-in for Gig mode first. Consider ordinary practice sets after musicians have tried the stage controls.
