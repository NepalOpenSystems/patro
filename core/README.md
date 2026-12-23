# Core

The calendar maths every platform shares.

- `reference/patro.js` is the reference: Bikram Sambat dates, tithi, sun, moon and sky colours.
- `test-vectors/` holds its expected results. Every port must match them: 1e-6 degrees, 1e-4 minutes, colours exact.
- `places/places.json` is the one list of places. Each row is id, Nepali name, English name, country, time zone, latitude,
  longitude, skyline and, if any, other names to search by. The first rows, as many as `popular` says, are offered first,
  and the first place of a time zone is the guess for where a person is. **Never change or remove an id**: people have
  saved them. Coordinates come from Wikidata (CC0), except Damak, Birtamod and
  Phuket, which were set by hand. The Nepali names are our own.
- `reference/places.mjs` is the search. `test-vectors/search.json` holds its expected results.
- After changing a place, run `node core/reference/generate-places.mjs`, which writes the tables for Kotlin and Swift.
- Regenerate the vectors after changing the reference: `node core/reference/generate-vectors.mjs`.

The Kotlin port is in `android/calendar`. Test it with `./gradlew :calendar:test` from `android`.
The Swift port is in `macos/PatroKit/Sources/PatroCalendar`. Test it with `swift test` from `macos/PatroKit`.
