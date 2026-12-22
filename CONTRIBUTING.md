# Contributing to Patro

Thank you for helping. Read [AGENTS.md](AGENTS.md) first: it is the short list of rules for this repository.

## Set up

1. Install the latest stable Android Studio. Its bundled JDK is enough; any JDK 21 or newer works.
2. Open the `android` folder. The Android SDK platform is downloaded on the first build once you have accepted the SDK
   licences.

For the Mac app, install Xcode 27 and open `macos/Patro.xcodeproj`. It signs for your own Mac, so you need no Apple
account.

## These must pass

Run them from `android/`. CI runs the same ones on every pull request.

```bash
./gradlew spotlessCheck                         # formatting (ktlint and the Compose rules)
./gradlew :app:lint :calendar:lint              # Android lint, warnings are errors
./gradlew :calendar:test :app:testDebugUnitTest # unit tests
./gradlew :app:assembleRelease                  # the R8 release build
```

`./gradlew spotlessApply` fixes most formatting for you. Kotlin warnings fail the build.

With a phone or emulator connected:

```bash
./gradlew :app:connectedDebugAndroidTest             # smoke test
./gradlew :app:generateBaselineProfile               # after changing startup or a main screen
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest  # startup and frame times, on a real phone
```

For the Mac app, run these from `macos/`:

```bash
xcrun swift-format lint --strict -r Patro Widgets PatroKit/Sources PatroKit/Tests PatroKit/Package.swift
swift test --package-path PatroKit
xcodebuild -scheme Patro -configuration Release -derivedDataPath build
```

`xcrun swift-format format -i -r` with the same folders fixes the formatting. Swift warnings fail the build. To look at
every view, set `PATRO_SNAPSHOTS` to a folder and run the tests: they write a picture of each.

## The test vector rule

Every app must give the same answers as `core/test-vectors`. If a calculation changes, change the reference in
`core/reference`, generate the vectors again and commit both. Never edit a vector by hand to make a test pass.

## Reporting a wrong date

[Open an issue](https://github.com/NepalOpenSystems/patro/issues) with:

- the date, in BS or AD, and the place you had chosen;
- what Patro shows and what you expected;
- your source, such as the official patro for that year.
