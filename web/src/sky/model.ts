import { altitude, moonAt, type SunDay, sunDay } from "../calendar/astronomy.ts";
import type { Place, Skyline } from "../calendar/places.ts";
import { mix, type SkyKeys, skyColors } from "../calendar/sky.ts";
import type { Art, Theme } from "../theme/themes.ts";
import type { SceneryName } from "./scenery.ts";

// The sky is laid out in the units of design/Sky.dc.html: the picture is 430 high with the horizon at 322, both measured
// from its bottom edge up, so that a taller window shows more sky. Its width follows the window.

export const BOTTOM = 430;
export const HORIZON = 322;
/** The design's own width. The land is drawn for it and stays centred in a wider window. */
export const DESIGN_WIDTH = 390;
export const MOON_RADIUS = 21;
/** How far the sun climbs above the horizon when it is overhead. */
export const SUN_CLIMB = 150;

/** What the land looks like: the skyline of a place, the scenery of a theme, or only hills. */
export type LandShape = Skyline | SceneryName | "plain";

/** What a theme and a place make of the sky together. */
export interface SkyLook {
  /** The same look has the same key, whatever its colours and wherever its picture lies. */
  readonly key: string;
  readonly keys: SkyKeys | null;
  readonly land: LandShape;
  readonly art: Art | null;
}

export function skyLook(theme: Theme, place: Place): SkyLook {
  const land = theme.land === "place" ? place.skyline : theme.land;
  return { key: `${theme.id} ${land}`, keys: theme.palette?.sky ?? null, land, art: theme.art };
}

/** The piece of the sky that a canvas shows. `scale` is pixels per design unit, `left` the unit at its left edge. */
export interface View {
  readonly pixels: number;
  readonly scale: number;
  readonly left: number;
  readonly width: number;
}

const RAD = Math.PI / 180;
const clamp01 = (value: number) => Math.min(1, Math.max(0, value));

export const xAt = (minute: number, width: number) => (minute / 1440) * width;

/** The sun's height on the picture. Below the horizon it sinks at most 40 units. */
export function yAt(sun: SunDay, minute: number): number {
  const height = SUN_CLIMB * Math.sin(altitude(sun, minute) * RAD);
  return height > 0 ? HORIZON - height : HORIZON + 40 * Math.tanh(-height / 40);
}

/** Where the moon is drawn. `e` is its angle from the sun, 0 to 180, `o` how clearly it shows, and two rotations. */
export interface MoonPose {
  readonly x: number;
  readonly y: number;
  readonly e: number;
  readonly o: number;
  readonly face: number;
  readonly tilt: number;
}

const between = (a: number, b: number, k: number) => a + (b - a) * k;
/** The short way round. */
const turn = (a: number, b: number, k: number) => a + (((((b - a + 540) % 360) + 360) % 360) - 180) * k;

export function moonBetween(a: MoonPose, b: MoonPose, k: number): MoonPose {
  return {
    x: between(a.x, b.x, k),
    y: between(a.y, b.y, k),
    e: between(a.e, b.e, k),
    o: between(a.o, b.o, k),
    face: turn(a.face, b.face, k),
    tilt: turn(a.tilt, b.tilt, k),
  };
}

export const litShare = (elongation: number) => (1 - Math.cos(elongation * RAD)) / 2;

/** The tops of the Kathmandu mountains and of the far hills elsewhere, as x and y pairs that follow the shapes in land.ts. */
const MOUNTAIN_TOPS = [
  [-400, 300],
  [-360, 286],
  [-314, 264],
  [-276, 288],
  [-232, 270],
  [-180, 240],
  [-140, 272],
  [-102, 258],
  [-60, 278],
  [-24, 268],
  [0, 254],
  [30, 226],
  [44, 232],
  [56, 218],
  [76, 248],
  [102, 258],
  [136, 224],
  [160, 202],
  [172, 211],
  [182, 204],
  [208, 242],
  [238, 250],
  [272, 224],
  [300, 204],
  [330, 236],
  [356, 244],
  [388, 220],
  [428, 246],
  [478, 226],
  [526, 250],
  [586, 224],
  [646, 254],
  [726, 240],
  [790, 300],
] as const;

const HILL_TOPS = [
  [-400, 290],
  [-309, 282],
  [-210, 282],
  [-122, 266],
  [-40, 266],
  [31, 276],
  [110, 268],
  [190, 252],
  [270, 256],
  [349, 268],
  [420, 260],
  [529, 253],
  [790, 268],
] as const;

function topAt(x: number, tops: readonly (readonly [number, number])[]): number {
  const next = tops.findIndex(([at]) => at > x);
  const a = tops[next - 1];
  const b = tops[next];
  return a && b ? between(a[1], b[1], (x - a[0]) / (b[0] - a[0])) : 300;
}

/** The highest land of the themes. Kathmandu's mountains and the hills elsewhere are followed more closely. */
const LAND_TOPS: Partial<Record<LandShape, number>> = { lali: 248, phewa: 226, saya: 268, dhaka: 240 };

