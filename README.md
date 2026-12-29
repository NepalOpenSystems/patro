<p align="center"><img src="brand/patro-icon-rounded.svg" width="96" alt=""></p>
<h1 align="center">Patro · पात्रो</h1>
<p align="center">A Nepali calendar that shows both dates clearly, the tithi, and where the sun is right now.</p>

## Download

These links always lead to the newest version. [What changed](https://github.com/NepalOpenSystems/patro/releases/latest)

| For             | Download                                                                                                      | Needs                                     |
| --------------- | ------------------------------------------------------------------------------------------------------------- | ----------------------------------------- |
| Android         | [**Patro-android.apk**](https://github.com/NepalOpenSystems/patro/releases/latest/download/Patro-android.apk) | Android 8.0 or newer                      |
| Mac             | [**Patro-mac.dmg**](https://github.com/NepalOpenSystems/patro/releases/latest/download/Patro-mac.dmg)         | macOS 26 or newer, Apple silicon or Intel |
| Web             | [**Open Patro**](https://nepalopensystems.github.io/patro/)                                                   | A current browser, on any device          |
| iPhone and iPad | In progress                                                                                                   |                                           |

### Install on Android

1. Open the link above on your phone and download the file.
2. Open it from the notification, or from Downloads in the Files app.
3. The first time, Android asks whether your browser may install apps. Tap **Settings**, turn on **Allow from this source**
   and go back.
4. Tap **Install**.

To update, install the newer file over the old one. Your settings stay.

Patro is not on Google Play yet, so your phone may be careful with it:

- **The browser says the file might be harmful.** Browsers say so about any APK. Keep it if it came from the link above.
- **Play Protect warns about an unknown app.** It has not seen Patro before. Open the details in the warning to install it
  anyway.
- **"App not installed", or a conflict with an existing package.** The phone has a copy signed with another key, such as one
  you built yourself. Uninstall that one first. This removes its settings, unless you have an account.
- **The phone does not allow it at all.** Some settings block every app from outside a store, such as Auto Blocker on
  Samsung phones, Advanced Protection, or the rules of a work phone.
- **Android asks for extra steps for an unverified developer.** Google brought this in on 30 September 2026 in Brazil,
  Indonesia, Singapore and Thailand, and
  [plans it for every country in 2027](https://developer.android.com/developer-verification/guides). Follow the steps on the
  phone, or install from a computer with `adb install Patro-android.apk`.

### Install on a Mac

1. Open `Patro-mac.dmg` and drag Patro onto the Applications folder.
2. Open Patro from Applications. macOS says it could not check the app. Choose **Done**, not Move to Trash.
3. Open System Settings, then **Privacy & Security**. Scroll down and click **Open Anyway** next to Patro.
4. Confirm, with your password if it asks.

You do this once for each version you download. macOS blocks the app because it is not notarised by Apple, which needs a paid
developer account. Apple [explains the warning](https://support.apple.com/en-au/102445). If you would rather not, build the
app yourself as [below](#mac).

Patro has no window in the Dock: look for the date in the menu bar. If your Mac is managed by work or school, Open Anyway may
be missing.

To update, quit Patro and drag the new version onto Applications, replacing the old one.

### iPhone and iPad

The app is in progress and there is nothing to install or build yet. Until it is in the App Store, you will have to build it
yourself in Xcode. The steps will be here as soon as the code is.

The web app works in the meantime: open it in Safari, press Share and choose **Add to Home Screen**.

### Web

Open [nepalopensystems.github.io/patro](https://nepalopensystems.github.io/patro/). To keep it as an app that also opens
offline, choose **Install** in Chrome or Edge, or **Add to Dock** in Safari on a Mac. It always has the newest code.

To host it yourself, download
[Patro-web.zip](https://github.com/NepalOpenSystems/patro/releases/latest/download/Patro-web.zip). It is the whole app as a
static site: unpack it onto any web server. To try it on your own computer:

```bash
unzip Patro-web.zip -d patro-web
python3 -m http.server 8000 --directory patro-web   # then open http://localhost:8000
```

### Check a download

GitHub signs a record of how each file was built. With the [GitHub CLI](https://cli.github.com):

```bash
gh attestation verify Patro-android.apk -R NepalOpenSystems/patro
```

## What is here

Patro is open source and native on every platform. One repository holds them all.

| Folder                  | What it is                                                   | Status      |
| ----------------------- | ------------------------------------------------------------ | ----------- |
| [`android/`](android)   | Android app, Kotlin and Jetpack Compose                      | Released    |
| `ios/`                  | iPhone and iPad app, not here yet                            | In progress |
| [`macos/`](macos)       | Mac menu bar app and widgets, Swift and SwiftUI              | Released    |
| [`web/`](web)           | Web app for phones and desktops, TypeScript and Preact       | Released    |
| `windows/`, `linux/`    | Tray and top bar apps                                        | Maybe later |
| [`core/`](core)         | Calendar reference and the test vectors every app must match | Ready       |
| [`firebase/`](firebase) | Sign-in and sync that all apps share, with its rules         | In progress |
| [`fonts/`](fonts)       | The fonts every app ships, and their licences                |             |
| [`design/`](design)     | The design source the apps are built from                    |             |
| [`brand/`](brand)       | App icon and marks                                           |             |

## Build it yourself

### Android

You need Android Studio, or a JDK 21 or newer with the Android 17 SDK (API 37). The app runs on Android 8.0 and up.

```bash
cd android
./gradlew :app:installDebug   # build and install on a connected phone or emulator
./gradlew :calendar:test      # check the calendar against core/test-vectors
```

`calendar` is plain Kotlin with no Android in it: Bikram Sambat dates, tithi, sun and moon. `app` is the interface.

### Mac

You need Xcode 27. The app runs on macOS 26 and up.

```bash
cd macos
xcodebuild -scheme Patro -derivedDataPath build   # the app is in build/Build/Products
swift test --package-path PatroKit                # check the calendar and the views
```

Or open `macos/Patro.xcodeproj` and press Run. `PatroKit` holds the code: `PatroCalendar` is plain Swift for the
calendar, `PatroUI` draws the sky and moon, `PatroDesktop` is the menu bar app and `PatroWidgetViews` the widgets.

### Web app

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
