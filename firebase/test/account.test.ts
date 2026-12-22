import { randomUUID } from "node:crypto";
import { deleteApp, type FirebaseApp, initializeApp } from "firebase/app";
import {
  connectAuthEmulator,
  createUserWithEmailAndPassword,
  deleteUser,
  EmailAuthProvider,
  getAuth,
  reauthenticateWithCredential,
  signInWithEmailAndPassword,
} from "firebase/auth";
import {
  collection,
  connectFirestoreEmulator,
  type Firestore,
  getDoc,
  getDocs,
  getFirestore,
  serverTimestamp,
  setDoc,
  setLogLevel,
  writeBatch,
} from "firebase/firestore";
import { afterEach, beforeAll, expect, test } from "vitest";
import { file, newId, paths, saveWithPicture, theme } from "./data.ts";

const AUTH = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? "127.0.0.1:9099";
const FIRESTORE = process.env.FIRESTORE_EMULATOR_HOST ?? "127.0.0.1:8080";
const DOCUMENTS = "projects/demo-patro/databases/(default)/documents";

const apps: FirebaseApp[] = [];

/** A second device is a second app with its own sign-in. */
function device() {
  const app = initializeApp({ projectId: "demo-patro", apiKey: "demo" }, randomUUID());
  apps.push(app);
  const auth = getAuth(app);
  connectAuthEmulator(auth, `http://${AUTH}`, { disableWarnings: true });
  const db = getFirestore(app);
  const [host = "", port] = FIRESTORE.split(":");
  connectFirestoreEmulator(db, host, Number(port));
  return { auth, db };
}

/** The order that CONTRACT.md asks every app to follow. */
async function deleteAccount({ auth, db }: ReturnType<typeof device>, password: string) {
  const user = auth.currentUser;
  if (!user?.email) throw new Error("Nobody is signed in");
  await reauthenticateWithCredential(user, EmailAuthProvider.credential(user.email, password));
  const at = paths(db, user.uid);
  await writeBatch(db).delete(at.settings).delete(at.account).commit();
  const themes = await getDocs(collection(db, "users", user.uid, "themes"));
  for (let i = 0; i < themes.docs.length; i += 8) {
    const batch = writeBatch(db);
    for (const { id } of themes.docs.slice(i, i + 8)) batch.delete(at.theme(id)).delete(at.picture(id));
    await batch.commit();
  }
  await deleteUser(user);
}

/** Everything stored below a path, read past the rules as the emulator allows. */
async function stored(path: string): Promise<string[]> {
  const headers = { Authorization: "Bearer owner", "Content-Type": "application/json" };
  const url = `http://${FIRESTORE}/v1/${DOCUMENTS}/${path}`;
  const { collectionIds = [] } = await (await fetch(`${url}:listCollectionIds`, { method: "POST", headers })).json();
  const found = (await fetch(url, { headers })).ok ? [path] : [];
  for (const id of collectionIds) {
    const { documents = [] } = await (await fetch(`${url}/${id}?pageSize=300`, { headers })).json();
    found.push(...documents.map((entry: { name: string }) => entry.name));
  }
  return found;
}

const open = async (db: Firestore, uid: string) => setDoc(paths(db, uid).account, { createdAt: serverTimestamp() });

beforeAll(() => setLogLevel("silent"));
afterEach(() => Promise.all(apps.splice(0).map(deleteApp)));

