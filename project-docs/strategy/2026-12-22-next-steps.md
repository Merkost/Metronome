# After Gig mode · 22 December 2026

This sequence updates the [original roadmap](ROADMAP.md) with the [September landscape](competitive-landscape-2026-09.md), [December review](product-review-2026-12-17.md) and the decisions below.

## Release sequence

| When | Work | Acceptance |
| --- | --- | --- |
| Website and GitHub | Make the logo playable, show a real setlist, and lead with private email for suggestions. Publish the source under Apache 2.0. | Link to the web app, explain the reload limit and distinguish the upcoming store release. Keep the optional donation link out until its address is confirmed. |
| 1.7.0 | [Gig playback](../specs/2026-12-22-gig-playback-fixes-design.md), pasted set names, titles and meters, safe writes and restorable backups | Check phone calls, headset disconnections, recovery, background playback and stage flash behaviour. Review [store copy](../releases/1.7.0/release-notes.md) independently of web deployment. |
| 1.7.1 | [Share and copy a setlist](../specs/2026-12-22-share-setlist-text-design.md) | Round-trip the name, order, song titles, tempos and meters. Keep song notes private. |
| 1.7.1 | [Suggest an idea](../specs/2026-12-22-suggestions-design.md) | Use Help and about. Email comes first. An empty public GitHub form and a separate copy action are optional. |
| Hardware trial | [Hands-free controls](../specs/2026-12-22-hands-free-control-design.md) | Use a Pixel with a wired or USB-C headset and a Bluetooth headset, with permission. Preserve the existing install. Test 300 ms between presses and block song changes while locked. Start iOS with explicit opt-in for gigs. |
| 1.8.0 | [Tempo and meters](../specs/2026-12-22-meters-and-tempo-range-design.md) | Test both 20 and 300 BPM. Keep existing 6/8 timing and names. Test dotted quarters for 9/8 and 12/8 with musicians, label the pulse and offer eighths. |
| After three independent requests | [Song sections](../specs/2026-12-22-song-sections-design.md) | Rehearse open solos, a one-bar warning, restarting at the top and holding the last section. Keep Next for songs. |
| After five independent requests or three willing bands | [Band sync](../specs/2026-12-22-band-sync-design.md) | Measure real phones first. Explain title sharing before joining. Decide on manual addresses after venue trials and register the service name before public use. |

## Verification on 22 December

- An isolated Android 17 emulator build imported the three songs from the README with their original tempos and meters. With Background playback off, pressing Home during a gig kept the service in the foreground. Returning showed the current song still playing with its cue intact. Stop prepared the next song without starting it. Go now advanced to the third song. Ordinary practice stopped on Home.
- The production Kotlin/Wasm build loaded in Chrome, accepted the same example, displayed three songs and moved from Midnight Train to Blue in Green after Next and Stop.
- Saving a set and opening it immediately left Start visible. The first tap at 92 BPM started five Web Audio sources in 3.18 seconds. Stop left the next song silent at 66 BPM.
- After deleting the last set, Chrome reported the empty picker and Create button. The [web checks](../../CONTRIBUTING.md#web-checks) use a separate Compose version for the [dialog accessibility fix](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.13.0). The default Android, desktop and iOS simulator dependency lists stayed unchanged.
- The Android and iOS debug apps built without private Firebase settings. The configured iOS build included its local settings.
- Headsets, calls, pedals, long sets, physical devices and store acceptance remain open.

## Earlier observations before the fixes

Android 17 emulator (API 37), debug build with target SDK 37, 22 December 2026.

| Case | Result |
| --- | --- |
| Home pressed while playing, default settings | The click stops. `backgroundPlay` defaults to off, and Gig mode does not override it |
| Screen locked while playing | Keeps playing with a foreground service |
| Background playback on, then paused and resumed 13 seconds later from the system media controls | Plays again with a foreground service. No new muting entry from Android 17's background audio rules |
| Pause and play sent as media buttons | Nothing happens. The system reports "Media button session is null" while the click plays |

**Media buttons.** Android sends them to the last app it saw playing audio. During playback it listed our `SoundPool` player as `idle`, so the app was never chosen. This is not specific to one version. `SoundPool.play()` reports a start, but `PlaybackActivityMonitor` in the Android 14, 16 and main sources drops it with the note "SoundPool not ready for state reporting". Phone makers can change this code, so check a physical phone before choosing a fix.

**iOS.** There is no `MPRemoteCommandCenter` or Now Playing code, so headset buttons have nothing to call. The audio session also mixes with other apps, which is what lets people practise along to music. Remote control probably needs a non-mixing session, so consider that for Gig mode only.

## Store position

iTunes Search API, 22 December 2026. Its order is close to App Store search but not identical.

| Search | Country | Position |
| --- | --- | --- |
| metronome practice | US | 1 |
| metronome | US | 84 of 185 |
| metronome | Australia, Japan, Canada, South Korea, Turkey, France | 93, 103, 110, 124, 146, 161 |
| metronome | UK, Germany, Spain, Italy, Brazil | Not listed |
| metronome gig | US | 140 of 171 |
| metronome setlist | US | Not listed in 182 |

Ratings: 2 in the US averaging 3.0, 2 in Japan averaging 4.5, none in the other countries where the app was listed. Leading apps have 20,000 to 64,000 in the US.

## Setlist rivals

From their own pages. Blank means the page does not say.

| App | Price | Share setlists | Pedal | Notes | Sections |
| --- | --- | --- | --- | --- | --- |
| Clickset (web app) | Free | Backup and import | Yes | Yes | |
| GigClick (Apple) | About $1 | PDF, live click over Wi-Fi | | Yes | Yes |
| Band Metronome (Apple) | Free, Pro $2.99 | Yes | Yes | | Yes |
| Worship Metronome (Apple) | Free for 3 songs | Yes | Yes | | |
| Drummer's Metronome | Free, tips and Pro sync | | | | |
| Stage Metronome (Android) | | Yes, as a file | | | |
| Tempo | $2.99 on iOS | Yes, by email | Yes | | |

No page confirmed all of free, no ads, no account and no setlist cap on both iOS and Android. That is a gap in what was found, not proof that no such app exists. The line "the only free metronome that goes from practice to stage" is therefore unsupported and has been removed from the 1.7.0 notes.

## Limits

No physical phone, headset or pedal was used. Search found vendor pages and roundups but no forum threads by working drummers, so demand is inferred from what rivals build. Two Google Play listings and one review site could not be read.

## Sources

- [Android 17 background audio hardening](https://developer.android.com/about/versions/17/changes/bg-audio)
- [Android media button routing](https://developer.android.com/media/legacy/media-buttons)
- [Clickset](https://clickset.app/), [GigClick](https://apps.apple.com/lv/app/gigclick-metronome-setlist/id6816793607), [Band Metronome](https://apps.apple.com/us/app/-/id1471605311), [Worship Metronome](https://mwm.ai/apps/worship-metronome/6761557469), [Drummer's Metronome](https://apps.apple.com/app/id6758761501), [Stage Metronome FAQ](https://www.pgappstudio.com/2023/02/stage-metronome-faq.html), [Tempo](https://www.frozenape.com/tempo-metronome.html)
