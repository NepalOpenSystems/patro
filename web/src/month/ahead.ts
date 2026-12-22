import { day as dayOf, type PatroDay } from "../calendar/calendar.ts";
import { adMonthShort, type Language, MONTHS, number } from "../calendar/names.ts";

const TITHI_DAYS = 45;
const HOLIDAY_DAYS = 200;

/** Ekadashi, Purnima and Aunsi. */
const KEY_TITHIS = [[10, 25], [14], [29]];

/** A day that is coming up, and how many days away it is. */
export interface Ahead {
  readonly day: PatroDay;
  readonly days: number;
}

function firstAfter(serial: number, within: number, wanted: (day: PatroDay) => boolean): Ahead | null {
  for (let days = 1; days < within; days++) {
    const day = dayOf(serial + days);
    if (day && wanted(day)) return { day, days };
  }
  return null;
}

/** The next of each key tithi, nearest first. */
export function nextTithis(serial: number): Ahead[] {
  return KEY_TITHIS.map((wanted) => firstAfter(serial, TITHI_DAYS, (day) => wanted.includes(day.tithi.index)))
    .filter((it) => it !== null)
    .sort((a, b) => a.days - b.days);
}

/** The next holidays. One that lasts several days counts once. */
export function nextHolidays(serial: number, count: number): Ahead[] {
  const found: Ahead[] = [];
  let last = dayOf(serial)?.holiday?.en;
  for (let days = 1; days < HOLIDAY_DAYS && found.length < count; days++) {
    const day = dayOf(serial + days);
    const name = day?.holiday?.en;
    if (day && name && name !== last) found.push({ day, days });
    last = name;
  }
  return found;
}

export function inDays(days: number, language: Language): string {
  if (language === "ne") return days === 1 ? "भोलि" : `${number(days, "ne")} दिनमा`;
  return days === 1 ? "Tomorrow" : `In ${days} days`;
}

/** The day in the main calendar, then in the other one. */
export function bothDates(day: PatroDay, language: Language, showSecondDate: boolean): string {
  const nepali = `${number(day.day, "ne")} ${MONTHS.ne[day.month]}`;
  const english = `${day.adDay} ${adMonthShort(day.adMonth)}`;
  const [first, second] = language === "ne" ? [nepali, english] : [english, nepali];
  return showSecondDate ? `${first}, ${second}` : first;
}
