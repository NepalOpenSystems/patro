import { moonAt, moonNight, moonPath, sunDay } from "../calendar/astronomy.ts";
import type { Place } from "../calendar/places.ts";
import { mix } from "../calendar/sky.ts";

/** A strip as the design draws it: it is as wide as one day of sky. */
export const WIDTH = 342;
export const HEIGHT = 62;
export const MIDDLE = WIDTH / 2;

export const tileX = (minute: number) => (minute / 1440) * WIDTH;

/** The same scatter on every day, from a fixed seed. */
const STARS = (() => {
  let seed = 5;
  const random = () => {
    seed = (seed * 16807) % 2147483647;
    return seed / 2147483647;
  };
  return Array.from({ length: 66 }, (_, i) => ({ minute: ((i + random()) * 1440) / 66, y: 4 + random() * 34 }));
})();

/**
 * One local day of sky at one place: everything that stays put while the time is dragged, in strip units.
 * Dragging only slides it, moves the sun and recolours the land.
 */
export function skyDay(place: Place, serial: number) {
  const sun = sunDay(serial, place);
  const horizon = Math.cos(((sun.rise - sun.noon) / 720) * Math.PI);

  /** How light the sky is at a local minute, 0 at night to 1 by day. */
  const light = (minute: number) => {
    const fromNoon = Math.abs(((((minute - sun.noon + 720) % 1440) + 1440) % 1440) - 720);
    const x = Math.max(0, Math.min(1, ((sun.set - sun.rise) / 2 - fromNoon) / 330 + 0.5));
    return x * x * (3 - 2 * x);
  };

  /** Where the sun rides in the strip at a local minute. */
  const height = (minute: number) => {
    const k = Math.cos(((minute - sun.noon) / 720) * Math.PI) - horizon;
    return k > 0 ? 45 - 30 * (k / (1 - horizon)) ** 0.8 : 45 + 9 * (-k / (1 + horizon)) ** 0.6;
  };

  // Three groups, so that they can twinkle apart.
  const stars = [0, 1, 2].map((group) =>
    STARS.filter((star, i) => i % 3 === group && light(star.minute) < 0.12)
      .map((star) => `M${tileX(star.minute).toFixed(1)} ${star.y.toFixed(1)}h.01`)
      .join(""),
  );

  const arc = Array.from({ length: 31 }, (_, i) => {
    const minute = sun.rise + ((sun.set - sun.rise) * i) / 30;
    return `${tileX(minute).toFixed(1)} ${height(minute).toFixed(1)}`;
  }).join("L");

  const moonMinute = moonNight(serial, place);
  let moon = null;
  if (moonMinute !== null) {
    const { altitude, elongation, lit, face } = moonAt(serial, moonMinute, place);
    moon = {
      x: tileX(moonMinute),
      y: 30 - 14 * Math.sin((Math.max(0, altitude) * Math.PI) / 180),
      face,
      halo: 0.14 * lit * lit,
      // Always drawn waxing: `face` turns it the way it really looks.
      shape: moonPath(Math.max(0.5, Math.min(179.9, elongation, 360 - elongation)), 7.5),
    };
  }

  return {
    rise: sun.rise,
    set: sun.set,
    noon: sun.noon,
    light,
    height,
    stars,
    arc: `M${arc}`,
    moon,
    gradient: Array.from(
      { length: 49 },
      (_, i) => `${mix("#24386F", "#7DBBEF", light(i * 30))} ${((i / 48) * 100).toFixed(2)}%`,
    ).join(","),
  };
}

export type SkyDay = ReturnType<typeof skyDay>;

/** The last few days asked for, so that dragging back and forth over midnight computes nothing twice. */
export function skyDays(place: Place): (serial: number) => SkyDay {
  const days = new Map<number, SkyDay>();
  return (serial) => {
    let found = days.get(serial);
    if (!found) {
      found = skyDay(place, serial);
      days.set(serial, found);
      const oldest = days.keys().next();
      if (days.size > 6 && !oldest.done) days.delete(oldest.value);
    }
    return found;
  };
}

/** Where the mark for the real now stands, and whether its words go to the left of it. */
export function ghost(shift: number): { x: number; before: boolean } {
  const x = Math.max(9, Math.min(WIDTH - 9, MIDDLE - (shift / 1440) * WIDTH));
  // The words take the side of the line that keeps them clear of the middle line and the edges.
  return { x, before: x < MIDDLE === Math.abs(x - MIDDLE) < 86 };
}
