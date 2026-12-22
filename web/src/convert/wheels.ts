import {
  addMonthsAd,
  day as dayOf,
  END_DAY,
  FIRST_DAY,
  FIRST_YEAR,
  LAST_YEAR,
  monthLength,
  monthStart,
  type PatroDay,
} from "../calendar/calendar.ts";
import { AD_MONTHS, digits, type Language, MONTHS, number } from "../calendar/names.ts";

/** One wheel of the converter. */
export type Field = "bsDay" | "bsMonth" | "bsYear" | "adDay" | "adMonth" | "adYear";

interface Bounds {
  readonly min: number;
  readonly max: number;
}

const clamp = (value: number, low: number, high: number) => Math.min(high, Math.max(low, value));
const serialAd = (year: number, month: number, date: number) => Date.UTC(year, month, date) / 86_400_000;
const adLength = (year: number, month: number) => new Date(Date.UTC(year, month + 1, 0)).getUTCDate();

// The table starts and ends part way through an English year, so the English wheels are shorter there.
const first = new Date(FIRST_DAY * 86_400_000);
const last = new Date((END_DAY - 1) * 86_400_000);
const atStart = (year: number) => year === first.getUTCFullYear();
const atEnd = (year: number) => year === last.getUTCFullYear();

/** The numbers a wheel offers while `day` is shown. Months count from 0. */
export function bounds(day: PatroDay, field: Field): Bounds {
  const { adYear, adMonth } = day;
  switch (field) {
    case "bsDay":
      return { min: 1, max: monthLength(day.monthIndex) };
    case "bsMonth":
      return { min: 0, max: 11 };
    case "bsYear":
      return { min: FIRST_YEAR, max: LAST_YEAR };
    case "adDay":
      return {
        min: atStart(adYear) && adMonth === first.getUTCMonth() ? first.getUTCDate() : 1,
        max: atEnd(adYear) && adMonth === last.getUTCMonth() ? last.getUTCDate() : adLength(adYear, adMonth),
      };
    case "adMonth":
      return { min: atStart(adYear) ? first.getUTCMonth() : 0, max: atEnd(adYear) ? last.getUTCMonth() : 11 };
    case "adYear":
      return { min: first.getUTCFullYear(), max: last.getUTCFullYear() };
  }
}

export function current(day: PatroDay, field: Field): number {
  const values = {
    bsDay: day.day,
    bsMonth: day.month,
    bsYear: day.year,
    adDay: day.adDay,
    adMonth: day.adMonth,
    adYear: day.adYear,
  };
  return values[field];
}

/** What a wheel writes for a value. */
export function label(field: Field, value: number, lang: Language): string {
  if (field === "bsMonth") return MONTHS[lang][value] ?? "";
  if (field === "adMonth") return AD_MONTHS[value] ?? "";
  return field.startsWith("bs") ? number(value, lang) : String(value);
}

/** The day `from` becomes when one wheel shows `value`. The day of the month is held inside the new month. */
export function pick(from: number, field: Field, value: number): number {
  const day = dayOf(from);
  if (!day) return from;
  const { min, max } = bounds(day, field);
  const to = clamp(value, min, max);
  if (field === "bsDay") return from + to - day.day;
  if (field === "adDay") return from + to - day.adDay;
  if (field === "bsMonth" || field === "bsYear") {
    const year = field === "bsYear" ? to : day.year;
    const month = field === "bsMonth" ? to : day.month;
    const index = (year - FIRST_YEAR) * 12 + month;
    return monthStart(index) + Math.min(day.day, monthLength(index)) - 1;
  }
  const year = field === "adYear" ? to : day.adYear;
  const month = field === "adMonth" ? to : day.adMonth;
  return clamp(serialAd(year, month, Math.min(day.adDay, adLength(year, month))), FIRST_DAY, END_DAY - 1);
}

/** The leading digits, Latin or Devanagari. */
function parse(input: string): number | null {
  const found = /^[0-9०-९]+/.exec(input.trim());
  if (!found) return null;
  return Number(found[0].replace(/[०-९]/g, (c) => String(c.charCodeAt(0) - 0x0966)));
}

/** The day a typed number stands for, or null while it is not a valid one. */
export function typed(day: PatroDay, field: Field, input: string): number | null {
  const value = parse(input);
  if (value === null) return null;
  const { min, max } = bounds(day, field);
  if (value < min || value > max) return null;
  if (field !== "adYear") return pick(day.serial, field, value);
  // Unlike a wheel, typing never moves to another date to stay inside the table.
  const serial = addMonthsAd(day.serial, 12 * (value - day.adYear));
  return dayOf(serial)?.adYear === value ? serial : null;
}

/** How far the chosen day is from today. */
export function distance(days: number, lang: Language): string {
  if (days === 0) return lang === "ne" ? "आज" : "Today";
  const count = Math.abs(days).toLocaleString("en-US");
  if (lang === "ne") return `आजभन्दा ${digits(count)} दिन ${days > 0 ? "पछि" : "अघि"}`;
  return `${count} day${Math.abs(days) > 1 ? "s" : ""} ${days > 0 ? "from now" : "ago"}`;
}
