import { Bytes, type DocumentData, deleteField, type FieldValue, serverTimestamp } from "firebase/firestore";
import { type Chosen, isObject, parseChosen } from "../settings.ts";
import { pictureFile } from "../theme/pictures.ts";
import type { Art, OwnTheme } from "../theme/themes.ts";
import { type Shared, sharedOf, type ThemeEdit } from "./shared.ts";

// The documents of firebase/CONTRACT.md, and how they become what the app uses. What comes from the server is checked
// like anything else from outside. A value the app does not know is left out, and is not written back.

type Document = Record<string, unknown>;

const placementOf = ({ x, y, width, front, soft }: Art) => ({ x, y, width, inFront: front, softEdges: soft });

/** A new theme. Without its picture file it is sent as a theme without a picture. */
export function themeDocument({ name, hue, skyline, art }: OwnTheme, hasPicture: boolean): Document {
  return {
    name,
    hue,
    skyline,
    visibility: "private",
    ...(art && hasPicture && { pictureVersion: art.picture, placement: placementOf(art) }),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

/** Only what an edit changed. */
export function themeChange({ before, after }: ThemeEdit, hasPicture: boolean): Record<string, FieldValue> {
  const change: Document = { updatedAt: serverTimestamp() };
  if (before.name !== after.name) change.name = after.name;
  if (before.hue !== after.hue) change.hue = after.hue;
  if (before.skyline !== after.skyline) change.skyline = after.skyline;
  if (after.art && (hasPicture || after.art.picture === before.art?.picture)) {
    change.placement = placementOf(after.art);
    change.pictureVersion = after.art.picture;
  } else if (before.art) {
    change.placement = deleteField();
    change.pictureVersion = deleteField();
  }
  return change as Record<string, FieldValue>;
}

/** The picture of a theme, ready to send. Null when its file is not on this device. */
export async function pictureDocument(version: string): Promise<Document | null> {
  const file = await pictureFile(version);
  if (!file) return null;
  const { width, height, close } = await sizeOf(file);
  close();
  const data = Bytes.fromUint8Array(new Uint8Array(await file.arrayBuffer()));
  return { version, type: file.type, width, height, data, updatedAt: serverTimestamp() };
}

async function sizeOf(file: Blob) {
  const bitmap = await createImageBitmap(file);
  return { width: bitmap.width, height: bitmap.height, close: () => bitmap.close() };
}

const TYPES = ["image/jpeg", "image/png", "image/webp"];

/** The file in a picture document, or null when it is not the picture that was asked for. */
export function fileIn(document: DocumentData | undefined, version: string): Blob | null {
  const { type, data } = document ?? {};
  if (document?.version !== version || !TYPES.includes(type) || !(data instanceof Bytes)) return null;
  return new Blob([new Uint8Array(data.toUint8Array())], { type });
}

function themeIn(id: string, document: DocumentData): unknown {
  const { name, hue, skyline, pictureVersion, placement } = document;
  const { inFront, softEdges, ...where } = isObject(placement) ? placement : {};
  const art = pictureVersion && { ...where, picture: pictureVersion, front: inFront, soft: softEdges };
  return { id, name, hue, skyline, art };
}

/** What the server has. Themes come newest first. */
export function sharedIn(
  settings: DocumentData | undefined,
  themes: readonly (readonly [id: string, document: DocumentData])[],
  account: string,
): Shared {
  const time = (document: DocumentData): number => document.createdAt?.toMillis?.() ?? Number.MAX_SAFE_INTEGER;
  const sorted = themes.toSorted(([, a], [, b]) => time(b) - time(a));
  const chosen: Chosen = parseChosen({ ...settings, ownThemes: sorted.map(([id, it]) => themeIn(id, it)) });
  return sharedOf(chosen, account);
}
