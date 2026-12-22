# Core

The calendar maths every platform shares.

- `reference/patro.js` is the reference: Bikram Sambat dates, tithi, sun, moon and sky colours.
- `test-vectors/` holds its expected results. Every port must match them: 1e-6 degrees, 1e-4 minutes, colours exact.
- Regenerate the vectors after changing the reference: `node core/reference/generate-vectors.mjs`.

The Kotlin port is in `android/calendar`. Test it with `./gradlew :calendar:test` from `android`.
The Swift port is in `macos/PatroKit/Sources/PatroCalendar`. Test it with `swift test` from `macos/PatroKit`.
