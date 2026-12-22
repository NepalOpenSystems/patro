# Firebase

The part all Patro apps share: sign-in, and keeping settings and themes the same on every device.

- [CONTRACT.md](CONTRACT.md) says how the data is stored and merged. Read it before connecting an app.
- `firestore.rules` lets people reach only their own data.
- `test/` checks the rules, account deletion and the REST calls on the Firebase emulator.

You need Node and Java from `.prototools`. Nothing here needs a Firebase account.

```bash
npm ci
npm test           # starts the emulators, tests, stops them
npm run emulators  # keeps them running, to try an app against
```

## The real project

Its id is `patro-7481f`, and its database is in Mumbai, which cannot be changed. Only maintainers can publish to it:

```bash
npx firebase login
npx firebase deploy --only firestore,auth --project patro-7481f
```

Google sign-in is on too, but not in `firebase.json`, because it needs a support address that is kept out of this
repository. Publishing `auth` as above leaves it on.

An app's settings for the project come from `npx firebase apps:sdkconfig`. The API key in them only names the project and
is not a secret: the rules are what protect the data. A service account key is a secret, and never belongs here.
