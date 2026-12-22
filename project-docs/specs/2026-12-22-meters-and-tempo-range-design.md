# Compound Meters and Tempo Range Design

Data preservation is included in 1.7.0. The wider range and new meters are planned for 1.8.0.

## Purpose

A slow blues in 12/8, a jig in 9/8, a ballad at 38 BPM and a gypsy jazz tune at 230 BPM cannot be set in the app today. This design adds 9/8 and 12/8, lets compound meters be counted in eighths or dotted quarters, and widens the tempo from 40-220 to 20-300 BPM. Nothing a musician has already saved may change speed, lose its accents or disappear.

## Outcomes

- 9/8 and 12/8 work on the main screen, in presets, practice sets, the setlist builder, Paste songs and on the Gig stage.
- Wherever a tempo is shown for an /8 meter, the note it counts is named.
- Every existing 6/8 setup sounds the same after the update.
- Tap, slider, dial, typing, the trainer and paste all accept 20 to 300 BPM.
- An older version never plays a new meter at the wrong speed. It refuses the record.
- The app no longer erases saved records it cannot read.

## Chosen sequence

1. **Keep unreadable records.** Implemented for 1.7.0, including unknown presets, sets and their IDs.
2. **Tempo range**, with tap, names, slider, dial, pendulum, stage flash limit and audio checks.
3. **Meters and pulse** in the model, storage, main screen, builder and paste.
4. **Stage and Music Stand layouts**, captions, translations and device checks. Ships with slice 3.

The range goes first, because counting in dotted quarters needs slow numbers: 6/8 at 100 eighths is 33 dotted quarters. The range can ship without the meters. The meters should not ship without the range.

## Starting point in 1.6.0

- `TimeSignature` has 2/4, 3/4, 4/4, 5/4, 6/8 and 7/8. A beat is one entry in `defaultBeats`, so 6/8 and 7/8 count eighths.
- `MetronomeConstants.kt` holds 40, 220, the default of 80 and `TEMPO_STEPS = MAX_BPM - MIN_BPM - 1`. `Pendulum.kt:32-33` has its own 40 and 240.
- The main screen's tap reset is `maxOf(2_000L, 90_000L / MIN_BPM)`, 2,250 ms today (`MetronomeViewModel.kt:184`). The setlist builder has a separate fixed 2,000 ms (`GigSetlistBuilder.kt:128`).
- `MetronomeState.tempoName` ends in an `else` that returns Prestissimo, so any tempo under 40 would be called Prestissimo.
- `flashEnabledFor` in `BeatFlash.kt` limits the main screen's flash to three a second. The stage skips that check for accents (`GigStage.kt:589`).
- `MetronomeEngine` restarts the bar only when the number of beats changes.

## Meters and pulse

### Model

Each meter and pulse is its own `TimeSignature` entry. Both entries of a pair share a label, and every entry names the note it counts: quarter, eighth or dotted quarter.

| Stored name | Label | BPM counts | Beats | Default accents |
| --- | --- | --- | --- | --- |
| `SIX_EIGHT` (exists) | 6/8 | eighth | 6 | 1, 4 |
| `SIX_EIGHT_DOTTED` | 6/8 | dotted quarter | 2 | 1 |
| `NINE_EIGHT` | 9/8 | eighth | 9 | 1, 4, 7 |
| `NINE_EIGHT_DOTTED` | 9/8 | dotted quarter | 3 | 1 |
| `TWELVE_EIGHT` | 12/8 | eighth | 12 | 1, 4, 7, 10 |
| `TWELVE_EIGHT_DOTTED` | 12/8 | dotted quarter | 4 | 1 |

- `SIX_EIGHT`, `SEVEN_EIGHT`, `NINE_EIGHT` and `TWELVE_EIGHT` always count eighths. Only a `_DOTTED` name counts dotted quarters.
- 6/8 defaults to eighths, and 9/8 and 12/8 to dotted quarters. Roadmap decision D7 suggests eighths for all, to protect saved setups. No saved setup uses 9/8 or 12/8. That players call a 12/8 blues in dotted quarters is an assumption, listed under To confirm.
- Dotted entries have 2, 3 or 4 beats. Interval, tap, haptics, pendulum, count-in, bar goals and the trainer work on them unchanged.
- An extra pulse field on the preset record was rejected. `PracticePresetCodec` ignores fields after the twelfth, so released versions would read a dotted 6/8 at 60 as eighths at 60, three times too slow, with no warning.
- Nothing stores a `TimeSignature` ordinal. `RhythmSheet.kt:118-120` and `GigSetlistBuilder.kt:430` index the picker by ordinal and must use a list of distinct labels instead.

