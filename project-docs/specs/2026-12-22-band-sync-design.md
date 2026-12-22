# Band Sync Design

Revisit after five independent requests or three bands willing to test. Measure actual phones before designing a public release.

## Purpose

Band sync lets two or more phones play the same click in Gig mode while one person moves the set forward for everyone. It works on a local network with no account, server or internet connection.

**This should not be built yet.** Two phones can only click together if each one knows how long its own sound takes to leave the speaker. No player in the app measures that, and click timing on physical phones has never been recorded. This spec puts measurement first, then a small two-phone experiment, and commits to the feature only if both pass.

## Outcomes

- On a speaker or wired headphones, two phones click within 10 ms of each other for 95% of beats, and never more than 20 ms apart.
- The leader starts, stops and changes songs once. Every phone changes song on the same bar line.
- A lost network never stops a click. Each phone carries on with its own timeline.
- A phone that joins late or returns comes in on a bar line, in the right song.
- A player who never uses band sync sees one extra row in two sheets and no permission prompt.

## Chosen sequence

Each step must pass before the next one starts.

1. Record the shipping app on physical phones. This needs no new app code.
2. Ship the scheduled audio renderers, roadmap items R5-01 to R5-03, and record them the same way.
3. Run a throwaway two-phone experiment that measures the real difference between phones.
4. Build the shared rules in common code with simulated networks, then the transports, engine connection, stage UI and privacy text.

Until then, sharing a setlist as text (`2026-12-22-share-setlist-text-design.md`) gives every player the same songs and tempos.

## Starting point

### Verified in code

| Platform | How a click plays | Output delay known to the app |
| --- | --- | --- |
| Android | `SoundPool.play` when the coroutine wakes (`MetronomePlayerAndroid`) | None. The 200 ms warm-up is a fixed guess |
| iOS | `scheduleBuffer` with `atTime = null` (`MetronomePlayerIos`) | None. The 120 ms warm-up is a fixed guess |
| macOS | `SourceDataLine` with a 512-frame buffer (`MetronomePlayerDesktop`) | None. The buffer alone holds about 11 ms |
| Web | `MetronomeWebAudio.play` with no start time (`MetronomePlayerWasm`) | None |

- R5-01 to R5-04 are not in the code, and `tools/timing-rig/` and `project-docs/verification/` do not exist. Roadmap release numbers no longer match shipped versions, so this spec uses item ids.
- `BeatTimeline` moves its anchor to the current instant after a severe stall, and after a meter change at a bar line. In a band, each phone would move by a different amount.
- A cued song changes on the next bar line without a count-in. A count-in plays only when playback starts.
- Lost audio focus, unplugged headphones and the notification's Pause all call `MetronomeViewModel.onStopClicked`, so today the app cannot tell an interruption from a deliberate stop. `2026-12-22-gig-playback-fixes-design.md` changes this.
- On Android, leaving the app with the screen on stops the click unless background playback is enabled.
- The app targets SDK 37. Its manifest does not declare `INTERNET`, which arrives through library manifests. iOS has no local network text and no entitlements file. The Mac release checks reject both network entitlements (`FORBIDDEN_ENTITLEMENTS` in `tools/macos/release_support.py`).
- The code is being released under Apache-2.0. It has no networking dependency and no native build.
- `PRODUCT.md` rules out required accounts and favours local data. The exclusion of cloud sync and sharing links is written in `ROADMAP.md`, sections 9 and 10.

### Verified in official documentation

