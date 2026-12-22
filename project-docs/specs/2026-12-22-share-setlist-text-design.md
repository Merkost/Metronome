# Share Setlist as Text Design

Approved. The text format, paste preview and name handling are in 1.7.0. The outbound share and copy actions are planned for 1.7.1. The shared text contains the setlist name, order, titles, tempos and meters. Notes and personal playback settings stay private.

## Purpose

A musician who has built a set in Gig mode needs to give it to the band. This feature turns the set into plain text, hands it to the system share sheet, and lets a bandmate paste that text into the existing Paste songs sheet to get the same songs back. The text must read well in a chat for someone who does not have the app. There is no link, file, account or server.

## Outcomes

- A setlist can be shared from the setlist builder with one action on Android, iOS, macOS and the web.
- Pasting the unedited text into an empty setlist returns the same songs in the same order, with the same titles, tempos and meters.
- The setlist name survives the trip and never turns into a song.
- A set with a missing song is not shared until it is repaired.

## Chosen sequence

1. Format and parser, with round-trip tests.
2. Setlist name in the paste sheet.
3. Platform sharing on all four targets.
4. Builder action, messages and translations.

Shipping the reader first lets 1.7.0 accept text sent from 1.7.1.

## Starting point before 1.7.0

### Verified in code

- `parseSetlistText` in `gig/SetlistText.kt` reads one song per line. It strips one list marker, takes the last supported meter on the line, then a tempo at the end, or at the start when followed by "bpm".
- Only a title, tempo and meter are read. Text after the tempo is not ignored: `Midnight Train 92 capo 2` becomes a title with no tempo.
- `PastedSong.toDraft` in `screens/GigPasteSongs.kt` fills the rest: 4/4 when no meter is given, 100 BPM when no tempo is given, no subdivision, default accents, count-in on.
- A set holds at most 20 songs (`PracticeSet.MAX_STEPS`). Song titles and set names are limited to 80 characters, and song titles cannot be blank.
- Tempo runs from 40 to 220 BPM. Meters are 2/4, 3/4, 4/4, 5/4, 6/8 and 7/8.
- No platform opens a share sheet today. Android starts email, store and notification settings screens, and backups use file pickers or, on the web, the clipboard.
- `PlatformActions` has one implementation and one Koin binding per platform. The iOS app targets iPhone and iPad.
- The builder keeps unsaved edits in `PracticeSetsViewModel` memory, and opening it pauses playback.

### Assumed, not verified

These come from general platform knowledge and were not tried here: the Android and iOS share sheets offer their own copy action, UIKit raises an exception for an iPad activity sheet with no popover anchor, and chat apps keep plain text as sent. What needs a device check is listed under To confirm.

### Existing defects this work fixes

Both were found by reading the parser and running a scratch port of it, not the app.

- A title that starts with a bracket loses it: `(I Can't Get No) Satisfaction 136` becomes `I Can't Get No) Satisfaction`.
- A meter in brackets hides the tempo: `Blue in Green 66 (3/4)` becomes a title of `Blue in Green 66 ()` with no tempo.

## Text format

```text
Friday at the Anchor

1. Midnight Train - 92 BPM, 4/4
2. Blue in Green - 66 BPM, 3/4
3. Route 66 - 120 BPM, 4/4
```

- The first line is the setlist name, followed by one blank line. A blank name leaves out both lines.
- Each song is one line: number, period, space, title, space, hyphen, space, tempo, ` BPM, `, meter.
- Songs are always numbered from 1. Numbers give the band a running order, and they protect titles that start with a number of their own.
- The tempo and meter are always written, including 4/4. This keeps `3/4 Waltz` from being read as a meter.
- `BPM`, the digits and the punctuation are fixed ASCII and are never localized, because a phone in any language must read them back.
- Lines are joined with `\n`, with no trailing line break. The longest possible text is about 2,100 characters.
- In titles and the setlist name, every run of whitespace, line breaks and control characters becomes one space, and the ends are trimmed.
- List markers at the start of the setlist name are removed, so `1. Friday` is written as `Friday`. Song titles keep theirs.
- Nothing is shortened, because stored names already fit the 80-character limit.

### What is left out

- **Notes.** They are free text of up to 120 characters, may contain line breaks and numbers, and are often reminders to oneself. The current reader would turn them into songs.
- **Subdivision, count-in, accents, muted beats, step goals and stage options.** They describe how one player works with the click. A pasted song gets the defaults listed above.
- **App name, link or footer.** The text is the band's, and any extra line would need its own reading rule.

## Reading the text back

`parseSetlistText` changes in four ways. Every rule not listed here stays as it is.