### Existing 6/8 behaviour retained

- Stored `SIX_EIGHT` presets, sets, sessions and the last-used setup keep their tempo, clicks and accents. Choosing 6/8 gives eighths until the musician picks dotted quarters.
- Two labels change without changing the sound: the readout names the eighth, and subdivisions are named from the counted note. The release notes must say both.

### Choosing the pulse

- The meter grid shows eight labels with `maxColumns = 4`, because `ControlGrid` only uses column counts that divide the number of labels.
- A choice titled "BPM counts" with "Eighths" and "Dotted quarters" appears under the grid for 6/8, 9/8 and 12/8, in the Rhythm sheet and the song editor.
- Choosing a meter never changes the BPM. 4/4 at 92 becomes 12/8 at 92 dotted quarters.
- Choosing a pulse converts the BPM so the music keeps its speed: divide by 3 going to dotted, multiply by 3 going to eighths, round, then limit to 20-300. Switching back before any other tempo change restores the original number. If the limit changed the speed, a short message gives the new BPM.
- Meter, pulse, beats, subdivision and BPM change in one state update, so no beat plays with a mixture.
- Changing pulse stops a running tempo trainer with the existing notice, because its targets are in the old unit.
- The last pulse chosen for each meter is remembered in three new preferences, such as `METER_PULSE_SIX_EIGHT`. Loading a preset or running a session does not change them. A missing or unknown value means the default. The song editor always starts from the default.

### Showing the pulse

- The unit is always words, never note symbols. The web build's font lacks glyphs outside its own table.
- The caption under the tempo reads "BPM · eighth" or "BPM · dotted quarter". 2/4 to 5/4 keep "BPM". 7/8 shows the eighth but has no choice.
- One helper builds the meter caption, "12/8 · dotted quarter". It replaces each use of `timeSignature.label` beside a tempo: preset and set rows, stage, running order, Up next, Music Stand, Android notification and Live Activity. The Live Activity takes a plain string, so its schema does not change.
- If a line is too narrow, the subdivision is dropped first. The meter and unit are never cut off. Screen readers hear the same words.

### Accents and grouping

- Default accents are in the table above. The eighth pulse follows 6/8 today, and the dotted pulse follows 3/4 and 4/4. Other beats are LOW.
- Groupings offered in `BeatGrouping.kt`: 9/8 has 3+3+3 and 2+2+2+3, 12/8 has 3+3+3+3 and 3+3+2+2+2. Dotted entries offer none.
- Accent patterns are remembered for each entry, so the two pulses of a meter keep separate patterns.

### Subdivisions

| Clicks per beat | Quarter count | Eighth count | Dotted-quarter count |
| --- | --- | --- | --- |
| 1 (`QUARTER`) | Quarter | Eighth | Dotted quarter |
| 2 (`EIGHTH`) | Eighths | 16ths | Not offered |
| 3 (`TRIPLET`) | Triplets | 16th triplets | Eighths |
| 4 (`SIXTEENTH`) | 16ths | 32nds | Not offered |

- Entering a dotted meter selects Eighths. Without them, 12/8 would sound the same as 4/4. The musician can then switch them off.
- Leaving a dotted meter restores the previous subdivision if it was not changed meanwhile. That memory is not saved.
- Six or two clicks per dotted quarter are out of scope. A stored dotted record with such a value is treated as unreadable, because a later version may give it a meaning.
- `PastedSong.toDraft` uses Eighths for dotted meters. `Slow Blues 60 12/8` then sounds like 12/8.

### Changing meter while playing

- A change in the number of beats restarts the bar, as today. With an equal number, such as 4/4 to dotted 12/8, the current beat and the timeline carry on. The engine already does this, so it needs a test, not a change.
- Count-in stays one full bar of the counted note: 4 clicks in dotted 12/8, 12 in eighth-count 12/8.

