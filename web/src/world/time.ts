import { type Language, number } from "../calendar/names.ts";

export const HOUR = 60;
export const QUARTER = 15;

/** Within this many minutes of now, a drag settles on now. */
const HOLD = 10;

/**
 * The shift for a drag to `shift`: the home clock, which would read `minute` there, lands on a quarter hour.
 * Near now it is simply now.
 */
export function dragged(shift: number, minute: number): number {
  return Math.abs(shift) < HOLD ? 0 : shift + Math.round(minute / QUARTER) * QUARTER - minute;
}

/**
 * The shift one arrow key away, on the next quarter hour of the home clock. Unlike a drag it does not settle on now,
 * or a key could never leave it.
 */
export function quarterStep(shift: number, minute: number, by: -1 | 1): number {
  // The clock carries fractions of a second; without rounding, a quarter could count as not yet reached.
  const at = Math.round(minute * 1000) / 1000;
  const quarters = by > 0 ? Math.floor(at / QUARTER) + 1 : Math.ceil(at / QUARTER) - 1;
  const next = shift + quarters * QUARTER - minute;
  return Math.abs(next) < 0.5 ? 0 : next;
}

/** Where the hour buttons are heading, so that quick presses add up while the sky is still on its way. */
export function hourSteps(clock: () => number = () => performance.now()) {
  let target = 0;
  let pressedAt = -Infinity;
  return {
    next(shift: number, by: number): number {
      const time = clock();
      target = (time - pressedAt < 900 ? target : shift) + by;
      pressedAt = time;
      return target;
    },
    forget(): void {
      pressedAt = -Infinity;
    },
  };
}

/** A length of time in words, empty for none. */
export function duration(minutes: number, lang: Language): string {
  const total = Math.round(Math.abs(minutes));
  const hours = Math.floor(total / HOUR);
  const rest = total % HOUR;
  const h = hours ? `${number(hours, lang)} ${lang === "ne" ? "घण्टा" : "h"}` : "";
  const m = rest ? `${number(rest, lang)} ${lang === "ne" ? "मिनेट" : "min"}` : "";
  return `${h} ${m}`.trim();
}