test("deleting an account removes everything, for good", async () => {
  const email = `${randomUUID()}@example.com`;
  const password = randomUUID();
  const phone = device();
  const { user } = await createUserWithEmailAndPassword(phone.auth, email, password);
  await open(phone.db, user.uid);
  const at = paths(phone.db, user.uid);
  await setDoc(at.settings, { language: "ne", updatedAt: serverTimestamp() });
  for (let i = 0; i < 9; i++) await saveWithPicture(phone.db, user.uid, newId(), {});
  await setDoc(at.theme(newId()), theme());

  const mac = device();
  await signInWithEmailAndPassword(mac.auth, email, password);
  expect((await getDoc(paths(mac.db, user.uid).settings)).data()).toMatchObject({ language: "ne" });
  expect(await stored(`users/${user.uid}`)).toHaveLength(21);

  await deleteAccount(phone, password);
  expect(await stored(`users/${user.uid}`)).toEqual([]);

  // The Mac's token is still good for up to an hour, but it can no longer save anything.
  const late = paths(mac.db, user.uid);
  await expect(setDoc(late.settings, { language: "en", updatedAt: serverTimestamp() })).rejects.toThrow();
  await expect(setDoc(late.theme(newId()), theme())).rejects.toThrow();
  await expect(signInWithEmailAndPassword(mac.auth, email, password)).rejects.toThrow();
  expect(await stored(`users/${user.uid}`)).toEqual([]);
});

// The Mac app has no Firebase SDK: it is signed without a team, and the SDK needs the keychain of one.
test("plain REST calls can do all of it", async () => {
  const post = async (url: string, body: object, token?: string) => {
    const headers = { "Content-Type": "application/json", ...(token && { Authorization: `Bearer ${token}` }) };
    const response = await fetch(url, { method: "POST", headers, body: JSON.stringify(body) });
    return { status: response.status, body: await response.json() };
  };
  const signUp = await post(`http://${AUTH}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo`, {
    email: `${randomUUID()}@example.com`,
    password: randomUUID(),
    returnSecureToken: true,
  });
  const { localId: uid, idToken: token } = signUp.body;
  const root = `${DOCUMENTS}/users/${uid}`;
  const commit = (writes: object[]) => post(`http://${FIRESTORE}/v1/${DOCUMENTS}:commit`, { writes }, token);
  const now = (fieldPath: string) => ({ fieldPath, setToServerValue: "REQUEST_TIME" });

  const account = { update: { name: root, fields: {} }, updateTransforms: [now("createdAt")] };
  expect((await commit([{ ...account, currentDocument: { exists: false } }])).status).toBe(200);

  // Only the fields in the mask change, and a field in the mask without a value is removed.
  const change = (fields: object, mask: string[], more: object[] = []) => ({
    update: { name: `${root}/settings/shared`, fields },
    updateMask: { fieldPaths: mask },
    updateTransforms: [now("updatedAt"), ...more],
  });
  const add = { fieldPath: "places", appendMissingElements: { values: [{ stringValue: "syd" }] } };
  const settings = { language: { stringValue: "en" }, font: { stringValue: "baloo" } };
  expect((await commit([change(settings, ["language", "font"])])).status).toBe(200);
  expect((await commit([change({}, ["font"], [add])])).status).toBe(200);
  expect((await commit([change({ language: { stringValue: "xx" } }, ["language"])])).status).toBe(403);

  const id = newId();
  const version = { stringValue: newId() };
  const saved = await commit([
    {
      update: {
        name: `${root}/themes/${id}`,
        fields: {
          name: { stringValue: "My village" },
          hue: { integerValue: "22" },
          skyline: { booleanValue: false },
          visibility: { stringValue: "private" },
          pictureVersion: version,
          placement: {
            mapValue: {
              fields: {
                x: { doubleValue: 195 },
                y: { doubleValue: 236 },
                width: { doubleValue: 390 },
                inFront: { booleanValue: true },
                softEdges: { booleanValue: true },
              },
            },
          },
        },
      },
      updateTransforms: [now("createdAt"), now("updatedAt")],
    },
    {
      update: {
        name: `${root}/pictures/${id}`,
        fields: {
          version,
          type: { stringValue: "image/jpeg" },
          width: { integerValue: "1200" },
          height: { integerValue: "800" },
          data: { bytesValue: file("image/jpeg").toBase64() },
        },
      },
      updateTransforms: [now("updatedAt")],
    },
  ]);
  expect(saved.status).toBe(200);

  const read = await fetch(`http://${FIRESTORE}/v1/${root}/settings/shared`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  const { fields } = await read.json();
  expect(Object.keys(fields).sort()).toEqual(["language", "places", "updatedAt"]);
});