## Beat layouts

- **Main screen:** `beatRowSizes` fills rows with whole groups of three. Nine beats use one row, or 6 + 3. Twelve use one row, or 6 + 6. Rows narrower than six fall back to groups of three, and below three to the current split. Today's even split gives nine beats 5 + 4, which breaks a group.
- **Group gap:** free width adds up to 8 dp between groups in 9/8 and 12/8 only. Other meters keep their spacing.
- **Small phones, compact and landscape:** a row holds six 48 dp targets at 320 dp, and seven in the controls column of a 640 dp wide window. Both meters take two rows there, no taller than 7/8 at 320 dp today.
- **Large text:** the dots do not scale with text, and the narrow layout scrolls as it does now.
- **Gig stage and Music Stand:** always one row. For 9 and 12 beats, use 2 dp inside a group and 8 dp between groups. At 320 dp a twelfth is about 17 dp wide.
- **Numbers style:** when any number does not fit its cell at the current text size, show only the group starts (1, 4, 7, 10). If those do not fit either, show bars.
- **Dotted pulse:** two, three or four large beats everywhere. Eighths are heard but not drawn.

## Tempo range

### Limits, names and shortcuts

- `MIN_BPM` becomes 20 and `MAX_BPM` 300. The default stays 80. `TEMPO_STEPS` becomes 279 by itself.
- Names: Grave 20-39, Largo 40-65, Adagio 66-75, Andante 76-107, Moderato 108-119, Allegro 120-167, Presto 168-200, Prestissimo 201-300. No existing tempo changes its name. The name follows the number shown, whichever note it counts, as 6/8 does now.
- Quick tempos in `TempoSheet.kt` gain 30 and 240, giving eight in four columns.
- Halving rounds the same way in `ExactTempoSheet.kt` as in the view model. Today 75 halves to 37 in one and 38 in the other.
- The sound preview treats tempos under 40 as 40. At 20 BPM its four clicks would take 12 seconds.

### Tap tempo

One calculator in `TempoMath.kt` serves the main screen and the song editor, using the monotonic clock.

- With no interval recorded yet, a gap over 4,500 ms starts again. The slowest beat is 3,000 ms.
- With intervals recorded, a gap over twice their median starts again, but never sooner than 2,250 ms or later than 4,500 ms. A player who taps 120, waits three seconds and taps 90 is not averaged with the old tempo.
- If the only recorded interval is over 2,250 ms and the next is less than half of it, the first is discarded as a pause.
- The tempo still changes after three taps, uses up to eight intervals and takes the median.

### Slider, dial and pendulum

- The slider stays linear and rounds to whole BPM. A curved scale would move familiar tempos and make one step mean different things along the track.
- Each BPM gets about 1 dp on a 320 dp phone, down from about 1.6 dp. To make up for it, the main minus and plus buttons gain the hold-to-repeat that `ValueStepper.kt` already has. A single tap still changes 1 BPM.
- The dial keeps its 240 degree sweep and its haptic tick every 5 BPM. It draws a tick every 5 BPM, a longer one every 20 and a number every 40, from 20 to 300. `TempoControl.kt:412` and `:435` must share one tick constant.
- `Pendulum.kt` uses the shared limits. The weight keeps its travel, 0.72 at 20 BPM and 0.38 at 300. At today's tempos it shifts by at most 0.06 of the rod. Reduced motion still stops the swing.

## Fast playback

The shortest gap is 60,000 / 300 / 4 = 50 ms, or 20 clicks a second. Dotted quarters at 300 with eighths are 66.7 ms apart. The beat itself is never shorter than 200 ms.

- **Android:** four streams cover 200 ms. Raise the limit to 8, as roadmap decision D6 says, with one constant for `setMaxStreams` and the `streams.size > 4` check in `MetronomePlayerAndroid.kt`.
- **iOS:** each click interrupts the one before on a single player node. In the bundled files the loud part of the longest sample, Wood, ends after about 44 ms, so only quiet tails should be cut. No change unless a device check hears clicks or missing accents.
- **Desktop and web:** the desktop mixer allows 64 voices and needs no change. On the web, clicks overlap freely but each starts when a timer fires, so measure the spacing before promising sixteenths at 300 BPM.
- **Haptics:** they fire on beats, never on subdivisions, so at most five a second. Android pulses last 40 ms and 20 ms. No change unless a device check shows they blur.
- **Slow end:** the longest silence is 3 s. The keep-alive then fires every 1.5 s, inside Android's 2 s warm window. No change, one test.

