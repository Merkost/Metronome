# Song Sections Design

Deferred on 22 December 2026 until three independent requests and the wider tempo and meter range.

## Purpose

A song in Gig mode has one tempo and one meter today. Some songs change: a slow intro, a bridge in 6/8, a half-time ending. This design lets one song hold sections, each with its own tempo, meter, subdivision and length in bars, and moves the click through them on stage without a touch.

It is a small first version. One-tempo songs stay as quick to add and as plain to read as they are now.

## Trigger

`project-docs/strategy/ROADMAP.md` section 9 parks "Program mode" until reviews ask for changes within a song.

- Build this when three separate people ask for a tempo or meter change inside a song, by review or email, after 1.7.0 is out. Three is a judgement, chosen because the app has very few ratings so far.
- Build it after 9/8, 12/8 and the wider tempo range, because those change what a section can hold.
- Rivals offering sections is not a trigger. At least four do: GigClick, Band Metronome, Metronome Beats Pro and PolyNome, according to the strategy documents.

## Outcomes

- The click changes tempo and meter on the bar line, with no lost click, no doubled click and no extra count-in.
- A player can read the current section, the bars left and the coming change from a music stand.
- Next, Previous, Stop and Go now keep their present meaning for songs.
- A one-tempo song gains one button in the builder and nothing on the stage.
- Existing sets, saved sessions and backups open unchanged.

## Decisions at a glance

| Question | Choice | Why |
| --- | --- | --- |
| Data model | Optional list of sections on the song's step | Everything that counts songs keeps working |
| Section length | Bars, or "Until I tap" | A solo of unknown length needs an open section |
| After the last section | Hold it until Stop or a song change | A wrong bar count must never silence the click |
| Stop, then Start | Back to the top of the song | Same as a one-tempo song today |
| Count-in | Only when playback starts | The engine already works this way |
| Paste and share text | Songs only, no sections | The current reader would turn section lines into songs |
| Practice Sets | Sections play there too, edited only in the setlist builder | One playback path |

## Chosen sequence and size

| Slice | Size | Main files |
| --- | --- | --- |
| 1. Engine groundwork | Small | `BeatTimeline.kt`, `MetronomeEngine.kt` |
| 2. Model, storage and backup | Small | `PracticeSet.kt`, `PracticeSession.kt`, both codecs, `PracticeBackup.kt` |
| 3. Section progress and the bar-line change | Medium | `PracticeSessionController.kt`, `MetronomeViewModel.kt` |
| 4. Stage, running order, session strips | Large | `GigStage.kt`, `GigRunningOrder.kt`, `GigSessionStrip.kt`, `PracticeSetComponents.kt` |
| 5. Builder, strings, release checks | Medium | `GigSetlistBuilder.kt`, `PracticeSetsViewModel.kt`, eleven string files |

Slice 1 fixes existing behaviour and can ship alone. The stop reason that separates an interruption from Stop comes from `2026-12-22-gig-playback-fixes-design.md`, which ships earlier. Slices 2 to 5 ship together, so no release stores sections it cannot show. If time runs short, cut "Until I tap" first: the model already allows it, so it can follow without a storage change.

## Existing behaviour, verified in code

- A song is a `PracticeSetStep`: a reference to a `PracticePreset` (title, tempo, meter, subdivision, accents, count-in) plus a note. `saveSong` in `PracticeSetsViewModel.kt` reuses or updates presets that match.
- `MetronomeEngine` calls `onBarCompleted` at the deadline of the next bar's first beat, before that click plays, and then reads the metronome state. A change made in that call already applies to beat one.
- A tempo change does not move the timeline. The next deadline is the old one plus the old interval.
- A meter change with a different number of beats restarts the beat loop. No count-in plays, but `BeatTimeline.resumeAfterRestart` moves the anchor to the current instant, so the grid slips by the time the restart took.
- `automaticStepsChangeMeterOnTheFirstDownbeatAndPauseAtTheLastGoal` in `MetronomePulseIntegrationTest.kt` proves that such a change yields exactly one click on the bar line. It uses a virtual clock, so it cannot show the slip.
- While playing, Next and Previous only cue a song. While stopped they change it at once. On the last song, Next becomes End set.
- `PracticeSessionController.pause` lands on the cued song whatever caused the pause. After a short interruption, such as a call, the click can then resume by itself in the cued song.
- BPM counts the beats of the meter. In 6/8 and 7/8 each beat is an eighth note.
- `PracticeSetCodec` and `PracticeSessionCodec` ignore unknown trailing fields and drop them on the next write.

