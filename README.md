<p align="center"><img src="brand/patro-icon-rounded.svg" width="96" alt=""></p>
<h1 align="center">Patro · पात्रो</h1>
<p align="center">A Nepali calendar that shows both dates clearly, the tithi, and where the sun is right now.</p>

Patro is open source and native on every platform. One repository holds them all.

| Folder                  | What it is                                                   | Status      |
| ----------------------- | ------------------------------------------------------------ | ----------- |
| [`android/`](android)   | Android app, Kotlin and Jetpack Compose                      | In progress |
| `ios/`                  | iPhone and iPad app                                          | Planned     |
| [`macos/`](macos)       | Mac menu bar app and widgets, Swift and SwiftUI              | In progress |
| [`web/`](web)           | Web app for phones and desktops, TypeScript and Preact       | In progress |
| `windows/`, `linux/`    | Tray and top bar apps                                        | Maybe later |
| [`core/`](core)         | Calendar reference and the test vectors every app must match | Ready       |
| [`firebase/`](firebase) | Sign-in and sync that all apps share, with its rules         | In progress |
| [`fonts/`](fonts)       | The fonts every app ships, and their licences                |             |
| [`design/`](design)     | The design source the apps are built from                    |             |
| [`brand/`](brand)       | App icon and marks                                           |             |

## Android

You need Android Studio, or a JDK 21 or newer with the Android 17 SDK (API 37). The app runs on Android 8.0 and up.

```bash
cd android
./gradlew :app:installDebug   # build and install on a connected phone or emulator
./gradlew :calendar:test      # check the calendar against core/test-vectors
```

`calendar` is plain Kotlin with no Android in it: Bikram Sambat dates, tithi, sun and moon. `app` is the interface.

## Mac

You need Xcode 27. The app runs on macOS 26 and up.

```bash
cd macos
xcodebuild -scheme Patro -derivedDataPath build   # the app is in build/Build/Products
swift test --package-path PatroKit                # check the calendar and the views
```

Or open `macos/Patro.xcodeproj` and press Run. `PatroKit` holds the code: `PatroCalendar` is plain Swift for the
calendar, `PatroUI` draws the sky and moon, `PatroDesktop` is the menu bar app and `PatroWidgetViews` the widgets.

## Web

You need Node 26. The app runs in current versions of Chrome, Edge, Firefox and Safari, and offline after the first visit.

```bash
cd web
npm ci
npm run dev            # open the address it prints
npm test               # check the calendar against core/test-vectors
npm run test:browser   # check the app itself, in Google Chrome
```

`src/calendar` is plain TypeScript for the calendar, sun and moon. The rest of `src` has one folder for each part of the
screen. The sky is one WebGL shader.

An account is optional and keeps the theme, places and settings the same on every device. Firebase loads only for people
who have one. To try accounts without the real project, start the emulators in `firebase/` and run
`VITE_FIREBASE_EMULATOR=1 npm run dev`.

## Checks

[moon](https://moonrepo.dev/moon) runs every app's checks, on your computer and on GitHub, and only for what changed.
Each app keeps its own build tool. See [CONTRIBUTING.md](CONTRIBUTING.md).

## How accurate it is

Patro is made by volunteers, not the government. For a puja, legal work or anything else that matters, check the official
patro too. The apps say the same under Settings, About Patro.

- **Dates** cover 1975 to 2100 BS. Years after 2083 are forecasts: a month can turn out a day longer or shorter once the
  official patro is published.
- **Tithi** is the one running at sunrise in Kathmandu. When it changes close to sunrise, another patro can be a day apart.
- **Holidays** are in for 2083 only. Eid, and holidays for one area or community, may be missing. The government can also add
  or move a day.
- **Sun and moon** times are worked out for flat, open land. Hills can make them look earlier or later.

Everything is calculated on the device. The app needs no network and no account. With an account, it keeps your settings and
themes the same on your devices.

Found a wrong date? Please open an issue with the date and your source.

## Fonts

Anek Devanagari, Mukta, Noto Sans Devanagari and Baloo 2 ship with the apps under the SIL Open Font License. The licences are in
[`fonts/licenses`](fonts/licenses).

## Licence

Patro is under the [Apache License 2.0](LICENSE): use it, change it and share it, also in your own app, as long as you
keep the licence and say what you changed. The fonts have their own licence, above.

Copyright 2026 the Patro contributors.