### Flashing

- No flashing area may exceed three flashes in any second, the limit in WCAG 2.3.1.
- The main screen rule already holds at 300 BPM. Two-beat meters flash on beat one 2.5 times a second.
- The stage gets a shared rule in `BeatFlash.kt` that takes the beats, BPM and flash setting. It keeps the chosen set of beats only if no one-second window across repeated bars holds more than three flashes. Otherwise it keeps the accents, then beat one. A beat outside the chosen set never flashes. Reduced motion still removes the flash completely.
- This fixes a fault that exists today: every beat accented at 220 BPM gives 3.7 stage flashes a second.

## Compatibility

### What released versions do with new data

The table describes 1.6.0 before the preservation fix. In 1.7.0, writes keep unreadable preset and set records and reserve their IDs. Export leaves out entries that cannot be restored and reports the count.

| Data | Unknown meter name | Tempo outside 40-220 |
| --- | --- | --- |
| Preset record | Dropped, no crash | Dropped, no crash |
| Stored presets after any later write | Erased for good | Erased for good |
| Backup import | Whole file refused, nothing changed | Whole file refused, nothing changed |
| Set using a dropped preset | Kept, but cannot start | Kept, but cannot start |
| Saved session | Not recovered | Not recovered |
| Last-used setup | 4/4 | 80 BPM |

- Drops happen in `PracticePresetCodec.kt:34-65`: `TimeSignature.valueOf` throws inside `runCatching`, and an out-of-range tempo fails `validationError` (`PracticePreset.kt:66`).
- Erasing happens in `DataStorePracticePresetRepository.kt:148-164`, where `mutate` writes back only what it could read. Marking a preset as used is enough. The backup refusal is the record count check at `PracticeBackup.kt:71`.
- Last-used defaults are at `AppDatastoreImpl.kt:273-274`. Released versions cannot be fixed. The release notes must say that backups with new meters or tempos need 1.8.0.

### Rules for the new version

- **Preset codec:** the record stays `v1` with 12 fields. An unknown meter, subdivision or beat, or a tempo outside 20-300, makes the record unreadable. It is never clamped or given a default.
- **Unreadable presets:** `mutate`, `migrateLegacy` and backup import write the raw line back unchanged. The app does not list it or count it toward the 200 limit. Its id counts as taken when new ids are made. It appears by itself once a version can read it.
- **Backup import:** the header stays `v1` and import stays all or nothing. If a record is refused only for an unknown name or tempo, the message says the backup comes from a newer version. Other faults keep the present messages.
- **Backup export:** writes only what the same version can import. Unreadable presets and the sets that use them are left out, and the confirmation says how many.
- **Set and session codecs:** unchanged. Sets store preset ids only, and one whose preset is unreadable shows the existing "Preset unavailable" state. A session with an unreadable step is not recovered.
- **Last-used setup:** an out-of-range tempo is limited to 20 or 300 instead of becoming 80, because it is a control position and not a saved piece of work. An unknown meter still becomes 4/4.
- **Trainer, `SavedTempo` and `GigSettings`:** unchanged. The first two already limit the tempo, and the third stores neither value.
- **Paste songs:** lookup by label returns the default pulse. The words `dotted` or `eighths` straight after a compound meter choose the other one: `Morning 50 6/8 dotted`. Text shared from the app must include the word whenever the pulse is not the default.

## Related specs

- `2026-12-22-share-setlist-text-design.md` defines the shared line. This spec adds the optional word above to it. A reader without the word marks such a song as having no tempo, which is safe.
- `2026-12-22-song-sections-design.md` asks what 9/8 and 12/8 count. Each section stores the `TimeSignature` name, which includes the pulse. Its bar-line change must also cover meters with equal beat counts.
- `2026-12-22-band-sync-design.md` shares the tempo and meter. It must send the stored name, not the label, because a label and BPM alone could be three times wrong. A follower that does not know the name must say so and stay silent.

