import type { SunDay } from "./astronomy.ts";

/** `stars` is how visible the stars are, 0 to 1. */
export interface SkyColors {
  readonly top: string;
  readonly low: string;
  readonly land: string;
  readonly stars: number;
}

interface Key {
  readonly minute: number;
  readonly top: string;
  readonly low: string;
  readonly land: string;
}

type Keys = readonly [Key, Key, Key, Key, Key];

function key(minute: number, top: string, low: string, land: string): Key {
  return { minute, top, low, land };
}

// Minutes from sunrise (first half of the day) or to sunset (second half).
const DAWN: Keys = [
  key(-95, "#0A1436", "#1C2C5E", "#101B40"),
  key(-35, "#1B2C66", "#8E6A8C", "#1A2450"),
  key(4, "#22559A", "#FFC08A", "#1F3562"),
  key(70, "#1A65AE", "#BFE0F0", "#1F4A72"),
  key(200, "#1762B0", "#A9D8F2", "#1D4F78"),
];

const DUSK: Keys = [
  key(-95, "#0A1436", "#1C2C5E", "#101B40"),
  key(-35, "#1D2558", "#A05C7C", "#191F48"),
  key(4, "#2A4488", "#FF9C66", "#22305E"),
  key(70, "#1D5CA4", "#FFDDA6", "#24476C"),
  key(200, "#1762B0", "#A9D8F2", "#1D4F78"),
];

/** The top, the bottom and the land at the five keys, for a theme with its own sky. It is the same at dawn and dusk. */
export type SkyKeys = readonly [SkyKey, SkyKey, SkyKey, SkyKey, SkyKey];
type SkyKey = readonly [top: string, low: string, land: string];

/** Blends two `#rrggbb` colours; `t` is 0 for `a` and 1 for `b`. */
export function mix(a: string, b: string, t: number): string {
  let out = "#";
  for (let i = 1; i < 7; i += 2) {
    const x = Number.parseInt(a.slice(i, i + 2), 16);
    const y = Number.parseInt(b.slice(i, i + 2), 16);
    out += Math.round(x + (y - x) * t)
      .toString(16)
      .padStart(2, "0");
  }
  return out;
}

const themeKeys = new WeakMap<SkyKeys, Keys>();

function keysOf(own: SkyKeys): Keys {
  let keys = themeKeys.get(own);
  if (!keys) {
    const [a, b, c, d, e] = own;
    keys = [key(-95, ...a), key(-35, ...b), key(4, ...c), key(70, ...d), key(200, ...e)];
    themeKeys.set(own, keys);
  }
  return keys;
}

export function skyColors(sun: SunDay, minute: number, own: SkyKeys | null = null): SkyColors {
  const morning = minute < sun.noon;
  const keys = own ? keysOf(own) : morning ? DAWN : DUSK;
  const [first, second, third, fourth, last] = keys;
  const x = Math.max(first.minute, Math.min(last.minute, morning ? minute - sun.rise : sun.set - minute));
  let from = first;
  let to = second;
  for (const following of [third, fourth, last]) {
    if (x <= to.minute) break;
    from = to;
    to = following;
  }
  const t = (x - from.minute) / (to.minute - from.minute);
  return {
    top: mix(from.top, to.top, t),
    low: mix(from.low, to.low, t),
    land: mix(from.land, to.land, t),
    stars: Math.max(0, Math.min(1, (-20 - x) / 60)),
  };
}
