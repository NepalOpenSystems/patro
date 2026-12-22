import { randomBytes } from "node:crypto";
import { Bytes, doc, type Firestore, serverTimestamp, writeBatch } from "firebase/firestore";

const START = {
  "image/jpeg": [0xff, 0xd8, 0xff, 0xe0],
  "image/png": [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a],
  "image/webp": [0x52, 0x49, 0x46, 0x46, 0x24, 0x9a, 0x01, 0x00, 0x57, 0x45, 0x42, 0x50],
};

export type PictureType = keyof typeof START;

/** An id of the kind the apps make for themes and picture versions. */
export const newId = () => randomBytes(10).toString("hex");

/** Bytes that begin like a real picture of this type. */
export function file(type: PictureType, size = 2000): Bytes {
  const bytes = new Uint8Array(size).fill(7);
  bytes.set(START[type]);
  return Bytes.fromUint8Array(bytes);
}

export const theme = (change: object = {}) => ({
  name: "मेरो गाउँ",
  hue: 212,
  skyline: true,
  visibility: "private",
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
  ...change,
});

export const placement = (change: object = {}) => ({
  x: 195,
  y: 250.5,
  width: 220,
  inFront: true,
  softEdges: false,
  ...change,
});

export const picture = (version: string, change: object = {}) => ({
  version,
  type: "image/jpeg",
  width: 1200,
  height: 800,
  data: file("image/jpeg"),
  updatedAt: serverTimestamp(),
  ...change,
});

export const paths = (db: Firestore, uid: string) => ({
  account: doc(db, "users", uid),
  settings: doc(db, "users", uid, "settings", "shared"),
  theme: (id: string) => doc(db, "users", uid, "themes", id),
  picture: (id: string) => doc(db, "users", uid, "pictures", id),
});

/** Saves a theme together with its picture, as the apps must. */
export function saveWithPicture(db: Firestore, uid: string, id: string, change: { theme?: object; picture?: object }) {
  const at = paths(db, uid);
  const version = newId();
  return writeBatch(db)
    .set(at.theme(id), theme({ pictureVersion: version, placement: placement(), ...change.theme }))
    .set(at.picture(id), picture(version, change.picture))
    .commit();
}
