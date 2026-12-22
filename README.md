<p align="center"><img src="brand/patro-icon-rounded.svg" width="96" alt=""></p>
<h1 align="center">Patro · पात्रो</h1>
<p align="center">A Nepali calendar that shows both dates clearly, the tithi, and where the sun is right now.</p>

Patro is open source and native on every platform. One repository holds them all.

| Folder | What it is | Status |
| --- | --- | --- |
| [`android/`](android) | Android app, Kotlin and Jetpack Compose | In progress |
| `ios/` | iPhone and iPad app | Planned |
| `macos/` | Mac menu bar app | Planned |
| `windows/`, `linux/` | Tray and top bar apps | Maybe later |
| [`core/`](core) | Calendar reference and the test vectors every app must match | Ready |
| [`design/`](design) | The design source the apps are built from | |
| [`brand/`](brand) | App icon and marks | |

## Android

You need Android Studio, or a JDK 21 or newer with the Android 17 SDK (API 37). The app runs on Android 8.0 and up.

```bash
cd android
./gradlew :app:installDebug   # build and install on a connected phone or emulator
./gradlew :calendar:test      # check the calendar against core/test-vectors
```

`calendar` is plain Kotlin with no Android in it: Bikram Sambat dates, tithi, sun and moon. `app` is the interface.

## How accurate it is

- Dates cover 1975 to 2100 BS. Month lengths for coming years are forecasts until the official patro is published.
- The day's tithi is the one running at sunrise in Kathmandu.
- Everything is calculated on the device. The app needs no network.

Found a wrong date? Please open an issue with the date and your source.

## Fonts

Anek Devanagari, Mukta, Noto Sans Devanagari and Baloo 2 ship with the app under the SIL Open Font License. The licences are in
[`android/licenses`](android/licenses).
