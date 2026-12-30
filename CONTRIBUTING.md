# Contributing to Patro

Thank you for helping. Read [AGENTS.md](AGENTS.md) first: it is the short list of rules for this repository.

What you contribute comes under the repository's licence, the [Apache License 2.0](LICENSE).

## Set up

1. Install the latest stable Android Studio. Its bundled JDK is enough; any JDK 21 or newer works.
2. Open the `android` folder. The Android SDK platform is downloaded on the first build once you have accepted the SDK
   licences.

For the Mac app, install Xcode 27 and open `macos/Patro.xcodeproj`. It signs for your own Mac, so you need no Apple
account.

## These must pass

[moon](https://moonrepo.dev/moon) runs the checks. It comes from [proto](https://moonrepo.dev/proto), which installs the
exact tools in `.prototools`, Java and Node included.

```bash
brew install proto && proto setup   # or see https://moonrepo.dev/docs/proto/install
proto trust                         # this repository's tool list, after you have read .prototools
proto install
```

```bash
moon run :format :lint :test :build             # everything your computer can check
moon run :format :lint :test :build --affected  # only what your changes affect
moon run android:test                           # one check of one app
```

GitHub runs the same checks on every pull request, on Linux and on a Mac, for what the change affects. It also runs the
Android tests on an emulator.

Each app's `moon.yml` lists its checks. They call the app's own tools, which you can also run yourself:

| Folder      | Format                                    | Lint                                            | Test                             |
| ----------- | ----------------------------------------- | ----------------------------------------------- | -------------------------------- |
| `android/`  | ktlint, through Spotless                  | Android lint                                    | JUnit                            |
| `macos/`    | swift-format                              | Swift warnings as errors                        | Swift Testing                    |
| `web/`      | Biome                                     | Biome and TypeScript                            | Vitest                           |
| `firebase/` | Biome                                     | Biome and TypeScript                            | Vitest, on the Firebase emulator |
| `core/`     |                                           |                                                 | The vectors match the reference  |
| The rest    | dprint, for JSON, Markdown, TOML and YAML | actionlint and zizmor, for the GitHub workflows |                                  |

To fix formatting: `./gradlew spotlessApply` in `android/`, `xcrun swift-format format -i -r .` in `macos/PatroKit`,
`npx biome check --write .` in `web/`, and `dprint fmt` at the top. Warnings fail the build in Kotlin and in Swift.

`moon sync vcs-hooks` adds a Git hook that checks the formatting of what you are about to commit.

To add an app, give its folder a `moon.yml` with the same task names: `format`, `lint`, `test` and `build`.

With a phone or emulator connected, from `android/`:

```bash
./gradlew :app:connectedDebugAndroidTest             # smoke test
./gradlew :app:generateBaselineProfile               # after changing startup or a main screen
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest  # startup and frame times, on a real phone
```

For the web app, `moon run web:test-browser` opens it in Google Chrome: every font, language and window size, both looks,
accessibility and offline use. The tests of accounts need the emulators in `firebase/` and are skipped without them:
start them with `npm run emulators`, then run `VITE_FIREBASE_EMULATOR=1 npx playwright test account` in `web/`.

To try accounts in the Android app without the real server, start the same emulators and point a debug build at them, from
`android/`:

```bash
adb reverse tcp:9099 tcp:9099 && adb reverse tcp:8080 tcp:8080
./gradlew :app:installDebug -PfirebaseEmulators=127.0.0.1
```

For the Mac app, to look at every view, set `PATRO_SNAPSHOTS` to a folder and run the tests: they write a picture of each.

## The test vector rule

Every app must give the same answers as `core/test-vectors`. If a calculation changes, change the reference in
`core/reference`, generate the vectors again and commit both. Never edit a vector by hand to make a test pass.

## Releasing

Admins of the repository: open
[Start a release](https://github.com/NepalOpenSystems/patro/actions/workflows/start-release.yml), choose Run workflow and
say whether to raise the patch, minor or major number. It tags the newest commit on `main`, once its checks have passed.
GitHub then builds every app at that version and, once all of them are built, publishes the release with the files. The
download links in the [README](README.md) always lead to the latest release, so they need no change.

Pushing a tag yourself does the same, for a version you choose:

```bash
git tag v0.1.0 && git push origin v0.1.0
```

The [website](https://nepalopensystems.github.io/patro/) needs no release: every merge to `main` that changes the web app
publishes it.

The tag is the only place a version is kept, so there is no number to raise in the code. A build outside a release shows a
placeholder version.

The Android app is signed with the project's key. Phones only accept an update signed with the same key, so never make a new
one. GitHub keeps it in the `release` environment, open only to version tags, as `ANDROID_KEYSTORE` (the file, in Base64)
and `ANDROID_KEYSTORE_PASSWORD`. GitHub never shows a secret again, so the maintainer keeps the file and its password too.
Its certificate has this SHA-256 fingerprint:

```text
0B:4B:11:0B:57:42:14:70:84:18:FB:64:CA:9D:D4:0E:2F:AA:44:2E:66:1A:F1:BE:83:6C:93:F0:BC:A8:48:1F
```

The Mac app is not notarised yet, which needs a paid Apple Developer account. Until then macOS blocks it the first time, and
the README says how to open it. Once these five secrets are in the `release` environment, each release signs the Mac app and
has Apple notarise it:

- `APPLE_CERTIFICATE`: a "Developer ID Application" certificate with its private key, exported from Keychain Access as a
  `.p12` file, in Base64.
- `APPLE_CERTIFICATE_PASSWORD`: the password chosen for that export.
- `APPLE_NOTARY_KEY`: the content of the `.p8` file of an App Store Connect API team key.
- `APPLE_NOTARY_KEY_ID` and `APPLE_NOTARY_ISSUER_ID`: the two ids App Store Connect gives for that key.

With only some of them, the release stops and names the missing one. After the first notarised release, check that a
downloaded copy opens without a warning. Then remove the steps for getting past it from the README and from
`web/src/about/DevicesPage.tsx`.

## Reporting a wrong date

[Open an issue](https://github.com/NepalOpenSystems/patro/issues) with:

- the date, in BS or AD, and the place you had chosen;
- what Patro shows and what you expected;
- your source, such as the official patro for that year.
