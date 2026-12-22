# 1.7.0 — Gig mode

Prepared for a separate store release. Set the version and build numbers at submission time.

Play a whole setlist on stage. Gig mode shows the tempo, song title, a note and a preview of what comes next. This is the app's first feature aimed squarely at playing live.

## What's changed

- **Gig mode.** Start any practice set on the stage from its menu in Practice sets, or pick one from the new Gig mode card in the Practice hub. Each step is a song. The stage shows the setlist progress, the song title, a huge tempo, the meter and subdivision, and an Up next card with the name and tempo of the following song.
- **Build a setlist song by song.** Create a setlist in Gig mode and add each song with a title, a tempo (stepped, typed or tapped), meter, subdivision, count-in and note. Songs can be reordered, edited and removed, and the pencil in the picker reopens a setlist. Paste songs takes a list with one song per line and its tempo at the end (for example `Midnight Train 92`, with an optional `3/4` or `6/8`), shows what it understood and adds it. Numbering and bullets are ignored, and a line without a tempo gets 100 BPM and is marked in the preview.
- **Stage options.** With a live preview: tempo or song title first, beats as bars or numbers, flash off, on accents or on every beat, app theme, dark or high contrast colours, count-in per song, always or never, and the set time. They open from the stage before the first song, the running order, the setlist picker and Settings.
- **Nothing starts by itself.** Choosing a setlist opens the stage silent with a wide Start button.
- **Cue, then go.** While playing, Next and Previous only cue a song. Stop lands on the cued song, Go now changes to it on the bar line, and the cue can be cancelled.
- **The running order.** Tapping the set name lists every song, so the band can jump or skip, and ends the set from the same place. The header shows the song number and how long the set has been running.
- **A note for every song.** Practice set steps now carry a note of up to 120 characters: a cue, a key, a reminder. It shows on the stage and in the set editor, and it is included in backups.
- **Lock the screen.** The lock stops song changes and leaving the stage, never Start and Stop. Hold to unlock by touch, keyboard or screen reader.
- **Settings for the stage.** A new Gig mode section holds the stage options, whether the screen stays awake (mobile), whether the stage shows the next song and the notes, and whether it opens locked.
- **Picking a set back up.** A gig session is saved like any practice session. After a restart the stage asks whether to continue the set, start from song 1 or end it.

## Playback and saved data

- Gig mode keeps playing when Android switches apps. Background playback still controls ordinary practice.
- Stop prepares the cued song and waits for Start. A system interruption cancels the cue and keeps the current song paused. A recovered gig needs an explicit choice before playback.
- Stage flashes are limited to three per second. Confirm calls, focus changes and wired and Bluetooth disconnections on physical phones before store submission.
- Paste songs recognises a heading before a numbered list, keeps punctuation in titles and previews detected meters.
- Editing preserves unreadable presets and sets. Export omits entries that cannot be restored and reports skipped records. Unsupported setups and damaged backup files have distinct messages.

## Compatibility

- Songs made in the setlist builder are saved as presets, so they appear in the preset library and in backups.
- The preset limit rises from 50 to 200. Version 1.6.0 and earlier reject a backup that holds more than 50 presets.

## How it fits the existing app

Gig mode presents the existing Practice sets on stage. The same library, editor, recovery and backup apply, and a set can be practised normally or played on stage. For a setlist, use one preset per song with no goal (target None) so a song plays until you move on.

## Marketing

Positioning: a metronome that goes from practice to stage with no account, ads or paywall. Do not claim to be the only one; free rivals such as Clickset exist (see `project-docs/strategy/2026-12-22-next-steps.md`). Paid specialists (Tempo, Tempo Advance, Beats Pro, Time Guru) put setlists behind a purchase.

- **Headline:** Take the whole setlist.
- **Proof points:** a tempo you can read from the back of the stage; one note per song; lock the screen mid-song; free, no ads, no account.
- **Screenshots to capture for the stores:** the stage mid-song in light and dark (Blue in Green, 66 BPM style data with a note and an Up next card), the Gig mode card in the Practice hub, the locked stage with Hold to unlock, and the song note in the set editor.
- The [website](https://metronome.merkost.dev/) presents Gig mode as a [web app](https://metronome.merkost.dev/app/) feature before store release. Update the availability copy on the homepage, support page and README when the installed apps ship.
- **App Store metadata to review at release:**
  - Promotional text (170 max): `Take your setlist on stage with Gig mode: a huge tempo, song notes and your next song cued. Free, no ads, no account.`
  - Keyword field, 98 of 100 characters, swaps drums and streak for setlist, gig and live: `tempo,trainer,gap,tap,beat,click,subdivision,accent,count-in,setlist,gig,live,guitar,piano,offline`
  - Add a GIG MODE block to the description under the practice tools and do not change the approved name or subtitle in the same release.
- **Claims to avoid:** the stage answers Page Up, Page Down and Space, the keys page-turner pedals send, but it has not been tried with a physical pedal, so do not claim pedal support yet. Setlist sharing, cloud sync, import from other metronome apps and per-song meter or tempo changes inside a song are not part of this release.

Translation structure has been checked. Native speaker review is still pending.

---

# App Store — What's New

```
Take your setlist on stage

Metronome 1.7.0 adds Gig mode, built for playing live.

GIG MODE
Turn any practice set into a setlist and play it full screen. Each song gets a huge tempo you can read from across the stage, its title, its meter and a preview of what comes next. Press next while you play to cue the following song, then change on the bar line or stop and start it when the band is ready.

BUILD YOUR SETLIST
Add songs one by one with a title and a tempo you can type or tap, or paste your whole list at once. Set the meter, subdivision and count-in, and add a note: a cue, a key or a reminder.

MAKE THE STAGE YOURS
Put the tempo or the song title first, count beats as bars or numbers, pick the flash, and switch to dark or high contrast.

BUILT FOR THE STAGE
Lock the screen so no song changes by accident, with Stop always in reach, and hold to unlock when you are ready. The screen stays awake while the stage is open. You also choose whether the stage shows the next song and your notes, and whether it opens locked.

Still free, with no ads and no account.
```

# Google Play — What's New

```
Metronome 1.7.0

• New Gig mode: play a whole setlist on stage with a huge tempo, the song title and what comes next
• Build setlists song by song, or paste a whole list
• Cue the next song, then change on the bar line
• Jump to any song from the running order
• Lock the screen against accidental changes, and keep it awake
• Customize the stage: title or tempo first, colours, flash, count-in
```
