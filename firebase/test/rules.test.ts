import { randomUUID } from "node:crypto";
import { readFileSync } from "node:fs";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  arrayUnion,
  Bytes,
  collection,
  collectionGroup,
  deleteDoc,
  deleteField,
  doc,
  type Firestore,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  setLogLevel,
  Timestamp,
  updateDoc,
  writeBatch,
} from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, expect, test } from "vitest";
import { file, newId, paths, picture, placement, saveWithPicture, theme } from "./data.ts";

let env: RulesTestEnvironment;
let uid: string;
let db: Firestore;
let at: ReturnType<typeof paths>;

const secondsAgo = (seconds: number) => Math.floor(Date.now() / 1000) - seconds;
const as = (id: string, signedIn = secondsAgo(5)) =>
  env.authenticatedContext(id, { auth_time: signedIn }).firestore() as unknown as Firestore;
const settings = (change: object) => ({ ...change, updatedAt: serverTimestamp() });

beforeAll(async () => {
  setLogLevel("silent"); // Refused writes are what these tests are about.
  env = await initializeTestEnvironment({
    projectId: "demo-patro",
    firestore: { rules: readFileSync("firestore.rules", "utf8") },
  });
});
afterAll(() => env.cleanup());

// Every test has its own person, so none needs an empty database.
beforeEach(async () => {
  uid = randomUUID();
  db = as(uid);
  at = paths(db, uid);
  await setDoc(at.account, { createdAt: serverTimestamp() });
});

describe("other people", () => {
  test("cannot read, change or delete anything", async () => {
    const id = newId();
    await saveWithPicture(db, uid, id, {});
    await setDoc(at.settings, settings({ language: "ne" }));
    const anyone = env.unauthenticatedContext().firestore() as unknown as Firestore;
    for (const other of [as(randomUUID()), anyone]) {
      const their = paths(other, uid);
      for (const ref of [their.account, their.settings, their.theme(id), their.picture(id)]) {
        await assertFails(getDoc(ref));
        await assertFails(deleteDoc(ref));
      }
      await assertFails(getDocs(collection(other, "users", uid, "themes")));
      await assertFails(getDocs(collectionGroup(other, "themes")));
      await assertFails(getDocs(collection(other, "users")));
      await assertFails(setDoc(their.settings, settings({ language: "en" })));
      await assertFails(setDoc(their.theme(newId()), theme()));
    }
  });

  test("cannot open an account for someone else", async () => {
    await assertFails(setDoc(paths(db, randomUUID()).account, { createdAt: serverTimestamp() }));
  });

  test("nothing outside a person's own folder is open", async () => {
    await assertFails(getDoc(doc(db, "publicThemes", newId())));
    await assertFails(setDoc(doc(db, "publicThemes", newId()), theme({ visibility: "public" })));
    await assertFails(setDoc(doc(db, "users", uid, "other", "x"), { a: 1 }));
    await assertFails(setDoc(doc(db, "users", uid, "settings", "other"), settings({})));
  });
});

describe("account", () => {
  test("is created only just after signing in", async () => {
    const person = randomUUID();
    const account = (signedIn: number) => paths(as(person, signedIn), person).account;
    await assertFails(setDoc(account(secondsAgo(11 * 60)), { createdAt: serverTimestamp() }));
    await assertSucceeds(setDoc(account(secondsAgo(8 * 60)), { createdAt: serverTimestamp() }));
  });

  test("holds only its creation time, which cannot change", async () => {
    const person = randomUUID();
    const account = paths(as(person), person).account;
    await assertFails(setDoc(account, { createdAt: serverTimestamp(), email: "someone@example.com" }));
    await assertFails(setDoc(account, { createdAt: Timestamp.fromMillis(0) }));
    await assertFails(updateDoc(at.account, { createdAt: serverTimestamp() }));
  });

  test("must exist before anything is saved", async () => {
    const person = randomUUID();
    const mine = as(person);
    await assertFails(setDoc(paths(mine, person).settings, settings({ language: "ne" })));
    await assertFails(setDoc(paths(mine, person).theme(newId()), theme()));
    await assertFails(saveWithPicture(mine, person, newId(), {}));
    const together = writeBatch(mine)
      .set(paths(mine, person).account, { createdAt: serverTimestamp() })
      .set(paths(mine, person).settings, settings({ language: "ne" }));
    await assertSucceeds(together.commit());
  });
});