- **Shared line.** After one list marker is stripped, a line that ends in exactly ` - <tempo> BPM, <meter>` is read literally: everything before that ending is the title. An en dash or em dash is accepted in place of the hyphen, in case an app replaces it. The 80-character limit still applies.
- **Limits of the shared line.** The rule applies only when the tempo is in range and the meter is supported. Otherwise the existing rules run: the value that could not be read stays visible in the title, and the preview marks the song as having no tempo. A value the app cannot play is never replaced quietly.
- **Setlist name.** The first non-blank line is the name when it has no list marker and the next non-blank line is numbered 1. The blank line between them is not required, since some apps drop it.
- **Brackets.** Leading brackets stay in the title. A meter enclosed in its own pair of brackets is removed together with them.

Writing and reading both live in `gig/SetlistText.kt`, so the format has one owner.

```kotlin
data class PastedSetlist(val name: String?, val songs: List<PastedSong>)

fun formatSetlistText(name: String, songs: List<PracticePreset>): String

fun parseSetlistText(text: String): PastedSetlist
```

### Round-trip guarantee

For unedited text pasted into an empty setlist, the number of songs, their order, titles, tempos and meters are identical. The one permitted change is collapsed whitespace in a title.

| Title | Example | Why it survives |
| --- | --- | --- |
| Ends in digits | `Route 66` | The real tempo always follows |
| Looks like a meter | `3/4 Waltz` | The real meter always follows, and the last one counts |
| Looks like a tempo | `100 BPM` | The shared-line rule reads the title literally |
| Starts with a number or bullet | `7. Interlude` | Only one marker is stripped, and it is ours |
| Starts or ends with punctuation | `(Don't Fear) The Reaper`, `What:` | The shared-line rule does not trim punctuation |
| Contains the format itself | `Song - 92 BPM, 4/4` | Only the last ending on the line is read |
| Contains line breaks or tabs | pasted or imported names | Collapsed to one space before sharing |
| Very long | 80 characters | Both sides use the same limit |
| Non-Latin | `Ночь`, `夜曲` | Copied unchanged |
| Blank | none | Cannot be saved as a song title |

The shared Kotlin tests cover 50 sets of 20 songs, including seeded random titles, every supported meter and both tempo limits.

Text that someone has edited is read on a best-effort basis by the existing rules. If numbering is lost on the way, titles such as `7. Interlude` lose their number and the setlist name arrives as a song. The preview shows it, and marks it when the name does not end in a number that reads as a tempo.

## Paste sheet

- When the text contains a setlist name and the builder's name field is blank, the preview shows `Setlist: <name>` above the song count. Add songs then fills the name as well.
- A name the musician has already typed is never replaced. The pasted name is then skipped and not shown. A name longer than 80 characters is cut to 80.
- The song limit, its message and the `No tempo` marking are unchanged.
- `PasteSongsContent` passes the name to `onAdd` together with the songs.

## Share action

### Placement

- The action sits in `GigSetlistBuilder`, below Paste songs and above Delete setlist. The two halves of the feature are then next to each other, and Edit in the setlist picker already leads there.
- It uses the same `TextButton` style as Paste songs. Android and iOS show `Share setlist` with `Lucide.Share2`. Desktop and web show `Copy setlist` with `Lucide.Copy`, because copying is what happens there.
- The setlist picker row is unchanged. It already holds Edit and Play, and a third button would crowd it at large text sizes.

### States

- **No songs:** the action is not shown.
- **Unsaved set or unsaved edits:** the text matches what the builder shows. Sharing does not save the set, change it, or clear the unsaved state. A set with no name yet can be shared, and its text starts at song 1.
- **Missing song:** nothing is shared, and the existing `Song %1$d is missing` message names the first one.
- **Saving in progress:** the action is disabled.
- **Set in an active session:** it cannot be opened in the builder today, so it cannot be shared until the session ends.

If the system closes the app while the musician is in a chat, unsaved edits are lost. That risk exists today whenever the app is in the background, and this version accepts it.

## Platform behavior

- **Android:** `ACTION_SEND` with type `text/plain`, wrapped in `Intent.createChooser`. The text goes in `EXTRA_TEXT`, and a non-blank name goes in `EXTRA_SUBJECT` and `EXTRA_TITLE`. Both intents need `FLAG_ACTIVITY_NEW_TASK`, because `AndroidPlatformActions` holds the application context.
- **iOS:** `UIActivityViewController` with the text as its only item, presented from the top view controller. The private `backupPresenter()` in `BackupFileActions.ios.kt` becomes a shared internal helper.
- **iPad:** the popover is anchored to the Share button. The builder passes the button's window bounds in dp, which become `sourceRect` in the presenter's view. Without bounds, the popover is centered with no arrow. An anchor is always set before presenting.
- **macOS:** the text goes to the system clipboard through AWT. The native macOS share menu would need a native bridge, which this feature does not justify.
- **Web:** the text goes to the clipboard through the existing `writeToClipboard` helper, made internal. The browser share API is not used, so every browser behaves the same way.

