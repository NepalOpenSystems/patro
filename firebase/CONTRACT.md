# How Patro stores accounts, settings and themes

Every app follows this page, so that a person finds the same Patro on each device. `firestore.rules` enforces it and
`test/` proves it. Change the three together, publish the rules first, and only then ship an app that needs them.

## What must always be true

- **The app is complete without an account.** The device's own store is what the screens read. Firebase is a copy of it.
- Nothing waits for the network: not the first frame, not a change of a setting, not the theme maker.
- Only sign-in, Firestore and nothing else: no Analytics, no Cloud Storage, no Cloud Functions, no App Check.
- Every theme is private. Public themes are closed in the rules until they can be filtered, reported and blocked.

## Where things are

| Path                             | What it holds                                                       |
| -------------------------------- | ------------------------------------------------------------------- |
| `users/{uid}`                    | That the account exists: `createdAt` only                           |
| `users/{uid}/settings/shared`    | The settings that all devices share                                 |
| `users/{uid}/themes/{themeId}`   | One theme the person made                                           |
| `users/{uid}/pictures/{themeId}` | The picture of that theme, under the same id. Absent if it has none |

No name, email address or place on a map is stored here. Firebase Authentication alone keeps the email address.

A `themeId` and a `pictureVersion` are random, 8 to 40 letters, digits, `_` or `-`. A UUID or a Firestore id fits.

Every write sets `updatedAt` to the server's time. The rules refuse a device's own clock.

### Settings

All fields but `updatedAt` are optional. **An absent field means that the person never chose**, and the app uses its own
default. Do not upload defaults.

| Field                                                            | Type           | Values                                                                 |
| ---------------------------------------------------------------- | -------------- | ---------------------------------------------------------------------- |
| `language`                                                       | string         | `ne`, `en`                                                             |
| `look`                                                           | string         | `auto`, `light`, `dark`                                                |
| `font`                                                           | string         | `anek`, `mukta`, `noto`, `baloo`                                       |
| `theme`                                                          | string         | `himal`, `lali`, `phewa`, `saya`, `dhaka`, or a `themeId`              |
| `showTithi`, `showHolidays`, `showSecondDate`, `showSecondClock` | boolean        |                                                                        |
| `openWithOther`                                                  | boolean        | False opens on the place the person is in                              |
| `otherPlace`                                                     | string         | A place id. The second clock, where an app lets people choose it       |
| `places`                                                         | list of string | Place ids in the person's order, at most 30. Absent until first edited |
| `updatedAt`                                                      | timestamp      | Server time                                                            |

Place ids are the ones in `core/places/places.json`, such as `ktm` and `pokhara`. The stand-in place `here` is never
stored. An older app may not know every id: it leaves out the place, and keeps the id in the list.

The rules refuse a list of more than 30 places, so an app stops at 30 and says so kindly. Ids that the app does not know
count too, `here` does not.

These stay on the device: first-open progress, when a prompt was last shown, widgets, the Mac's menu bar text, icon,
shortcut and "open at login", and everything about where the person is now.

### Themes

| Field            | Type      | Values                                                               |
| ---------------- | --------- | -------------------------------------------------------------------- |
| `name`           | string    | 1 to 40 characters, without spaces at the ends                       |
| `hue`            | integer   | 0 to 359. Every colour is worked out from it, at a saturation of 0.6 |
| `skyline`        | boolean   | Whether the place's skyline shows                                    |
| `visibility`     | string    | `private`                                                            |
| `pictureVersion` | string    | Which picture belongs here. New for every new picture                |
| `placement`      | map       | `x`, `y`, `width` (numbers), `inFront`, `softEdges` (booleans)       |
| `createdAt`      | timestamp | Server time, never changed                                           |
| `updatedAt`      | timestamp | Server time                                                          |

`pictureVersion` and `placement` come together, or not at all.

`x` and `y` are the middle of the picture on a stage 390 wide and 430 high, with the ground at the design's height.
`width` is on the same stage, from 40 to 620. The height follows from the picture's own shape. Keep the picture
reachable, as the design does: `x` from `30 - width / 2` to `360 + width / 2`, `y` from `40 - height / 2` to
`380 + height / 2`.

An app keeps at most 50 themes for one person, and says so kindly at the limit.

### Pictures

| Field             | Type      | Values                                   |
| ----------------- | --------- | ---------------------------------------- |
| `version`         | string    | The same as the theme's `pictureVersion` |
| `type`            | string    | `image/jpeg`, `image/png`, `image/webp`  |
| `width`, `height` | integer   | Pixels, 1 to 1200                        |
| `data`            | bytes     | The file, at most 700,000 bytes          |
| `updatedAt`       | timestamp | Server time                              |

Before saving, an app always decodes the chosen picture and encodes it again. That turns every format into one of these
three and removes the place and camera details that photos carry.

1. Turn it upright and make its longer side at most 1200 pixels.
2. A photo becomes JPEG at quality 0.86, or WebP. A cut-out, where more than 3 of 100 pixels are clear, becomes WebP, or
   PNG where the platform cannot write WebP, as on the Mac and in Safari.
3. While the file is over 700,000 bytes, make it a fifth smaller and encode again.

Never accept SVG: it can carry scripts. Treat a stored picture as untrusted, and draw nothing if it does not decode.

Keep pictures on the device by theme id and version, and fetch one only when its version is not there yet. The list of
themes never downloads pictures.

## Saving a change

**Send only the fields that changed.** That is the whole merge: two devices that change different fields both keep their
change. For the same field, the change that reaches the server last wins. A change made offline counts from when it
arrives. No app compares clocks.

