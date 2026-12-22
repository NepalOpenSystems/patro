import { day as dayOf, monthLength, monthStart, type PatroDay } from "../calendar/calendar.ts";
import { AD_MONTHS, adMonthShort, isKeyTithi, type Language, MONTHS, number, tithiName } from "../calendar/names.ts";

/** What a cell shows, whichever day is chosen. */
export interface Cell {
  readonly serial: number;
  readonly big: string;
  readonly small: string;
  /** The English month, above the first of it. */
  readonly monthTag: string;
  readonly tithi: string;
  readonly keyTithi: boolean;
  readonly dayOff: boolean;
  readonly holiday: boolean;
  readonly inMonth: boolean;
  readonly label: string;
}

export interface CellOptions {
  readonly language: Language;
  readonly showTithi: boolean;
  readonly showHolidays: boolean;
  readonly showSecondDate: boolean;
}

/** The first day of the grid: the Sunday on or before the first of the month. */
export function gridStart(monthIndex: number): number {
  const first = monthStart(monthIndex);
  return first - (dayOf(first)?.weekday ?? 0);
}

/** The weeks of a month, from Sunday. Null is a day outside the calendar table. */
export function monthCells(monthIndex: number, options: CellOptions): (Cell | null)[][] {
  const start = gridStart(monthIndex);
  const rows = Math.ceil((monthStart(monthIndex) - start + monthLength(monthIndex)) / 7);
  return Array.from({ length: rows }, (_, row) =>
    Array.from({ length: 7 }, (_, column) => {
      const day = dayOf(start + row * 7 + column);
      return day && createCell(day, day.monthIndex === monthIndex, options);
    }),
  );
}

function createCell(day: PatroDay, inMonth: boolean, options: CellOptions): Cell {
  const { language, showTithi, showHolidays, showSecondDate } = options;
  const nepali = language === "ne";
  const nepaliDay = number(day.day, "ne");
  const englishDay = String(day.adDay);
  const holiday = showHolidays ? day.holiday : null;
  const tithi = showTithi ? tithiName(day.tithi.index, language) : "";
  return {
    serial: day.serial,
    big: nepali ? nepaliDay : englishDay,
    small: showSecondDate ? (nepali ? englishDay : nepaliDay) : "",
    monthTag: showSecondDate && nepali && day.adDay === 1 ? adMonthShort(day.adMonth) : "",
    tithi,
    keyTithi: showTithi && isKeyTithi(day.tithi.index),
    dayOff: day.weekday === 6 || holiday !== null,
    holiday: holiday !== null,
    inMonth,
    label: [
      `${number(day.day, language)} ${MONTHS[language][day.month]}`,
      `${englishDay} ${AD_MONTHS[day.adMonth]}`,
      tithi,
      holiday?.[language],
    ]
      .filter(Boolean)
      .join(", "),
  };
}

/** The months a BS month runs over, such as "Apr – May 2026". */
export function adSpan(monthIndex: number): string {
  const start = monthStart(monthIndex);
  const first = dayOf(start);
  const last = dayOf(start + monthLength(monthIndex) - 1);
  if (!first || !last) return "";
  const firstYear = first.adYear === last.adYear ? "" : ` ${first.adYear}`;
  return `${adMonthShort(first.adMonth)}${firstYear} – ${adMonthShort(last.adMonth)} ${last.adYear}`;
}
