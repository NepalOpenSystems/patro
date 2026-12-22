import { tithiAt } from "../calendar/astronomy.ts";
import type { PatroDay } from "../calendar/calendar.ts";
import { clock, type Language, tithiName } from "../calendar/names.ts";
import { KATHMANDU, local, type Place } from "../calendar/places.ts";

/** Nepal time is UTC+5:45. The engine gives tithis in it for every year. */
const NEPAL_OFFSET = 345;

/** A tithi with its start and end in minutes since the Unix epoch. */
export interface TithiSpan {
  readonly index: number;
  readonly start: number;
  readonly end: number;
}

const span = (serial: number, tithi: { index: number; start: number; end: number }): TithiSpan => {
  const midnight = serial * 1440 - NEPAL_OFFSET;
  return { index: tithi.index, start: midnight + tithi.start, end: midnight + tithi.end };
};

/** The tithi that names a day: the one running at sunrise in Kathmandu. */
export const tithiOfDay = (day: PatroDay): TithiSpan => span(day.serial, day.tithi);

/** The tithi running at an instant. */
export function tithiRunning(instant: number): TithiSpan {
  const { serial, minute } = local(KATHMANDU, instant);
  return span(serial, tithiAt(serial, minute));
}

/** The moon's angle from the sun, taking the tithi's twelve degrees as passing evenly. Close enough to draw it. */
export function elongationIn({ index, start, end }: TithiSpan, instant: number): number {
  const share = (instant - start) / (end - start);
  return (index + Math.min(0.999, Math.max(0, share))) * 12;
}

/** When the tithi ends on the place's own clock, and what comes next. `serial` is the day the person is looking at. */
export function untilText(tithi: TithiSpan, place: Place, serial: number, language: Language): string {
  const end = local(place, tithi.end);
  const time = clock(end.minute, language);
  const next = tithiName((tithi.index + 1) % 30, language);
  const days = end.serial - serial;
  if (language === "ne") {
    const before = days > 0 ? "भोलि " : days < 0 ? "अघिल्लो दिन " : "";
    return `${before}${time} सम्म, त्यसपछि ${next}`;
  }
  const after = days > 0 ? " tomorrow" : days < 0 ? " the day before" : "";
  return `Until ${time}${after}, then ${next}`;
}