## Tests

- **`MetronomeTimingTest`, `SubdivisionTimingTest`:** every BPM from 20 to 300, the 50 ms and 3 s gaps, and the keep-alive at 20 BPM.
- **`TempoNameTest`, `TempoMathTest`:** both edges of every name, where the assertion that 39 is Prestissimo changes. Then 20 and 300 by tap, a pause then a new tempo, a stray first tap, and equal results from both screens.
- **`TempoDialScaleTest`, `TempoAdjustmentTest`, `InstrumentRenderingTest`, `ExactTempoRenderingTest`:** all 281 values, 279 steps, tick and label positions, hold-to-repeat.
- **`BeatGroupingTest`:** 9 and 12 beats at capacities 1 to 12. No row splits a group at capacity three or more, and existing meters give the same rows as before.
- **`MetronomePulseIntegrationTest`:** dotted 12/8 plays 4 pulses with 3 clicks each at the shown BPM. 4/4 to dotted 12/8 keeps its place.
- **View model:** pulse conversion, restoring the number, both limits, trainer stop, subdivision memory, remembered pulse.
- **Preset and backup codecs:** real records from 1.6.0 and 1.7.0 decode unchanged. Unknown names, 19 BPM and 301 BPM survive create, edit, mark used, reorder, migration and import byte for byte. Export always imports.
- **`SetlistTextTest`:** `Slow Blues 60 12/8`, `Ballad 38`, `Minor Swing 230`, both pulse words and values just outside the range. The test that keeps "Rise 20" in the title moves to 19.
- **Flash rule:** no second holds more than three flashes, for every meter, every accent pattern and every BPM.
- **Rendering:** main screen, stage in both styles, Music Stand and Rhythm sheet with 9 and 12 beats at 320 × 568, 360 × 720, 740 × 360 and 1024 × 720, at 200% text and right to left.

## Out of scope

- Free numerators and denominators, 3/8, 15/8 and other meters. The roadmap's general meter sheet (R3-02) stays a later step.
- Mixed pulses such as 7/8 counted in three, sixteenths inside a dotted quarter, duplets, swing and polyrhythms.
- Decimal BPM, tempos beyond 20-300, a new audio engine and trimmed samples.

## Size and documents

- Slice 1 is small, slice 2 small to medium, slice 3 medium to large and slice 4 medium. The roadmap gives 1.5 developer-days for the range (R3-01) and 5 for a wider meter feature (R3-02). Slice 1 and the stage flash fix are extra and have no estimate.
- About 14 new strings go in `values/strings.xml` and ten locale files, then `python3 tools/check-translations.py`. `gig_paste_hint` mentions 12/8, and `docs/index.html:281` drops "40-220 BPM" with the release.

## Assumptions

- Sample lengths were measured from the bundled files with Apple's decoder, and Android may decode the MP3 files differently. Widths were calculated from the layout code. Nothing was drawn or run.
- Pasted titles that end in 20 to 39, such as "Catch 22", now read as tempos. The preview shows this before anything is added.

## To confirm

- **Audio, on devices:** 60 seconds of 300 BPM sixteenths drops no click on a mid-range Android phone and an older iPhone, with Wood, Click and Studio, screen on and locked. On iOS, no click is heard where one sound cuts another.
- **Web, in Chrome and Safari:** clicks keep their 50 ms spacing.
- **Feel, on devices:** haptics at 240 to 300 BPM feel like separate beats, and the first beat after 3 s of silence is not late over Bluetooth.
- **Sight, on devices:** twelve beats read from a music stand at arm's length, and the pendulum can be followed at 300 BPM.
- **Musicians, pulse:** dotted quarter is the right default for 9/8 and 12/8, and "BPM counts: dotted quarters" is understood without help.
- **Musicians, accents:** pulse 3 of dotted 12/8 needs no accent, and 2+2+2+3 and 3+3+2+2+2 are the useful extra groupings.

## Decisions

- Keep the existing eighth-note default and tempo names for 6/8 on both new and upgraded installs.
- Test dotted quarters as the default for 9/8 and 12/8 with musicians. Give the pulse an explicit label and offer an eighth-note option.
- Verify the 20 and 300 BPM boundaries for all entry points before adding the new meters.
