import { useEffect, useLayoutEffect, useRef } from "preact/hooks";
import type { Place } from "../calendar/places.ts";
import { local } from "../calendar/places.ts";
import { instant } from "../state.ts";
import { pictureCount, pictureOf } from "../theme/pictures.ts";
import type { Theme } from "../theme/themes.ts";
import { DESIGN_WIDTH, skyDay, skyFrame, skyLook } from "./model.ts";
import { createRenderer, type Renderer, STILL } from "./renderer.ts";

const MAX_DENSITY = 2;

// Browsers allow only a few WebGL canvases on a page, so all the small skies share one and copy their picture from it.
let shared: { canvas: OffscreenCanvas; render: Renderer | null } | null = null;

function sharedRenderer() {
  if (!shared) {
    const canvas = new OffscreenCanvas(1, 1);
    shared = { canvas, render: createRenderer(canvas, pictureOf) };
    canvas.addEventListener("webglcontextlost", () => {
      shared = null;
    });
  }
  return shared;
}

export interface SkyPictureProps {
  theme: Theme;
  place: Place;
  /** The minute of the day it shows, and the day, which is today when left out. */
  minute: number;
  serial?: number | undefined;
  /** The part of the 390 by 430 sky that must be seen: x, y, width and height. It stays centred and on the ground. */
  crop?: readonly [x: number, y: number, width: number, height: number] | undefined;
  moon?: boolean;
}

const WHOLE = [0, 0, 390, 430] as const;

/** Paints a still sky over the first `w` by `h` pixels of a canvas. */
export function paintSky(
  paper: CanvasRenderingContext2D,
  w: number,
  h: number,
  { theme, place, minute, serial, crop = WHOLE, moon = false }: SkyPictureProps,
): void {
  const day = skyDay(serial ?? local(place, instant.peek()).serial, place);
  const frame = skyFrame(day, skyLook(theme, place), minute, null, DESIGN_WIDTH);
  const { canvas: source, render } = sharedRenderer();
  if (!render) {
    const colors = paper.createLinearGradient(0, 0, 0, h);
    colors.addColorStop(0.3, frame.top);
    colors.addColorStop(1, frame.low);
    paper.fillStyle = colors;
    paper.fillRect(0, 0, w, h);
    return;
  }
  const [x, y, width, height] = crop;
  const scale = Math.max(w / width, h / height);
  const left = x + (width - w / scale) / 2;
  if (source.width !== w) source.width = w;
  if (source.height !== h) source.height = h;
  render(frame, { ...STILL, oldLook: frame.look }, { scale, left, bottom: y + height, path: false, moon });
  paper.drawImage(source, 0, 0);
}

/** A small still sky without the sun and its words. It fills the box it is put in. */
export function SkyPicture({ theme, place, minute, serial, crop = WHOLE, moon = false }: SkyPictureProps) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const pictures = theme.art ? pictureCount.value : 0;

  const draw = useRef(() => {});
  draw.current = () => {
    const target = canvas.current;
    if (!target) return;
    const density = Math.min(MAX_DENSITY, devicePixelRatio);
    const [w = 0, h = 0] = [target.clientWidth, target.clientHeight].map((it) => Math.round(it * density));
    const paper = target.getContext("2d");
    if (!w || !h || !paper) return;
    if (target.width !== w) target.width = w;
    if (target.height !== h) target.height = h;
    paintSky(paper, w, h, { theme, place, minute, serial, crop, moon });
  };

  // At once, so that what is laid over the sky never moves before it.
  useLayoutEffect(() => draw.current(), [theme, place, minute, serial, moon, pictures, ...crop]);

  useEffect(() => {
    if (!canvas.current) return;
    const observer = new ResizeObserver(() => draw.current());
    observer.observe(canvas.current);
    return () => observer.disconnect();
  }, []);

  return (
    <span class="sky-picture" aria-hidden="true">
      <canvas ref={canvas} />
    </span>
  );
}
