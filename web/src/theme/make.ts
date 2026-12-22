import type { Art } from "./themes.ts";

// The arithmetic of making a theme: where a picture may stand, and which colours it holds.

/** The part of the 390 by 430 sky that the maker shows. */
export const STAGE_WIDTH = 390;
export const STAGE_HEIGHT = 408;
const MIDDLE = STAGE_WIDTH / 2;
const GROUND = 336;

export const SMALLEST = 40;
export const LARGEST = 620;
/** So much of a picture always stays on the stage, so that it can be reached again. */
const REACHABLE = 30;

const clamp = (value: number, low: number, high: number) => Math.min(high, Math.max(low, value));

/** Changes where a picture stands without letting it get lost. `ratio` is its width over its height. */
export function moved(art: Art, change: Partial<Art>, ratio: number): Art {
  const next = { ...art, ...change };
  const width = clamp(next.width, SMALLEST, LARGEST);
  const height = width / ratio;
  return {
    ...next,
    width,
    x: clamp(next.x, REACHABLE - width / 2, STAGE_WIDTH - REACHABLE + width / 2),
    y: clamp(next.y, 10 + REACHABLE - height / 2, STAGE_HEIGHT + 2 - REACHABLE + height / 2),
  };
}

/** Where a new picture goes: a photo fills the width with soft edges, a cut-out stands on the ground. */
export function placed(picture: string, ratio: number, isCutOut: boolean): Art {
  const width = clamp(isCutOut ? Math.min(220, 200 * ratio) : Math.max(390, 230 * ratio), SMALLEST, LARGEST);
  const half = width / ratio / 2;
  const y = isCutOut ? GROUND - half : Math.max(STAGE_HEIGHT - half, 200);
  return { picture, x: MIDDLE, y, width, front: true, soft: !isCutOut };
}

/** Pulls to the middle when close to it. */
export const snapped = (x: number) => (Math.abs(x - MIDDLE) < 6 ? MIDDLE : x);
export const CENTRE = MIDDLE;

const BINS = 24;
const apart = (a: number, b: number) => Math.abs(((((a - b + 540) % 360) + 360) % 360) - 180);

/** The three strongest hues, well apart from each other, and how much of the picture is clear. */
export function readColors(pixels: Uint8ClampedArray): { hues: number[]; clear: number } {
  const strength = new Array<number>(BINS).fill(0);
  let clear = 0;
  for (let i = 0; i < pixels.length; i += 4) {
    const [r = 0, g = 0, b = 0, alpha = 0] = pixels.subarray(i, i + 4);
    if (alpha < 40) {
      clear++;
      continue;
    }
    const most = Math.max(r, g, b);
    const range = most - Math.min(r, g, b);
    if (range < 30) continue; // Grey has no hue worth taking.
    const sixth = most === r ? ((g - b) / range + 6) % 6 : most === g ? (b - r) / range + 2 : (r - g) / range + 4;
    const bin = Math.floor((sixth / 6) * BINS) % BINS;
    strength[bin] = (strength[bin] ?? 0) + range;
  }
  const hues: number[] = [];
  const ranked = strength.map((value, bin) => ({ value, hue: (bin * 360) / BINS + 7 }));
  for (const { value, hue } of ranked.sort((a, b) => b.value - a.value)) {
    if (value > 0 && hues.length < 3 && hues.every((it) => apart(it, hue) >= 30)) hues.push(hue);
  }
  return { hues, clear: (clear * 4) / pixels.length };
}