## Data model

```kotlin
data class SectionRhythm(
    val bpm: Int,
    val timeSignature: TimeSignature,
    val subdivision: Subdivision,
)

data class SongSection(
    val name: String,
    val bars: Int?,
    val rhythm: SectionRhythm?,
)
```

- `PracticeSetStep` and `ResolvedPracticeStep` gain `sections: List<SongSection> = emptyList()`. An empty list is a one-tempo song.
- `bars = null` means "Until I tap". The last section always holds, so a length stored on it, for example after reordering, is kept but not used.
- The first section has `rhythm = null` and uses the song's preset. Every later section has its own rhythm. The song's tempo is therefore stored once, and editing the preset cannot leave the first section out of date.
- A later section in the song's own meter uses the preset's accent pattern. In any other meter it uses that meter's default accents.

Rejected alternatives:

- **Steps grouped into a song.** Each section would use one of the 20 steps and one of the 200 presets. The song count, setlist track, Next, cueing and running order would all have to learn about groups, and an older version would show every section as a separate song.
- **Sections on the preset.** Presets are also applied outside a session, where nothing moves through sections. Preset matching in `saveSong` and `PracticeStarterRepository` would also have to compare them. The cost of the chosen model is that a song in two setlists has its sections entered twice.

### Limits

- 2 to 12 sections per song. Removing sections until one is left makes a one-tempo song again.
- Section name up to 24 characters. A blank name shows as "Section 2", by position.
- Length from 1 to 999 bars, reusing `PracticeSet.MAX_BARS`.
- Tempo within `MIN_BPM..MAX_BPM` and any `TimeSignature` the app offers.
- With today's 220 BPM limit, a song in 4/4 above 110 BPM cannot move to 6/8 or 7/8 with the eighth note held constant. A limit of 300 raises that to 150.

## Storage, old data and backups

- The set record gains an eleventh field, one entry per step in step order, the way notes are stored in the tenth. Each entry is escaped as a whole.
- Before escaping, an entry reads `Intro:8:::,Verse:16:92:FOUR_FOUR:QUARTER,Bridge::76:SIX_EIGHT:QUARTER`: name, bars, tempo, meter and subdivision. Empty bars mean "Until I tap". Empty rhythm means the song's own.
- The session record gains the same list as its eighteenth field, so a running gig keeps its sections if the set changes.
- A missing field, or one whose entry count differs from the step count, means no sections.
- If one section cannot be read, that song loads without sections and the rest of the set is untouched.
- Backups carry sections inside the set record, and the header stays `Metronome backup v1`. Import is stricter than loading: an unreadable section rejects the file with the existing invalid-setup message, because imports never restore partial records.
- Version 1.7.0 and earlier read these sets and backups without an error and play each song at its own tempo and meter. Their next write to the set collection, including starting any set, erases the sections. The release notes must say so.
- Deleting a setlist deletes its sections, as it does notes. `gig_builder_delete_body` says only that songs stay in presets, so it needs a second sentence.

## What happens at a section boundary

- A section of N bars plays N complete bars. The change is made at the deadline of the next beat one, before that click.
- That click already has the new meter and accent. The interval after it uses the new tempo.
- The timeline does not re-anchor, whether or not the beat count changes. `resumeAfterRestart` keeps a deadline that has passed but not been played when it is less than one beat late. A longer stall re-anchors as today.
- No count-in, pause, extra click or special sound marks the change.
- Beat one follows the section's own accent pattern. Phrase accents count from the section's first bar.
- Bars are counted from the engine's completed bars. Muted beats still count and the count-in does not.
- The section change uses its own commit path. It does not mark the preset as used, change the count-in setting or replace the active preset.

