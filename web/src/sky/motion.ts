import type { Place } from "../calendar/places.ts";
import type { Theme } from "../theme/themes.ts";
import { ease } from "../ui/motion.ts";
import {
  type MoonPose,
  moonBetween,
  moonClearance,
  type SkyDay,
  type SkyFrame,
  type SkyLook,
  skyDay,
  skyFrame,
  skyLook,
} from "./model.ts";
import type { SkyMotion } from "./renderer.ts";

const GLIDE = 750;
const SLIDE = 700;
const FADE = 700;
/** The sparks start at 220 ms and fly for 900. */
const SPARKS_AT = 220;
const SPARKS = 900;
const POP = 900;
const BOB = 750;

/** What the app wants the sky to show. */
export interface SkyWish {
  readonly theme: Theme;
  readonly place: Place;
  readonly serial: number;
  readonly minute: number;
  /** The minute right now in the place, or null when another day is shown. */
  readonly now: number | null;
  readonly width: number;
}

const share = (time: number, start: number, duration: number) => Math.min(1, Math.max(0, (time - start) / duration));

/** A value along keyframes, eased between each pair as CSS does. */
function keyframes(t: number, times: readonly number[], values: readonly number[]): number {
  const next = times.findIndex((at) => at > t);
  if (next < 1) return 1;
  const [from = 0, to = 1] = [times[next - 1], times[next]];
  const [a = 1, b = 1] = [values[next - 1], values[next]];
  return a + (b - a) * ease.outCubic((t - from) / (to - from));
}

const popAt = (t: number) => keyframes(t, [0, 0.5, 0.72, 0.88, 1], [0.2, 1.24, 0.92, 1.04, 1]);
const bobX = (t: number) => keyframes(t, [0, 0.3, 0.58, 0.8, 1], [1, 1.2, 0.94, 1.03, 1]);
const bobY = (t: number) => keyframes(t, [0, 0.3, 0.58, 0.8, 1], [1, 1.12, 0.98, 1.03, 1]);

/**
 * The sky's own animations. A new place makes the sun glide to its time, a new place or theme makes the land cross over, a new date makes the
 * moon slide through its phases, and a moon that comes into view pops. Everything is worked out from the time of the
 * frame, so it runs the same at any frame rate.
 */
export function createMotion() {
  const never = Number.NEGATIVE_INFINITY;
  let day: SkyDay | null = null;
  let lastMinute = 0;
  let lastMoon: MoonPose | null = null;
  let lastSeen: boolean | null = null;
  let lastGhost = false;

  let fromMinute = 0;
  let glideStart = never;
  let look: SkyLook | null = null;
  let oldLook: SkyLook | null = null;
  let fadeStart = never;
  let fromMoon: MoonPose | null = null;
  let slideStart = never;
  let ghostStart = never;
  let burstStart = never;
  let popping = false;

  return {
    /** The moon bobs when it is pressed. */
    poke(time: number) {
      popping = false;
      burstStart = time;
    },

    /** `still` skips every animation. `busy` says that something is still moving. */
    frame(wish: SkyWish, time: number, still: boolean): { frame: SkyFrame; motion: SkyMotion; busy: boolean } {
      const newPlace = day?.place !== wish.place;
      const newDate = newPlace || day?.serial !== wish.serial;
      if (day && newPlace && !still) {
        fromMinute = lastMinute;
        glideStart = time;
      }
      if (day && newDate && !still) {
        fromMoon = lastMoon;
        slideStart = time;
      }
      if (!day || newDate) day = skyDay(wish.serial, wish.place);
      const newLook = skyLook(wish.theme, wish.place);
      if (look && look.key !== newLook.key && !still) {
        oldLook = look;
        fadeStart = time;
      }
      look = newLook;
      const fade = share(time, fadeStart, FADE);
      const from = fade < 1 ? oldLook : null;

      const glide = ease.outCubic(share(time, glideStart, GLIDE));
      const minute = fromMinute + (wish.minute - fromMinute) * glide;
      const slide = ease.outCubic(share(time, slideStart, SLIDE));
      const slideMoon = (goal: MoonPose) => {
        if (slide >= 1 || !fromMoon) return goal;
        const moon = moonBetween(fromMoon, goal, slide);
        return { ...moon, o: Math.min(moon.o, moonClearance(moon.x, moon.y, newLook.land, wish.width)) };
      };
      const old = from && { look: from, k: fade };
      const frame = skyFrame(day, look, minute, wish.now, wish.width, slideMoon, old);
      lastMinute = minute;
      lastMoon = frame.moon;

      if (!still && frame.moonSeen && (!lastSeen || newDate)) {
        popping = !lastSeen;
        burstStart = time;
      }
      lastSeen = frame.moonSeen;
      if (frame.ghost !== null && !lastGhost && !still) ghostStart = time;
      lastGhost = frame.ghost !== null;

      const burst = time - burstStart;
      const t = burst / (popping ? POP : BOB);
      const flight = (burst - SPARKS_AT) / SPARKS;
      return {
        frame,
        motion: {
          seconds: still ? 0 : (time / 1000) % 3600,
          oldLook: from ?? look,
          fade,
          ghost: ease.outCubic(share(time, ghostStart, FADE)),
          moonScale: t >= 1 ? [1, 1] : popping ? [popAt(t), popAt(t)] : [bobX(t), bobY(t)],
          spark: flight > 0 && flight < 1 ? flight : -1,
        },
        busy: time - Math.max(glideStart, slideStart, ghostStart, fadeStart) < GLIDE || burst < SPARKS_AT + SPARKS,
      };
    },
  };
}
