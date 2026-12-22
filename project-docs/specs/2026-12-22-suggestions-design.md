# Suggest an idea

The website and GitHub forms are part of the web launch. The in-app sheet is planned for 1.7.1 on Android, iOS, macOS and web.

## Entry points

- Put **Email an idea** on the homepage and support page. It opens a private draft addressed to the existing support mailbox with the subject **Idea for Metronome**. Keep bug reports separate.
- Offer a second link labelled **Post publicly on GitHub**. Open the [suggestion form](https://github.com/Merkost/Metronome/issues/new?template=suggestion.yml) and explain that posting requires a GitHub account.
- In the app, add **Suggest an idea** immediately above **Contact support** in the About page under Help. Use `Lucide.Lightbulb` and the description **Tell us what would help you play**.
- Keep this out of onboarding, What’s new, rating prompts and practice sessions. The musician chooses when to give feedback.

## Writing an idea

The sheet has one labelled, multiline field. Use **What would make practising or playing live easier?** as the hint. Start scrolling after six lines, limit input to 1,000 characters, and show a counter for the final 100. Count complete Unicode characters and preserve line breaks.

Show the app version and platform text that will accompany an email. Use `AppVersionProvider` and omit unavailable fields. Add no device model, logs, practice data, notes, account identifier or language information.

| Action | Behaviour |
| --- | --- |
| **Email an idea** | Open an editable draft with the typed idea and the visible version line. Explain that the email app receives the text when the draft opens. The musician sends it there. |
| **Copy idea** | Copy the field only after this explicit action. Confirm success or explain how to select the text manually if copying fails. |
| **Open public GitHub form** | Open only the fixed URL above. The form starts empty. The person decides what to paste and publish. |

Disable Email and Copy while the field is blank. The GitHub form remains available. Never include draft text or device details in a GitHub URL, clipboard fallback, webmail URL, analytics event or log. Opening the form alone should reveal no idea text. Never submit anything automatically.

## Handover and recovery

Keep the draft in memory for this app session, including when the sheet is closed and reopened. Let the person clear it. Do not persist it on disk, include it in backups or clear it after a handover. Opening a composer gives no evidence that an email was sent. Avoid a success message that implies delivery.

Use the existing `PlatformActions` interface and Koin bindings. Add an email composition operation that reports whether the platform accepted the handover. Keep the recipient and subject in one place. Preserve the existing support flow. On platforms that require a mail URI, percent-encode UTF-8 values and preserve the mailbox alias. Open GitHub via the existing URI handler.

If an email app cannot open or the URI is too long, keep the text visible and show the address with explicit Copy idea and Copy address actions. Never replace the clipboard on error. On the web, where opening an external handler can be unobservable, always leave those alternatives available.

## Accessibility and verification

- On macOS, Return adds a line. Command-Return opens the email draft. Buttons have at least 48 dp targets and stack at large text sizes.
- Announce error and copy feedback without stealing focus. Screen readers must announce the public nature of GitHub before opening it.
- Localise controls, hints, counts and errors into all ten translations. Run `python3 tools/check-translations.py`.
- Check blank input, 1,000-character drafts, emoji, Japanese, Cyrillic, spaces, line breaks, ampersands, plus signs and hash marks. Decode the email fields and compare with the visible draft. Assert a constant GitHub URL for every input.
- Verify that cancelling, closing, reopening and a missing email client preserve the draft. Assert that only explicit copy actions change the clipboard.
- Render at 320 × 568 with doubled text and right-to-left layout. Test keyboard navigation, TalkBack and VoiceOver.
- On each platform, inspect the unsent email draft and empty GitHub form, including the sign-in path. Use test data and stop before sending or posting.

The [privacy page](../../docs/privacy.html) explains email and public issues. Recheck it with the final handover behaviour before the app release.