Phrase accents need a fix first. With a phrase length set, `phraseBeat` uses a bar number that keeps running when a new song has the same beat count, so after Go now that song's beat one can lose its accent. The engine should count phrases from the bar where the current song or section began.

At each bar line, the first rule that applies wins:

1. A requested song change: Go now or restart.
2. A preset picked by hand during the song.
3. Automatic advance when a step goal is reached, in Practice Sets.
4. A section the player asked for.
5. A section that has played all its bars.

## Controls inside a multi-section song

- **Next and Previous** cue songs, never sections. Sections keep moving while a song is cued, and the cue survives section changes.
- **Go now** changes song on the next bar line from any section. A song always opens at its first section.
- **Stop** ends the song and returns it to its first section, or lands on the cued song as today. The stopped stage always shows what Start will play.
- **Start** plays from bar one of the section shown, with the count-in the settings ask for, at that section's tempo and meter.
- **An interruption** (a call, unplugged headphones, an audio failure) keeps the song and section and drops any cue. In a gig the click never resumes by itself. In an ordinary Practice Set it can resume within 30 seconds, and the section then starts again at bar one. This uses `StopReason` from the gig playback fixes.
- **Picking a section** in the running order applies at once while stopped and on the next bar line while playing. Picking the current section restarts it, and picking the first restarts the song. During the count-in, the change lands after bar one, because the engine reports no bar line before it.
- **Until I tap** shows a "Go to Bridge" button on the stage. The change lands on the next bar line.
- **A tempo or meter change made by hand** lasts until the next section or song, then the stored values return.
- **After a restart of the app** the song opens at its first section. Section progress is not saved, so there are no extra writes.

## Stage

The song title and tempo keep their sizes and places. Sections use the slot that holds Up next, which already works in both orientations.

- A new `StageSection` band has two halves. The first shows the current section and the bars left: "Verse" and "5 bars left". The second shows what follows: "Then Bridge" and "76 · 6/8".
- In the last section the first half reads "Outro" and "Until you stop", and the second half shows the next song as Up next does today.
- In an "Until I tap" section the second half is the "Go to Bridge" button. After a tap it reads "Changing on the next bar", an existing string.
- A tonal fill behind the band shows progress and moves once per bar. The tempo number changes on the bar line with no animation.
- For the last bar, the band changes to the cue colour and the second half reads "Next bar: Bridge". If a bar lasts under two seconds, this starts two bars before the change and reads "In 2 bars: Bridge" first.
- No text in the band is larger than `titleLarge`, the size Up next uses for a song title.
- While a song is cued, the band becomes one line above the cue card and keeps the "Go to" button if there is one.
- Hiding Up next hides only the next song. The band stays.
- In landscape the band sits in the column that holds Up next now.
- At a font scale of 1.4 or more, the halves stack, the section name uses `WholeWordAutoSize`, and the tempo card stays at least 160 dp high.
- The screen lock blocks the running order as it does now. The "Go to" button stays active, because otherwise a locked stage could never leave that section.
- The running order lists the current song's sections under its title with tempo, meter and length. Other songs show "3 sections" in their detail line.
- `GigSessionStrip` adds the section name and bars left under the song title.

## Builder

- A one-tempo song keeps the present form. The only addition is an "Add sections" text button below the note.
- That button turns the values on screen into Section 1 with 8 bars and copies them into Section 2. Every new section copies the one before it.
- With sections, a list replaces the song's tempo, meter and subdivision controls. Title, count-in and note stay on the song.
- Each row shows name, tempo, meter and length, with the move buttons songs already use. A tap opens the section with a name field, the same tempo, tap, meter and subdivision controls, and its length.
- Length is a choice between Bars, with a stepper, and "Until I tap". The last section shows "Plays until you stop" instead.
- The form keeps a plain list. On Done, the first section's values become the song's preset values.
- The setlist shows "92 BPM · 4/4 · 3 sections" for such a song.

## Practice Sets outside Gig mode

