import type { Skyline } from "../calendar/places.ts";
import { DESIGN_WIDTH, HORIZON, type LandShape, type View } from "./model.ts";
import { type SceneryName, sceneryOf } from "./scenery.ts";

// The land from design/Sky.dc.html, drawn once per window size and place as masks for the shader to colour.

/** The part of the picture that holds land, in design units. */
export const LAND_TOP = 200;
export const LAND_HEIGHT = 148;
/** The part that holds what stands on the ground in a theme, painted in its own colours. */
export const FRONT_TOP = 240;
export const FRONT_HEIGHT = 190;

const MOUNTAINS =
  "M-400 324V300l40-14 46-22 38 24 44-18 52-30 40 32 38-14 42 20 36-10 24-14 30-28 14 6 12-14 20 30 26 10 " +
  "34-34 24-22 12 9 10-7 26 38 30 8 34-26 28-20 30 32 26 8 32-24 40 26 50-20 48 24 60-26 60 30 80-14 64 60V324z";
const SNOW_SHADE =
  "M66 258l20 30 26 10-30 26H40l24-34zM182 242l26 38 30 8-22 36h-60l28-40-4-18zM290 242l30 32 26 8-10 42h-60l20-46z";
const FAR_HILLS = "M-400 324v-34c60-20 120 2 190-8s110-28 170-16 80 14 150 2 90-26 160-12 90 16 150 4 110-10 370 8v56z";
const HILL =
  "M-400 324v-14c80-18 130 6 200-6s120-16 190-2 70-18 130-14 70 18 130 8 80-22 140-8 90 12 150 0 120-8 250 6v30z";

/** What stands on the left and on the right. They keep to their own edge of the window. */
const TOWNS: Readonly<Record<Skyline, readonly [left: string, right: string]>> = {
  kathmandu: [
    "M20 324v-10h52v10zM27 314v-9h38v9zM18 306l12-9h32l12 9zM33 298v-8h26v8zM25 291l11-8h20l11 8z" +
      "M38 284v-7h16v7zM31 278l9-7h12l9 7zM45 272v-11h2v11z",
    "M318 324v-7h58v7zM325 317c0-22 44-22 44 0zM339 301v-9h16v9zM340 292l7-22 7 22zM346 271v-9h2v9z",
  ],
  sydney: [
    "M8 324v-9h84v9zM14 316c1-16 9-27 22-33 3 13 1 25-6 33zM32 316c2-23 14-37 31-43 3 18 0 33-10 43z" +
      "M56 316c2-17 10-27 23-32 3 13 1 24-6 32z",
    "M250 324C276 254 356 254 382 324h-7C351 264 281 264 257 324zM240 307h150v5H240zM246 294h9v32h-9z" +
      "M377 294h9v32h-9z" +
      // The cables, as thin bars.
      "M271.2 285h1.6v24h-1.6zM284.2 275h1.6v34h-1.6zM297.200 270h1.6v39h-1.6zM310.200 267h1.6v42h-1.6z" +
      "M323.200 267h1.6v42h-1.6zM336.200 270h1.6v39h-1.6zM349.200 276h1.6v33h-1.6zM361.200 286h1.6v23h-1.6z",
  ],
  gulf: [
    "M24 324v-30c18 3 27 14 29 30zM22 324v-52h2.500v52zM58 324v-22h12v22zM74 324v-34h9v34z",
    "M322 324v-14l4-4v-20l4-5v-19l3-5v-17l1.500-14 1.500 14v17l3 5v19l4 5v20l4 4v14z" +
      "M356 324v-26h11v26zM371 324v-16h12v16zM304 324v-15h11v15z",
  ],
  city: [
    "M8 324v-22h12v22zM23 324v-38h13v38zM39 324v-29l7-8 7 8v29zM56 324v-19h14v19zM73 324v-30h9v30z",
    "M312 324v-20h12v20zM327 324v-36h11v36zM341 324v-48h4v-8h2v8h4v48zM355 324v-31h12v31zM370 324v-18h13v18z",
  ],
};

const isTown = (shape: LandShape): shape is Skyline => shape in TOWNS;
export const isScenery = (shape: LandShape): shape is SceneryName => !isTown(shape) && shape !== "plain";

type Mask = readonly [color: string, path: string, shift: number];

function canvasFor(view: View, height: number, alpha: boolean) {
  const canvas = new OffscreenCanvas(Math.max(1, view.pixels), Math.max(1, Math.round(height * view.scale)));
  return { canvas, context: canvas.getContext("2d", { alpha }) };
}

/** Draws masks into one picture, each in its own colour channel. */
function draw(view: View, masks: readonly Mask[]): OffscreenCanvas {
  const { canvas, context } = canvasFor(view, LAND_HEIGHT, false);
  if (!context) return canvas;
  const { scale, left } = view;
  context.globalCompositeOperation = "lighter";
  for (const [color, path, shift] of masks) {
    context.setTransform(scale, 0, 0, scale, (shift - left) * scale, -LAND_TOP * scale);
    context.fillStyle = color;
    context.fill(new Path2D(path));
  }
  return canvas;
}

export const middleOf = (width: number) => (width - DESIGN_WIDTH) / 2;

const CHANNELS = ["#f00", "#0f0", "#00f"];

/** Up to three masks. The colours that belong to them are in renderer.ts. */
export function drawBack(shape: LandShape, view: View): OffscreenCanvas {
  const shift = middleOf(view.width);
  if (isScenery(shape)) {
    const { back, glow } = sceneryOf(shape);
    const masks = back.map((path, i): Mask => [CHANNELS[i] ?? "", path, shift]);
    if (glow) masks.push(["#00f", glow.light, shift], ["#003", glow.shine, shift]);
    return draw(view, masks);
  }
  if (shape === "plain") return draw(view, [["#f00", FAR_HILLS, shift]]);
  const mountains = shape === "kathmandu";
  const [left, right] = TOWNS[shape];
  return draw(view, [
    ["#f00", mountains ? MOUNTAINS : FAR_HILLS, shift],
    ["#0f0", mountains ? SNOW_SHADE : "", shift],
    ["#00f", left, 0],
    ["#00f", right, view.width - DESIGN_WIDTH],
  ]);
}

/** Red: the near hill, which every place has. Green: the ground. */
export function drawHill(view: View): OffscreenCanvas {
  const ground = `M-2000 ${HORIZON}H4000V330H-2000z`;
  return draw(view, [
    ["#f00", HILL, middleOf(view.width)],
    ["#0f0", ground, 0],
  ]);
}

/** What stands on the ground in a theme, in its own colours. */
export function drawFront(name: SceneryName, view: View): OffscreenCanvas {
  const { canvas, context } = canvasFor(view, FRONT_HEIGHT, true);
  if (!context) return canvas;
  const { scale, left, width } = view;
  context.setTransform(scale, 0, 0, scale, (middleOf(width) - left) * scale, -FRONT_TOP * scale);
  for (const { path, color, opacity = 1 } of sceneryOf(name).front) {
    context.fillStyle = color;
    context.globalAlpha = opacity;
    context.fill(new Path2D(path));
  }
  return canvas;
}
