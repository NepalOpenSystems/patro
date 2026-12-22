import { signal } from "@preact/signals";
import { createStore, delMany, get, keys, set } from "idb-keyval";
import changa from "./art/changa.svg";
import gaun from "./art/gaun.svg";
import ping from "./art/ping.svg";
import stupa from "./art/stupa.svg";

// The pictures of the themes people make. They are too big for localStorage, so they live in IndexedDB.

export const SAMPLE_URLS: Readonly<Record<string, string>> = { stupa, changa, ping, gaun };
const SAMPLE = "sample:";
export const sampleId = (name: string) => SAMPLE + name;

/** Sharp enough for a big screen. */
const SAMPLE_SIDE = 1200;

const store = createStore("patro", "pictures");
const loaded = new Map<string, OffscreenCanvas | null>();

/** Goes up by one each time a picture has arrived, so that what shows it can draw again. */
export const pictureCount = signal(0);

/** The browser may clear it when it runs out of room, unless it agrees to keep it. */
export async function savePicture(id: string, picture: Blob): Promise<void> {
  await set(id, picture, store);
  navigator.storage?.persist?.().catch(() => {});
}

/** Forgets the pictures that no theme uses any more. */
export async function sweepPictures(used: ReadonlySet<string>): Promise<void> {
  const unused = (await keys<string>(store)).filter((id) => !used.has(id));
  await delMany(unused, store);
}

export function toCanvas(source: CanvasImageSource, width: number, height: number): OffscreenCanvas {
  const canvas = new OffscreenCanvas(Math.max(1, Math.round(width)), Math.max(1, Math.round(height)));
  canvas.getContext("2d")?.drawImage(source, 0, 0, canvas.width, canvas.height);
  return canvas;
}

export async function drawSample(name: string): Promise<OffscreenCanvas | null> {
  const url = SAMPLE_URLS[name];
  if (!url) return null;
  // Only an <img> can turn a drawing into pixels.
  const image = new Image();
  image.src = url;
  await image.decode();
  const scale = SAMPLE_SIDE / Math.max(image.naturalWidth, image.naturalHeight);
  return toCanvas(image, image.naturalWidth * scale, image.naturalHeight * scale);
}

/** The file of a picture, to send it to the person's other devices. */
export const pictureFile = (id: string): Promise<Blob | undefined> => get<Blob>(id, store);

async function load(id: string): Promise<OffscreenCanvas | null> {
  if (id.startsWith(SAMPLE)) return drawSample(id.slice(SAMPLE.length));
  const blob = await get<Blob>(id, store);
  if (!blob) return null;
  const bitmap = await createImageBitmap(blob);
  const canvas = toCanvas(bitmap, bitmap.width, bitmap.height);
  bitmap.close();
  return canvas;
}

/** Puts a picture in front of the renderer without a trip through the store. */
export function showPicture(id: string, picture: OffscreenCanvas): void {
  loaded.set(id, picture);
  pictureCount.value++;
}

/** The pixels of a picture, or undefined while they are on their way or when it is gone. */
export function pictureOf(id: string): OffscreenCanvas | undefined {
  const picture = loaded.get(id);
  if (picture === undefined) {
    loaded.set(id, null);
    load(id).then(
      (it) => {
        if (it) showPicture(id, it);
      },
      () => {}, // The store is blocked or the picture is damaged: the theme shows without it.
    );
  }
  return picture ?? undefined;
}