describe("settings", () => {
  test("accept every setting", async () => {
    const all = {
      language: "en",
      look: "dark",
      font: "baloo",
      theme: "lali",
      showTithi: false,
      showHolidays: true,
      showSecondDate: true,
      showSecondClock: false,
      openWithOther: true,
      otherPlace: "syd",
      places: ["ktm", "syd", "doh"],
    };
    await assertSucceeds(setDoc(at.settings, settings(all)));
    expect((await getDoc(at.settings)).data()).toMatchObject(all);
  });

  test("keep both changes when two devices change different things", async () => {
    await setDoc(at.settings, settings({ language: "ne", places: ["ktm"] }));
    const other = paths(as(uid), uid).settings;
    await Promise.all([
      assertSucceeds(updateDoc(at.settings, settings({ language: "en", places: arrayUnion("syd") }))),
      assertSucceeds(updateDoc(other, settings({ look: "dark", places: arrayUnion("doh") }))),
    ]);
    const data = (await getDoc(at.settings)).data();
    expect(data).toMatchObject({ language: "en", look: "dark" });
    expect(new Set(data?.places)).toEqual(new Set(["ktm", "syd", "doh"]));
  });

  test("can go back to the app's default", async () => {
    await setDoc(at.settings, settings({ font: "noto" }));
    await assertSucceeds(updateDoc(at.settings, settings({ font: deleteField() })));
    expect((await getDoc(at.settings)).data()).not.toHaveProperty("font");
  });

  test("accept a theme of one's own", async () => {
    await assertSucceeds(setDoc(at.settings, settings({ theme: newId() })));
  });

  test.each([
    { language: "hi" },
    { look: "sepia" },
    { font: "comic" },
    { theme: "x" },
    { theme: 3 },
    { showTithi: "yes" },
    { openWithOther: 1 },
    { otherPlace: "Kathmandu, Nepal" },
    { places: "ktm" },
    { places: [1, 2] },
    { places: ["ktm", "<b>"] },
    { places: Array(31).fill("ktm") },
    { email: "someone@example.com" },
  ])("refuse %j", async (change) => {
    await assertFails(setDoc(at.settings, settings(change)));
  });

  test("need the server's own time", async () => {
    await assertFails(setDoc(at.settings, { language: "ne" }));
    await assertFails(setDoc(at.settings, { language: "ne", updatedAt: Timestamp.fromMillis(Date.now() + 1e9) }));
  });
});