- Ableton Link is [licensed under GPLv2+ or a proprietary licence](https://github.com/Ableton/link) agreed with Ableton. The free [LinkKit licence](https://github.com/Ableton/LinkKit/blob/master/LICENSE.md) covers iOS apps only, and LinkKit needs [Apple's multicast entitlement and a fixed settings screen](https://ableton.github.io/linkkit/).
- Link shares tempo, beat and phase, and [no participant owns the tempo](https://ableton.github.io/link/). Its test plan allows less than 3 ms of audio error.
- On iOS, [Bonjour and outgoing local traffic need the Local Network permission](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy). Declared Bonjour types and direct UDP do not need the multicast entitlement. No general API reports the permission, but Bonjour fails with a policy-denied error. The simulator does not support this permission.
- On Android 17, [apps targeting SDK 37 need the `ACCESS_LOCAL_NETWORK` runtime permission](https://developer.android.com/privacy-and-security/local-network-permission). A [system picker](https://developer.android.com/reference/android/net/nsd/DiscoveryRequest) lets a user choose one service without it.
- Bluetooth scanning on [Android 11 and lower needs location permission](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions), and the app supports Android 8. Apple asks accessories for a [connection interval of at least 15 ms](https://developer.apple.com/library/archive/qa/qa1931/_index.html).
- An iOS app playing background audio keeps running. A [suspended app receives nothing and can lose its sockets](https://developer.apple.com/library/archive/technotes/tn2277/_index.html).

Rivals, from their store pages: [GigClick](https://apps.apple.com/lv/app/gigclick-metronome-setlist/id6816793607) uses a leader phone on the same Wi-Fi or hotspot, a joining code, and a click offset set by ear. An iPhone leader gives at least two seconds' notice of a change. [Band Metronome](https://apps.apple.com/us/app/-/id1471605311) uses Ableton Link.

## Technology decision

| | Ableton Link | Own protocol on the local network | Bluetooth LE |
| --- | --- | --- | --- |
| Licence | Free for iOS only. Android needs an agreement with Ableton, or shipping that app under the GPL instead of Apache-2.0 alone | Nothing to license | Nothing to license |
| Gives | Proven beat sync, and sync with music software | Beat, song, cue, start and stop, with one leader | The same, without Wi-Fi |
| Lacks | Song titles, cues and a leader, so a second channel is still needed | Sync with other apps | Even delivery. It also shares the radio with Bluetooth headphones |
| Kotlin Multiplatform work | Two different SDKs, plus the app's first native Android build | Rules in common code, a thin transport per platform | Two Bluetooth stacks, each in both roles |
| Permissions | Local network, plus an entitlement from Apple | Local network | Bluetooth, plus location on Android 8 to 11 |

**Recommendation: an own protocol over direct UDP, found through Bonjour on iOS and `NsdManager` on Android.** It covers both platforms with no agreement, supports one leader, and carries the song as well as the beat. Link stays parked for playing with music software. Bluetooth stays out.

## Timing target and measurement

- **Aligned, speaker or wired:** 95% of beats within 10 ms, none beyond 20 ms, over 10 minutes.
- **Network lost:** still within 20 ms after 5 minutes.
- **Bluetooth headphones:** 95% of beats within 20 ms after manual adjustment. The app calls this less exact.
- Sound travels about 3.4 metres in 10 ms, so the error is no larger than normal distances on a stage. The budget is 2 ms for clock agreement, 3 ms per phone for output delay and 1 ms per phone for jitter. Trained listeners need [15 to 20 ms to tell which of two tones came first](https://pmc.ncbi.nlm.nih.gov/articles/PMC6561579).

**Measurement 1, the shipping app.** Connect two phones' headphone outputs to the left and right inputs of a stereo audio interface. Set both to 120 BPM with the same sound, start them by hand and record 10 minutes at 48 kHz. Report each phone's 95th percentile and maximum deviation from an even click, and how the gap between the phones changes per minute. The starting gap means nothing here. Build the R5-04 rig for this.

**Measurement 2, the new renderers.** Repeat it after R5-01 to R5-03. Pass at the roadmap limits: a 95th percentile of 1.0 ms on Android and 0.5 ms on iOS.

**Measurement 3, two phones together.** A debug-only build exchanges clock probes and plays one timeline with automatic delay compensation. It has no setlist or joining flow and is deleted afterwards.

- Wired routes use the stereo recording and compare the channels beat by beat.
- Speakers and Bluetooth use one recorder at an equal distance from both phones. One phone sounds odd bars and the other even bars, and the script compares the two beat grids.
- Test Android with Android from another maker, Android with iPhone, and iPhone with iPhone. Restart both apps ten times per pair, because a delay that changes on every start cannot be fixed by an offset.

## Existing behavior retained

Without a band, playback, cueing, count-in, locking and session storage behave exactly as they do now. `BeatTimeline` stays the authority for solo playback, and `PracticeSessionController` for the leader's set. Next while playing only cues, Go now changes on a bar line, and Stop lands on the cued song.

## Leader and followers

- A band has one leader and up to seven followers. The leader owns tempo, meter, subdivision, accents, count-in, current song, cue, start and stop.
- A follower owns its sound, volume, stereo position, haptics, stage appearance, lock, click timing and whether its click is heard.
- A follower cannot change tempo or song. Next, Previous and Go now are hidden, and pedal, keyboard or headset presses for them do nothing. Pause on a headset, notification or Live Activity silences a follower's click, Play turns it back on, and toggle switches between the two.
- Follower mode does not use `PracticeSessionController`. It never writes presets, sets, sessions or the remembered manual setup. Playing time still counts towards practice time.
- A phone with an open set must end it before joining, using the existing replacement confirmation.
- Start is scheduled 600 ms ahead when a follower is connected. With none, it starts as it does today.
- A song change uses the first bar line at least 600 ms ahead, for the leader too. At fast tempos that can be the second or third bar line. Tempo, meter or accent edits made outside the stage follow the same rule.
- Stop is immediate on the leader and applies on each follower when it arrives.
- An interruption is not a stop. A call, lost audio focus or unplugged headphones silences only that phone, and the band continues. Only a deliberate Stop stops everyone, which needs the `StopReason` built in `2026-12-22-gig-playback-fixes-design.md`.

### Joining, losing and leaving

- A late joiner measures the clock for about one second, then sounds from the next bar line. During a count-in it can enter on the next beat.
- After 3 seconds without a message, a follower shows "On your own" and keeps clicking the current song with no time limit. A change it already received still happens. It can silence its click or leave, but not advance the set, because it does not hold the set.
- When contact returns, the follower moves to the leader's song on a bar line, or stops if the leader has stopped.
- When the leader ends the band, followers keep clicking until they stop. No phone takes over automatically. Another player can lead a new band from their own set.
- If the leader's app restarts, the existing recovered-set choice appears first. Continuing reopens the same band, and followers rejoin without a code for 6 hours, matching the existing stale-set limit.

## Clock, timeline and delay

- All times use each phone's monotonic clock, never the time of day.
- A follower sends 20 probes in the first second, then one per second. Each reply gives an offset and a round trip. The estimate uses the fastest quarter of the last 64 probes.
- After 30 seconds the estimate includes how quickly the two clocks drift apart, which keeps a phone accurate once the network is lost. The estimate is discarded if the app was suspended.
- The leader sends complete snapshots, not commands: the current timeline, plus the next one and its bar line when a change is scheduled. A snapshot goes out five times over 80 ms after a change, then every 500 ms. Any one is enough, and older ones are ignored.
- Each beat is calculated from the anchor, not from the previous beat, so a stalled phone returns to the right beat and bar.
- Ignore errors under 2 ms. Correct 2 to 20 ms by at most 2 ms per beat, and larger errors once, at the next bar line.
- Every phone, including the leader, sends its click early by its own delay, so the sound leaves on the shared beat. No phone needs another phone's delay.
- The automatic value comes from `outputLatency()` in R5-01 and is read again on every route change: [`AVAudioSession.outputLatency`](https://developer.apple.com/documentation/avfaudio/avaudiosession/outputlatency) plus the buffer duration on iOS, and [`AudioTrack.getTimestamp`](https://developer.android.com/reference/android/media/AudioTrack) on Android.
- **Click timing** adds a manual correction from -100 to +300 ms in 1 ms steps, labelled Later and Earlier. It is saved per output route and can change while the click plays. To set it, put the phone beside the leader's and move the value until two clicks sound like one.
- The total correction is limited to 0 to 300 ms. The 600 ms notice covers that, 200 ms of audio scheduling and 100 ms for delivery.
- Bluetooth headphones are allowed. The first time, the stage says "Bluetooth delays your click. Line it up before you play" and opens Click timing. If the system reports no delay, start from 150 ms, as R6-01 proposes.
- R6-01 avoids a calibration control for solo use. That still holds: Click timing appears only while in a band.

## Messages and shared data

- The leader registers a Bonjour service, `_metronomeband._udp`, on a free port, and followers send directly to it. The band name is visible to anyone on that network.
- Each message fits in 1,200 bytes and carries a protocol version. A mismatch shows "Update Metronome on both phones".
- A random four-digit code admits a phone. Five wrong codes from one address block it for a minute. An accepted phone receives a random token that every later message must carry.
- Messages are not encrypted. The code keeps out strangers and neighbouring bands, but someone recording traffic on the same Wi-Fi could read song titles.
- **Shared:** band name, random band and player ids, monotonic times, whether each follower is aligned, playing state, tempo, meter, subdivision, accents, count-in, the current song's title and position, the song count, and the next or cued song's title, tempo and meter.
- **Never leaves the phone:** notes, the set name, the rest of the setlist, presets, history, statistics, sound, volume, click timing, headphone names, device name and model, and the time of day.
- No analytics event mentions a band. Crash logs never contain band names, titles, codes or addresses.

## Join flow and stage

- **Lead:** Stage options gains one row, "Lead the band". It shows the band name, the code, the number of connected phones and one line saying what is shared. The name defaults to "Band" and two digits, is editable, and never uses the device name.
- **Join:** the Gig mode setlist sheet gains one text button, "Join a band", shown even when there are no sets. The player picks a band, types the code and lands on the stage.
- If no band appears after 5 seconds, say to use the same Wi-Fi, and that guest networks often block phones, so a hotspot from one phone may work better.
- The leader's header caption gains a small icon and a count. Followers see "Following Band 42", "Joining" or "On your own" there. Words carry the state, not colour alone, and changes are announced politely.
- The follower's stage reuses the tempo, song, beats, Up next and lock. Its large button is "Silence my click" or "Turn click on". Beats stay visible while silent.
- There is no player list, chat, readiness check or band screen. At large text sizes, band status replaces the set time first.

## Permissions

| | Leader | Follower |
| --- | --- | --- |
| iOS | Local Network prompt | Local Network prompt |
| Android 17 | `ACCESS_LOCAL_NETWORK` prompt | System picker, no permission |
| Android 8 to 16 | No prompt | No prompt |

- The prompt appears only after a tap on "Lead the band" or "Join a band". iOS adds `NSBonjourServices` and a translated `NSLocalNetworkUsageDescription`: "Metronome uses your local network to play in time with phones in your band." Android declares `INTERNET`, `ACCESS_NETWORK_STATE` and `ACCESS_LOCAL_NETWORK` itself.
- **Denied:** the sheet says "Metronome can't reach your band without local network access" and offers Open settings. Gig mode works as before, and the app does not ask again by itself. **Revoked during a set:** treat it as a lost network. **Picker dismissed:** return to the sheet with no error.

## Background and platforms

- While a click plays, a phone stays in the band with the screen locked or another app open. On Android this needs slice 1 of `2026-12-22-gig-playback-fixes-design.md`.
- Between songs nothing plays, so iOS can suspend a hidden app and it would miss the next start. In a band, the stage keeps the screen awake even if that setting is off. The app does not play silence to stay awake. A phone that returns to the foreground reconnects and enters on the next bar line.
- Android holds the [low-latency Wi-Fi lock](https://developer.android.com/reference/android/net/wifi/WifiManager#WIFI_MODE_FULL_LOW_LATENCY) while in a band. It works only in the foreground with the screen on.
- Android phones and tablets, iPhone and iPad can lead and follow. macOS is left out at first because it needs network entitlements, a changed release rule and a measured audio path. The web is left out because a browser page cannot register a Bonjour service or open a UDP socket.

## State ownership

- `BandClockEstimator` owns offset and drift, and `BandTimeline` owns beat positions. Both are common code without coroutines or platform calls.
- `BandLeader` turns session and metronome changes into snapshots. `BandFollower` owns alignment, network loss and rejoining.
- `BandTransport` is a common interface bound in Koin, using `NsdManager` and datagram sockets on Android and the Network framework on iOS.
- `MetronomeEngine` takes beat deadlines from the solo or band timeline and never touches the network.

## Tests

These run on the JVM with virtual time. They prove the rules, not what phones sound like.

- Estimate clocks with large offsets, drift up to 100 parts per million, uneven delay and jitter. The error stays within half the round trip of the probes used.
- Run one leader and three followers for 30 simulated minutes with 0%, 10% and 30% loss, duplicates and reordering. Beats agree within 2 ms when delay is equal in both directions.
- Drop the network for 5 minutes, then restore it with the leader in the same song, in another song, and stopped.
- Lose four of the five copies of a change, then all five. A phone may enter a bar late, never out of phase.
- Join during a count-in, mid-bar, with a change pending and while stopped. Change songs across different meters at 40 and 220 BPM, and stall a follower for several seconds.
- Interrupt the leader's audio and check that followers continue. Press Stop and check that they stop.
- Check that follower mode writes no preset, set, session or manual setup.
- Round-trip every message, reject damaged, oversized, unknown-version and wrong-token ones, and assert that notes and set names are never encoded.
- Drive two `MetronomeEngine` instances with separately skewed clocks, extending `MetronomePulseIntegrationTest`.

## Privacy and store text

- `docs/privacy.html` says stored data "never leaves your device". Replace that sentence with: "This data stays on your device unless you choose to play with a band. Phones in your band then receive the band name, song titles, tempos and beat over your local network. Nothing is sent to us, and song notes stay on your phone." Add playing with a band to `PRODUCT.md`, which describes musicians practising independently.
- Google Play counts [data leaving the device](https://support.google.com/googleplay/android-developer/answer/10787469) as collected, with some exceptions, so review the declaration. Apple's [definition](https://developer.apple.com/app-store/app-privacy-details/) covers data the developer or partners can access, which this design does not create.
- Store text must not say "perfect sync" or give a figure without a published measurement.

## Assumptions

- Two phones' clocks drift apart by about 20 parts per million, or 1.2 ms per minute, until measurement 1 gives a real figure.
- The 600 ms notice, 3-second limit, probe rates and correction steps are starting values to tune in measurement 3.
- Android phones provide usable output timestamps on common routes, and most bands can share Wi-Fi or one phone's hotspot.

## To confirm on hardware

- Every figure in the timing target, and whether reported delay matches real delay on speaker, wired and Bluetooth.
- Whether Bonjour finds phones across an iPhone hotspot, an Android hotspot and a typical venue router.
- Whether the Android 17 picker allows UDP replies from the chosen phone, and rejoining without showing again. If not, followers need the permission too.
- Round trips and loss in a full room, and with the screen locked while playing.
- What happens to each phone's monotonic clock and sockets after sleep, and the prompts and denied states on a real iPhone.

## Out of scope

- Ableton Link, MIDI clock, Bluetooth transport, macOS, web, internet play and servers.
- Sending audio, notes or whole setlists, controlling another phone, several leaders and automatic choice of a new leader.
- Sections inside a song (`2026-12-22-song-sections-design.md`). If both ship, a section change is one more scheduled timeline change and follows the 600 ms rule.

## Rough size

In the roadmap's developer-days, estimated by comparison with its items: 15.5 for R5-01 to R5-04, which are already planned, then 3 for the two-phone experiment. Band sync after that is about 20: clock, timeline, messages and tests 4; engine, session and stop reasons 3.5; transports and permissions 5.5; stage and ten translations 3; privacy and store text 1; physical-device pass 3.

## Go or no-go

Build only when all of these are true:

- Gig mode has been released, and at least five separate reviews or messages ask to play together, or three bands agree to test.
- The new renderers have shipped and passed measurement 2.
- Measurement 3 meets the target on every speaker and wired pair, or misses it by a steady amount that Click timing corrects.
- The Android click survives switching apps during a gig.

Do not build if a speaker or wired pair stays beyond 20 ms after adjustment, if one phone's delay changes by more than 5 ms between restarts, or if hotspots cannot connect iPhone and Android. Keep text sharing instead and record the result in the roadmap.

## Decisions

- Explain that the leader shares song titles before anyone joins. Do not send notes or the whole setlist.
- Decide whether a typed address is useful after hotspot and venue discovery trials.
- Register the service name with IANA before a public implementation ships.
