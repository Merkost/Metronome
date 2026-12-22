# Gig Playback Fixes Design

Approved for 1.7.0. The shared session controller now enforces the recovery decision for every playback entry point. The Android app owns its service binding until the activity is destroyed. The service keeps a started lifetime during playback and does not restart itself after process death.

## Purpose

A gig must not lose its click because the player opened a chart, took a call or turned a tablet. This design fixes four faults in Gig mode playback before 1.7.0 ships. It adds no setting, no new screen and no permission.

## Outcomes

- On Android, a gig keeps clicking when the player opens another app, whatever the Background playback setting says.
- A call, a lost headset or an audio failure never moves the set to another song and never restarts the click by itself.
- A set that was picked back up after a restart cannot start before the player answers whether to continue it.
- The stage never flashes more than three times a second.
- The main metronome and ordinary practice sets behave as they do today, with one exception: rotating a tablet or changing the system theme no longer stops the click.

## Chosen sequence

| Slice | Work | Size |
| --- | --- | --- |
| 1 | Keep the gig playing when the app is hidden | Small |
| 2 | Separate an interruption from Stop | Small |
| 3 | Guard a recovered set, limit the stage flash | Small |

The slices are independent. All three belong in 1.7.0, because Gig mode is new in that release. Slice 2 applies to every platform. Slice 1 is Android only.

## Starting point

### Android 17 emulator before the fixes

- With default settings, pressing Home stops the click. Gig mode does not change this.
- Locking the screen keeps the click playing with a foreground service.
- With Background playback on, a pause and a resume 13 seconds later from the system media controls both work.

### Code before the fixes

- `MainActivity.onStop` calls `MetronomeService.stopPlaying` unless Background playback is on. The setting is off by default (`AppDatastoreImpl.kt:74`). `shouldStopWhenHidden` in `BackgroundStopPolicy.kt` then lets the click continue only when the screen is off.
- `onStop` does not check `isChangingConfigurations`, and the manifest handles no configuration changes itself. A rotation, theme, language or font size change therefore counts as leaving the app.
- `MainActivity` only binds `MetronomeService`. Nothing starts it, except the actions on its own notification.
- `MetronomeViewModel.onStopClicked` serves both the musician and the system. Lost audio focus, denied focus, an audio failure (`onAudioUnavailable`), unplugged headphones and leaving the app all reach it.
- `PracticeSessionController.pause` lands on the cued song. That is right for Stop and wrong for a phone call.
- `PlaybackFocusCoordinator` resumes by itself when audio focus returns within 30 seconds. After the previous point, that can start the click in the wrong song.
- `PracticeSessionController.resume` clears `isRecovered`. The stage blocks Start on a recovered set, but the notification, media session and Live Activity call `onPlayPauseClicked` directly and skip the question.
- `StageTempo` in `GigStage.kt` flashes on every accented beat without calling `flashEnabledFor`. With every beat accented at 220 BPM, that is 3.7 flashes a second.

### Verified in the Android documentation