| Change                        | How                                                                                               |
| ----------------------------- | ------------------------------------------------------------------------------------------------- |
| A setting                     | `set` with merge, only that field and `updatedAt`                                                 |
| Back to the default           | The same, with the field deleted                                                                  |
| Add or remove a place         | `arrayUnion` or `arrayRemove`, so that places added on two devices both stay                      |
| First edit or order of places | The whole list                                                                                    |
| New theme with a picture      | One batch: the theme and its picture                                                              |
| Edit a theme                  | `update`, never `set`, with only the changed fields. It fails if the theme was deleted: let it go |
| Move or resize the picture    | `update` with `placement` as a whole                                                              |
| Replace the picture           | One batch: the theme's `pictureVersion` and `placement`, and the whole picture document           |
| Remove the picture            | One batch: delete the theme's two fields and the picture document                                 |
| Delete a theme                | One batch: the theme and `pictures/{themeId}`, even if it seems to have no picture                |

A dragged slider or picture is saved once, when it is let go.

If `theme` names a theme that is not there, show Himal and leave the setting alone: the theme may still be on its way.
Deleting the theme in use sets `theme` to `himal` in the same batch.

An app that meets a value it does not know uses its default, and does not write it back.

## Signing in for the first time on a device

1. Sign in.
2. Read `users/{uid}`. If it is missing, create it with `createdAt` as the server's time. **The rules allow this only in
   the 10 minutes after signing in**, and only this step may do it. Never create it on a normal start.
3. Read the settings. What the account has wins. Then add what only this device has:
   - a field the account lacks, if the person chose it on this device
   - places the account lacks, at the end of the list, if the person edited the list on this device
   - every theme made on this device without an account
4. Listen for changes from then on.

Keep with every theme on the device which account it belongs to, or none. A theme of one account is never uploaded to
another.

**Signing out** stops the sync, removes the account's themes from the device and clears Firestore's cache. The other
settings stay, and an own theme in use becomes Himal. First send what is waiting, or say that it will be lost.

## Sign-in

Google, and email with a password. There are no sign-in links by email: the free plan sends five a day, and a link needs
a web domain.

- Ask for a password of at least 8 characters, and allow password managers to fill it in.
- Offer "Forgot password", which sends Firebase's own email. Set the language of that email to the app's.
- Send the message that confirms an address after sign-up, but never lock anyone out for not confirming.
- A wrong password and an unknown address give the same error. Say "The email or password is not right".
- One address is one account. If someone who signed up by email without confirming later uses Google with the same Gmail
  address, Google takes over: the uid and the data stay, but the password stops working. For other addresses Firebase
  answers that the account exists: ask for the password, then link Google to it. The other way round, when an address
  that signed up with Google is used to sign up by email, point to the Google button.

## Deleting an account

The app offers it in Settings, says what goes, and asks once. Then, in this order:

1. Sign in again, because Firebase refuses to delete an account after an old sign-in.
2. In one batch, delete `settings/shared` and `users/{uid}`. **From here on no device can save anything**, though a
   signed-in device holds a valid token for up to an hour.
3. List the themes. Delete each with its picture, at most 8 themes in a batch.
4. Delete the user in Firebase Authentication.

Remember on the device that a deletion has begun, and finish it at the next start if it was cut short. What is on the
device stays there and belongs to no account.

Another device learns of it when its writes are refused or its token cannot be renewed. It then signs out as above.

`test/account.test.ts` runs exactly these steps.

## Without the SDK: the Mac app

The Firebase SDK needs a keychain that only a paid Apple team can use, so the Mac app calls the same services over REST.
`test/account.test.ts` holds a working example of each call.

- Sign in: `accounts:signUp`, `accounts:signInWithPassword`, `accounts:signInWithIdp`, `accounts:sendOobCode` and
  `accounts:delete` at `identitytoolkit.googleapis.com/v1`. Renew the token at `securetoken.googleapis.com/v1/token`.
- Save: `documents:commit`. All writes in one call succeed or fail together.
  - `updateMask` lists the changed fields. A listed field without a value is deleted.
  - `updateTransforms` sets `updatedAt` with `setToServerValue: REQUEST_TIME`, and changes places with
    `appendMissingElements` and `removeAllFromArray`.
  - `currentDocument: { exists: true }` makes it an `update`.
- Listen: the channel that Firestore's web SDK uses, at `google.firestore.v1.Firestore/Listen/channel`. It is plain HTTPS
  and JSON. One target holds `users/{uid}` and `settings/shared`, a second one the query for `themes`. After a break, go
  on with the last `resumeToken`, so that nothing is read twice. Ignore a state older than the app's own last commit.
- Read, when no channel can be opened: `GET` a document, or list `themes`. Do so when the app starts and when its window
  opens, at most once a minute.
- Keep waiting changes on the Mac and send them in order. Drop a change that is refused with 400, 403 or 404. Try again
  later after 429, 5xx or no answer.

## Trying it without the real project

`npm run emulators` starts sign-in on port 9099, Firestore on 8080 and a page to look inside on 4000. Use the project id
`demo-patro`: Firebase never contacts a real project whose id starts with `demo-`. From the Android emulator the
computer is `10.0.2.2`.

## Limits of the free plan

For all people together: 1 GiB stored, 50,000 document reads, 20,000 writes and 20,000 deletes a day, and 10 GiB sent a
month. When a limit is reached, syncing pauses until the next day and the apps keep working. The rules cannot count, so
the limit of 50 themes is kept by the apps and not by the server.
