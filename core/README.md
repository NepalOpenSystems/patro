# Core

What every platform shares: the calendar maths, and the address in invitations.

- `reference/patro.js` is the reference: Bikram Sambat dates, tithi, sun, moon and sky colours.
- `test-vectors/` holds its expected results. Every port must match them: 1e-6 degrees, 1e-4 minutes, colours exact.
- Regenerate the vectors after changing the reference: `node core/reference/generate-vectors.mjs`.

The Kotlin port is in `android/calendar`. Test it with `./gradlew :calendar:test` from `android`.
The Swift port is in `macos/PatroKit/Sources/PatroCalendar`. Test it with `swift test` from `macos/PatroKit`.

## The invitation

`invite.json` holds the address that "Share with a friend" sends, and its QR code as SVG path data. To change the address:

1. Change `link`, and make `code` from it: `node web/scripts/invite-code.mjs`, after `npm ci` in `web`.
2. Change `invite` in `macos/PatroKit/Sources/PatroDesktop/Links.swift`. The web and Android apps read the file itself.
3. Drop or change the note under the buttons on the page, which says that the link opens GitHub.