- A [bound-only service is destroyed when its last client unbinds](https://developer.android.com/develop/background-work/services/bound-services). A service that was also started keeps running until it is stopped.
- [Notifications tied to a media session are exempt](https://developer.android.com/develop/ui/views/notifications/notification-permission) from the Android 13 notification permission, so the controls appear even when the permission is denied.
- For apps targeting Android 16 or later, [orientation limits no longer apply on displays at least 600dp wide](https://developer.android.com/about/versions/16/behavior-changes-16). The app targets SDK 37, so its portrait lock has no effect on tablets.

## Existing behaviour retained

- Background playback keeps its meaning and its default for everything outside Gig mode.
- Swiping the app away from recents still ends playback.
- The screen lock rule, wake lock, notification layout and iOS background behaviour do not change.
- Stop still lands on the cued song, and Go now still changes on the bar line.

## Slice 1: playing while hidden

### The rule

```kotlin
fun shouldStopWhenHidden(
    backgroundPlay: Boolean,
    screenInteractive: Boolean,
    gigSession: Boolean = false,
    changingConfiguration: Boolean = false,
): Boolean = !backgroundPlay && !gigSession && screenInteractive && !changingConfiguration
```

- `gigSession` is true while the active session has `gig = true`, whether or not the stage is on screen. A player who leaves the stage and then opens another app keeps the click.
- It ends with the set. End set returns the app to its normal rule.
- `changingConfiguration` applies in every mode.
- `MainActivity.onStop` passes the background setting and configuration flag to `MetronomeService.onAppHidden`. The service reads the session from the view model and checks the screen state. The policy stays a pure function in common code.
- When the rule says to continue, nothing is stopped and `dismissed` is not set, so the media controls stay available between songs.

### Service lifetime

Keeping the click is not enough. On Android 8 to 11, Back can finish the activity, and the system can destroy it later on any version. The service would then be destroyed while the engine goes on playing with no foreground service and no controls.

- When playback starts, `MetronomeService` starts itself with `startService` before it calls `startForeground`.
- When playback stops, it calls `stopSelf`. While the app is open the binding keeps it alive, so the paused notification behaves as it does now.
- If the system refuses the start because the app is in the background, log it and continue. Playback already tolerates a refused foreground start.
- This applies to all playback, because the lifetime problem is the same with Background playback on.

### Why there is no setting

- Stopping the click mid-song is never what a player on stage wants, and the current setting is two screens away from Gig mode.
- Turning Background playback on for everyone was rejected. It would change how the main metronome behaves for people who rely on Home to stop it.
- A prompt on the stage was rejected, because the first time it matters is during a song.

The setting's description becomes "Play while using other apps. Gig mode always does." That is one changed string in eleven files. The Android sentence in `docs/support.html` and the FAQ in `docs/index.html` say the same.

## Slice 2: interruption is not Stop

```kotlin
enum class StopReason { Player, Interruption }
```

`onStopClicked` and `PracticeSessionController.pause` take a reason, with `Player` as the default.

| Source | Reason |
| --- | --- |
| Stage, main screen, notification, media session, Live Activity, desktop menu | Player |
| Lost or denied audio focus, including calls | Interruption |
| Unplugged or disconnected headphones | Interruption |
| Audio failure | Interruption |
| Leaving the app with Background playback off | Interruption |

- **Player:** unchanged. The set lands on the cued song.
- **Interruption:** the click stops, the current song stays, and the cue is dropped. A change already confirmed with Go now still lands, because the player asked for it.
- The cue is dropped rather than kept because a stopped stage has no cued state. Next selects the song again with one press.
- **No automatic restart in a gig.** While the session is a gig, a short focus loss is handled like a permanent one: nothing waits to resume, and audio focus is released. A click that returns by itself is out of phase with the band. The player presses Start.
- Outside Gig mode, the 30-second resume stays. A Stop or Pause from the player while it is waiting cancels it.
- Ducking for notifications stays in every mode.

`PlaybackFocusCoordinator` receives `mayResume: () -> Boolean` next to `isPlaying`, so the rule is tested without an engine.

Three other specs depend on this split: `2026-12-22-hands-free-control-design.md`, `2026-12-22-song-sections-design.md` and `2026-12-22-band-sync-design.md`. It is defined and built here once.

## Slice 3: recovered set and stage flash

- `onPlayPauseClicked` ignores Play while a recovered gig is waiting for an answer. The three answers on the stage remain the only way on. A recovered ordinary practice set still resumes on Play, as its own button does.
- `StageTempo` applies `flashEnabledFor` to accented beats too. Up to 180 BPM nothing changes. Above it, only beat one can flash, the rule the main screen already follows.
- `2026-12-22-meters-and-tempo-range-design.md` replaces this with a finer rule for longer meters. The limit of three flashes a second is the same.

## Tests

- **`BackgroundStopPolicyTest`:** every combination of the four inputs. A gig never stops, and a configuration change never stops.
- **`GigCueTest`:** an interruption with a song cued keeps the song and drops the cue. An interruption after Go now lands on the chosen song. Stop still lands on the cue.
- **`PlaybackFocusCoordinatorTest`:** no resume when `mayResume` is false, including when focus returns after one second. All existing cases pass unchanged.
- **View model:** Play from outside the stage is ignored on a recovered gig and accepted on a recovered practice set.
- **Flash:** for every meter and every BPM from 40 to 220 with all beats accented, no second holds more than three flashes.

The Android 17 emulator verified an app switch with a song playing and another cued, a deliberate Stop, Go now and ordinary practice stopping on Home. See the [test record](../strategy/2026-12-22-next-steps.md#verification-on-22-december). The full matrix below remains a store check, including Android 8 and longer waits.

| Check | Expected |
| --- | --- |
| Start a song, press Home, open another app for two minutes | Click continues, media controls visible |
| The same with notifications denied | The same on Android 13 and later |
| Start a song, press Back until the app closes | Click continues with a foreground service |
| Pause from the media controls, wait two minutes, play | The same song starts |
| End the set, start the main metronome, press Home | Click stops |
| Rotate a tablet and switch the system theme while playing, gig and main metronome | Click continues |
| Swipe the app away from recents while playing | Click stops, no notification left |

## To confirm

- On a real phone: a call with a song playing and with a song cued, and unplugged and disconnected headphones. An emulator cannot show what the player hears.
- Whether some phone makers' battery managers still stop a started foreground service during a two-hour set. The wake lock lasts four hours from each Start.
- Swiping away a playing task should stop the started service. The last emulator check covers this.

## Out of scope

- Headset buttons, song names in the notification and lock screen, and next or previous controls. See `2026-12-22-hands-free-control-design.md`.
- Keeping a foreground service between songs while nothing plays.
- Changing the default of Background playback.
- A new audio engine.