A copy is confirmed with a message. An opened share sheet is not, because the sheet and the chosen app give their own feedback, and Android does not report whether anything was sent. Any failure shows one message and leaves the builder as it was.

### Interface and Koin

`PlatformActions` already covers what the app asks of the system, so it gains two members. `Rect` is the Compose geometry type, in dp. No new interface or Koin binding is needed.

```kotlin
enum class ShareResult { SheetOpened, Copied, Failed }

fun hasShareSheet(): Boolean
suspend fun shareText(text: String, title: String, anchor: Rect?): ShareResult
```

`MainScreen` injects `PlatformActions`, builds the text, calls `shareText` and shows the result in its existing snackbar. `GigSetlistBuilder` receives `hasShareSheet` as a parameter and gains `onShare` in `SetlistBuilderActions`, so it still renders in tests without Koin.

## Strings

English text for `values/strings.xml`. The ten locale files follow, then `python3 tools/check-translations.py`.

| Name | Text |
| --- | --- |
| `gig_builder_share` | Share setlist |
| `gig_builder_copy` | Copy setlist |
| `gig_share_copied` | Setlist copied. Paste it into a message. |
| `gig_share_failed` | Couldn't share the setlist. Try again. |
| `gig_paste_name` | Setlist: %1$s |

## Accessibility

- The visible label is the accessible name, and the icon is decorative. The target is at least 48dp high, and the label wraps at large text sizes.
- The copied and failed messages must be announced without moving focus. After the share sheet closes, focus should return to the Share button.

## Tests

- **`SetlistTextTest`, format:** the exact text above, a blank name, a name with a list marker, and line breaks and tabs.
- **`SetlistTextTest`, round trip:** every row of the title table, 20 songs, every supported meter, 40 and 220 BPM, and a seeded random-title test.
- **`SetlistTextTest`, reading:** a name with and without the blank line, a list with no name, a list where every line is numbered 1, an unsupported meter, an out-of-range tempo, and both bracket defects. Existing cases keep their expected songs.
- **`GigSetlistBuilderTest`:** a shared set pasted into a new setlist and saved gives equal titles, tempos and meters. A blank name is filled, and a typed name is kept.
- **`GigStageRenderingTest`:** the action is absent without songs, disabled while saving, and labeled Share or Copy as configured. The paste preview shows the setlist name.
- **Desktop and builds:** `shareText` writes the exact text to an injected clipboard and returns `Failed` when it is unavailable. Android, the iOS simulator framework, desktop and Wasm all compile.

## To confirm

Only a real device or browser can answer these. The design assumes each one works.

- Messages, WhatsApp, Telegram, Gmail and Apple Notes keep the numbering and line breaks when the text is copied back.
- The iPad popover points at the button in full screen, in Split View and after rotation.
- Returning from the Android share sheet leaves the builder and its unsaved edits in place.
- Safari allows the clipboard write when it starts from a coroutine after the click.
- TalkBack and VoiceOver announce the messages, and focus returns to the button.
- Paste gives the same result on a physical Android phone, whose regular expression engine differs from the one used by JVM tests.

## Out of scope

- Links, QR codes, files, PDF, accounts, cloud sync and live sync between players, and opening shared text in the app directly from another app.
- Sharing from the stage, the running order or the Practice sets screen, and sharing several setlists at once. A second name pasted in the middle of a list is read as a song and marked.
- New meters, a wider tempo range and sections inside a song, which have their own specs. The format fits 20 to 300 BPM as it is. For 9/8 and 12/8 the line must also say what the tempo counts, so `2026-12-22-meters-and-tempo-range-design.md` adds an optional word, `dotted` or `eighths`, after the meter. The reader here does not know that word and shows such a song without a tempo, which is safe. A song with sections is shared as one line, with the tempo and meter of its first section.

## Size and documents

This is a small feature, estimated at about 200 lines of production Kotlin across 11 existing files, 5 strings in 11 string files, and tests. It adds no dependency, permission, stored field or Koin binding.

When it ships, update `CHANGELOG.md` and the 1.7.0 release notes, which currently say setlist sharing is not included. Also split the setlist sharing and pedal row in section 9 of `project-docs/strategy/ROADMAP.md`.

## Open questions

- **Release.** The roadmap waits for stage-use reviews before scheduling sharing, while `project-docs/strategy/2026-12-22-next-steps.md` recommends it now. Recommendation: go ahead, and hold 1.7.0 only for slices 1 and 2.
- **Notes.** Some bands may want the key or cue in the text. Recommendation: wait for requests. Adding notes later needs a new line type, which older versions would read as songs.