/** 1 for a moon in the open sky, falling to 0 as it comes down to the hills, so that they never cut through it. */
export function moonClearance(x: number, y: number, land: LandShape, width: number): number {
  const mountains = land === "kathmandu";
  const flat = LAND_TOPS[land];
  const landX = x + (DESIGN_WIDTH - width) / 2;
  let room = 99;
  for (let d = -20; d <= 20; d += 4) {
    const edge = y + Math.sqrt(MOON_RADIUS ** 2 - d * d);
    room = Math.min(room, (flat ?? topAt(landX + d, mountains ? MOUNTAIN_TOPS : HILL_TOPS)) - edge);
  }
  const k = clamp01((mountains ? room + 16 : room) / 14);
  return k * k * (3 - 2 * k);
}

/** The real moon: across for its hour angle on the sun's own scale, up for its height. */
export function moonPose(
  day: SkyDay,
  land: LandShape,
  minute: number,
  night: number,
  width: number,
): { pose: MoonPose; percent: number } {
  const { sun, serial, place } = day;
  const moon = moonAt(serial, minute, place);
  const up = Math.sin(moon.altitude * RAD);
  const e = Math.min(moon.elongation, 360 - moon.elongation);
  const visible = moon.lit < 0.012 ? 0 : Math.max(night, e > 50 ? 0.85 : 0);
  const base = land === "kathmandu" ? 268 : 288;
  const x = xAt(sun.noon + moon.hourAngle * 4, width);
  const y = up > 0 ? base - (base - 127) * up ** 0.7 : base - moon.altitude * 5;
  const o = visible * moonClearance(x, y, land, width);
  return { pose: { x, y, e, o, face: moon.face, tilt: moon.tilt }, percent: Math.round(moon.lit * 100) };
}

/** What only changes with the day or the place. */
export interface SkyDay {
  readonly serial: number;
  readonly place: Place;
  readonly sun: SunDay;
}

export const skyDay = (serial: number, place: Place): SkyDay => ({ serial, place, sun: sunDay(serial, place) });

/** Everything that is drawn at one moment. */
export interface SkyFrame {
  readonly day: SkyDay;
  readonly look: SkyLook;
  readonly width: number;
  readonly minute: number;
  readonly isDay: boolean;
  readonly sunX: number;
  readonly sunY: number;
  /** The minute right now in the place, when it is worth showing beside the chosen one. */
  readonly ghost: number | null;
  readonly moon: MoonPose;
  /** Where the moon is heading while it slides to another date. */
  readonly goal: MoonPose;
  readonly percent: number;
  readonly moonSeen: boolean;
  readonly night: number;
  readonly stars: number;
  readonly top: string;
  readonly low: string;
  readonly land: string;
}

/** Another look that is being faded away from. `k` is how far the new one has come in. */
export interface OldLook {
  readonly look: SkyLook;
  readonly k: number;
}

export function skyFrame(
  day: SkyDay,
  look: SkyLook,
  minute: number,
  now: number | null,
  width: number,
  slide: (goal: MoonPose) => MoonPose = (goal) => goal,
  old: OldLook | null = null,
): SkyFrame {
  const { stars: night, ...shades } = skyColors(day.sun, minute, look.keys);
  let colors = shades;
  if (old && old.k < 1 && old.look.keys !== look.keys) {
    const from = skyColors(day.sun, minute, old.look.keys);
    colors = {
      top: mix(from.top, shades.top, old.k),
      low: mix(from.low, shades.low, old.k),
      land: mix(from.land, shades.land, old.k),
    };
  }
  const { pose: goal, percent } = moonPose(day, look.land, minute, night, width);
  const moon = slide(goal);
  const moonSeen = goal.y < 246 && goal.o > 0.3;
  return {
    day,
    look,
    width,
    minute,
    isDay: minute >= day.sun.rise && minute <= day.sun.set,
    sunX: xAt(minute, width),
    sunY: yAt(day.sun, minute),
    ghost: now !== null && Math.abs(now - minute) > 6 ? now : null,
    moon,
    goal,
    percent,
    moonSeen,
    night,
    stars: night * (1 - (moonSeen ? 0.45 * litShare(moon.e) : 0)),
    ...colors,
  };
}

/**
 * Where the time goes: above the sun, or below it when the sun is level with the clocks at the top. Between the two dates
 * it keeps to the gap, which lies further right when the longer Nepali month is on the left. `datesEnd` is where the
 * month names under the big dates end.
 */
export function pillAt(frame: SkyFrame, datesEnd: number, nepaliFirst: boolean): { x: number; y: number } {
  const y = frame.sunY - 55 < datesEnd - 112 ? frame.sunY + 40 : frame.sunY - 40;
  const free = clamp01((y - 15 - datesEnd) / 30);
  const left = between(nepaliFirst ? 198 : 172, 58, free);
  const right = frame.width - between(nepaliFirst ? 170 : 196, 58, free);
  return { x: Math.max(left, Math.min(right, frame.sunX)), y };
}
