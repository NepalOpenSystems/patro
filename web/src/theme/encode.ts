import { readColors } from "./make.ts";
import { toCanvas } from "./pictures.ts";

// Every picture is decoded and written again before it is kept. That removes the place and the camera details a photo
// carries, and keeps it small enough for the person's other devices. The limits are those of firebase/CONTRACT.md.

const LONGEST_SIDE = 1200;
const LARGEST_FILE = 700_000;
const QUALITY = 0.86;

export interface NewPicture {
  readonly file: Blob;
  readonly pixels: OffscreenCanvas;
  readonly isCutOut: boolean;
}

/** Reads the colours from a small copy, which is as good and much quicker. */
export function colorsOf(picture: OffscreenCanvas) {
  const small = toCanvas(picture, 48, 48).getContext("2d");
  return small ? readColors(small.getImageData(0, 0, 48, 48).data) : { hues: [], clear: 0 };
}

export async function encode(source: OffscreenCanvas | ImageBitmap): Promise<NewPicture> {
  let scale = Math.min(1, LONGEST_SIDE / Math.max(source.width, source.height));
  let pixels = toCanvas(source, source.width * scale, source.height * scale);
  const isCutOut = colorsOf(pixels).clear > 0.03;
  // A browser that cannot write WebP writes PNG instead, which is clear where it should be too.
  const type = isCutOut ? "image/webp" : "image/jpeg";
  let file = await pixels.convertToBlob({ type, quality: QUALITY });
  while (file.size > LARGEST_FILE) {
    scale *= 0.8;
    pixels = toCanvas(source, source.width * scale, source.height * scale);
    file = await pixels.convertToBlob({ type, quality: QUALITY });
  }
  return { file, pixels, isCutOut };
}

/** Takes a file the person chose. It fails when the browser cannot read it as a picture. */
export async function encodeFile(file: Blob): Promise<NewPicture> {
  // Drawings can carry scripts, so they are never taken.
  if (!file.type.startsWith("image/") || file.type.includes("svg")) throw new Error(`Not a photo: ${file.type}`);
  const bitmap = await createImageBitmap(file);
  try {
    return await encode(bitmap);
  } finally {
    bitmap.close();
  }
}