- A set practised normally moves through its sections by the same rules. Pause keeps the current section, and Resume starts it again at bar one.
- Restart step returns to the first section. Step goals count the whole song, and automatic advance still depends only on the goal.
- `sessionCaption` shows the section and bars left, which covers the session strip and `MusicStand.kt`.
- The set editor shows "3 sections" on the step and does not edit them.

## Paste and share text

- `parseSetlistText` turns any line with words into a song. "Verse 8 bars 92" would become a song called "Verse 8 bars", and installed versions would keep doing that.
- Shared text therefore carries the title and the song's own tempo and meter. The share sheet says that sections are left out and that a backup keeps them.

## Accessibility

- The band is one element: "Verse, section 2 of 4, 5 bars left. Then Bridge, 76 BPM, 6/8". The "Go to" button is separate and at least 48 dp high.
- A screen reader announces the coming change once, politely. It does not announce every bar.
- The coming change is shown in words as well as colour. No flash is added.
- With reduced motion, the progress fill and colour change without animation.
- Page Up, Page Down and Space keep their present actions.
- Right-to-left layouts mirror the halves but not the tempo and meter text.
- New copy goes into `values/strings.xml` and all ten locale files. Section names are user text and are not translated.

## Tests

- `PracticeSetCodecTest`, `PracticeSessionPersistenceTest`: round trip with separators in names, records without the field, mismatched counts, one unreadable section, every limit.
- `PracticeBackupTest`: round trip, rejection of an unreadable section, and a library at every limit staying under `MaximumBackupCharacters`.
- `BeatTimelineTest`: a restart at an unplayed deadline a few milliseconds late keeps the deadline, and one a full beat late re-anchors.
- `MetronomePulseIntegrationTest`: exact click times and accents across a tempo change, a meter change and both together, with subdivisions and phrase accents on, and no count-in at any boundary.
- `PracticeSessionControllerTest`: bar counts, the bar-line order above, open and last sections, manual edits, step goals with sections.
- `GigCueTest`: a cue across a section change, Go now mid-section, Stop returning to the top, an interruption keeping the section, recovery.
- `GigSetlistBuilderTest`: adding, copying, reordering into first place, removing down to one, and no change for a one-tempo song.
- `GigStageRenderingTest`: timed, last-bar, open, last, cued and locked states at 320 × 568, 360 × 720, 740 × 360 and 1024 × 720, at 200% text and right to left. The existing one-tempo cases must pass unchanged.
- Release gates: `:shared:testDebugUnitTest`, `:androidApp:assembleDebug`, `:shared:linkDebugFrameworkIosSimulatorArm64`, `tools/check-translations.py`, and a recorded click across a meter change on one physical phone per platform.

## Out of scope

- Gradual tempo changes, repeats, jumps such as D.S. al Coda, and section templates.
- Per-section notes, sounds, volume, accents, count-in or length in seconds.
- Ending the click automatically after the last section.
- A "stay in this section" control, and pedal or headset actions for sections.

## Assumptions

- The restart slip at a meter change is a few milliseconds. This comes from reading the code, not from a measurement.
- Twelve sections and 24 characters are enough for most songs.
- The band fits beside a readable tempo at every tested size. No layout has been drawn or rendered.

## Answered by other specs

- **What 9/8 and 12/8 count.** Each section stores the `TimeSignature` name, which includes the pulse (`2026-12-22-meters-and-tempo-range-design.md`).
- **Live sync.** A section change is sent like any other timed change of tempo, meter and accents, at least 600 ms ahead (`2026-12-22-band-sync-design.md`). Followers do not need the section names to stay in time.

## Remote controls

Keep Next and Previous for songs. Leave remote section jumps unassigned until rehearsals establish a distinct, reliable gesture.

## To confirm

Only a rehearsal or a gig can answer these:

- Do bands play fixed lengths closely enough for bar counts, or does an extended chorus make "stay in this section" essential?
- Is one bar of warning enough, and can the band be read from a music stand at arm's length?
- After a false start, do players want the top of the song or the section they stopped in?
- Is holding the last section right, or does a click that runs past the final note bother the band?
- Does an active "Go to" button on a locked screen get pressed by accident?