describe("themes", () => {
  test("work without a picture", async () => {
    const id = newId();
    await assertSucceeds(setDoc(at.theme(id), theme()));
    await assertSucceeds(updateDoc(at.theme(id), { name: "Phewa at dawn", hue: 0, updatedAt: serverTimestamp() }));
    await assertSucceeds(getDocs(collection(db, "users", uid, "themes")));
    await assertSucceeds(deleteDoc(at.theme(id)));
  });

  test("cannot be public yet", async () => {
    await assertFails(setDoc(at.theme(newId()), theme({ visibility: "public" })));
    const id = newId();
    await setDoc(at.theme(id), theme());
    await assertFails(updateDoc(at.theme(id), { visibility: "public", updatedAt: serverTimestamp() }));
  });

  test.each([
    { name: "" },
    { name: "क".repeat(41) },
    { name: 5 },
    { hue: 360 },
    { hue: -1 },
    { hue: 21.5 },
    { skyline: "yes" },
    { by: "someone" },
    { createdAt: Timestamp.fromMillis(0) },
    { updatedAt: Timestamp.fromMillis(0) },
    { name: deleteField() },
  ])("refuse %j", async (change) => {
    await assertFails(setDoc(at.theme(newId()), theme(change), { merge: true }));
  });

  test("refuse an odd id, and a change of the creation time", async () => {
    await assertFails(setDoc(at.theme("short"), theme()));
    const id = newId();
    await setDoc(at.theme(id), theme());
    await assertFails(updateDoc(at.theme(id), { createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  });

  test("a deleted theme stays deleted when another device still edits it", async () => {
    const id = newId();
    await setDoc(at.theme(id), theme());
    await deleteDoc(at.theme(id));
    await expect(updateDoc(at.theme(id), { hue: 5, updatedAt: serverTimestamp() })).rejects.toThrow();
    await assertFails(setDoc(at.theme(id), { hue: 5, updatedAt: serverTimestamp() }, { merge: true }));
  });
});

describe("pictures", () => {
  test.each(["image/jpeg", "image/png", "image/webp"] as const)("accept %s up to the limit", async (type) => {
    await assertSucceeds(saveWithPicture(db, uid, newId(), { picture: { type, data: file(type, 700_000) } }));
  });

  test("refuse a file that is too big", async () => {
    const data = file("image/jpeg", 700_001);
    await assertFails(saveWithPicture(db, uid, newId(), { picture: { data } }));
  });

  test.each([
    ["a file of another type", { type: "image/png" }],
    ["a type that is not allowed", { type: "image/svg+xml", data: Bytes.fromUint8Array(Buffer.from("<svg/>")) }],
    ["a web page called a picture", { data: Bytes.fromUint8Array(Buffer.from("<html></html>")) }],
    ["an empty file", { data: Bytes.fromUint8Array(new Uint8Array()) }],
    ["text in place of bytes", { data: "_9j_4AAQ" }],
    ["a side over 1200", { width: 1201 }],
    ["a field nobody knows", { place: "Kathmandu" }],
  ])("refuse %s", async (_, change) => {
    await assertFails(saveWithPicture(db, uid, newId(), { picture: change }));
  });

  test.each([{ x: 9999 }, { y: "low" }, { width: 10 }, { inFront: 1 }, { angle: 5 }])(
    "refuse the placement %j",
    async (change) => {
      await assertFails(saveWithPicture(db, uid, newId(), { theme: { placement: placement(change) } }));
    },
  );

  test("never come without their theme, nor a theme without its picture", async () => {
    const id = newId();
    const version = newId();
    await assertFails(setDoc(at.picture(id), picture(version)));
    await assertFails(setDoc(at.theme(id), theme({ pictureVersion: version, placement: placement() })));
    await assertFails(setDoc(at.theme(id), theme({ placement: placement() })));
    await assertFails(saveWithPicture(db, uid, id, { picture: { version: newId() } }));
  });

  test("are replaced and removed together with the theme's fields", async () => {
    const id = newId();
    await saveWithPicture(db, uid, id, {});
    await assertSucceeds(updateDoc(at.theme(id), { "placement.x": 100, updatedAt: serverTimestamp() }));

    const version = newId();
    await assertFails(setDoc(at.picture(id), picture(version)));
    const replace = writeBatch(db)
      .update(at.theme(id), { pictureVersion: version, placement: placement(), updatedAt: serverTimestamp() })
      .set(at.picture(id), picture(version));
    await assertSucceeds(replace.commit());

    await assertFails(deleteDoc(at.picture(id)));
    const remove = writeBatch(db)
      .update(at.theme(id), {
        pictureVersion: deleteField(),
        placement: deleteField(),
        updatedAt: serverTimestamp(),
      })
      .delete(at.picture(id));
    await assertSucceeds(remove.commit());
  });

  test("are deleted with their theme", async () => {
    const id = newId();
    await saveWithPicture(db, uid, id, {});
    await assertFails(deleteDoc(at.theme(id)));
    await assertSucceeds(writeBatch(db).delete(at.theme(id)).delete(at.picture(id)).commit());
  });
});
