import { type SunDay, sunDay, type Tithi, tithiAt } from "./astronomy.ts";
import { type Holiday, holidayOn } from "./holidays.ts";
import { KATHMANDU } from "./places.ts";

/** Month lengths minus 29, twelve digits a year, 1975 to 2100 BS. Later years are forecasts. */
const MONTH_TABLE =
  "223321101011232321110012132321110102223222101011223321101011232321110012222322011011223222101011" +
  "223321101011232321110012222322011011223222101011232321101011232321110012222322011011223222101011" +
  "232321110011232321110102223222101011223222101011232321110011232321110102223222101011223222101011" +
  "232321110012132321110102223222101011223321101011232321110012132321110102223222101011223321101011" +
  "232321110012222322011002223222101011223321101011232321110012222322011011223222101011223321101011" +
  "232321110012222322011011223222101011232321101011232321110102222322101011223222101011232321110011" +
  "232321110102222322101011223222101011232321110012132321110102223222101011223231101011232321110012" +
  "132321110102223222101011223321101011232321110012132322011002223222101011223321101011232321110012" +
  "222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110012" +
  "222322101011223222101011232321110011232321110102222322101011223222101011232321110011232321110102" +
  "223222101011223231101011232321110012132321110102223222101011223321101011232321110012222322010102" +
  "223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011" +
  "223222101011232321101011232321110012222322101011223222101011232321110011232321110102222322101011" +
  "223222101011232321110011232321110102223222101011223222101011223221110111232312110111132321110111" +
  "223222101111123312110111132321110111132321110111223222110111123321110111132321110111223221110111" +
  "223222101111123321101011232321110111223222010102223222100111232312101011";

/** Serials are days since 1970-01-01; this is 13 April 1918, 1 Baisakh 1975 BS. */
export const FIRST_DAY: number = Date.UTC(1918, 3, 13) / 86_400_000;
export const MONTH_COUNT: number = MONTH_TABLE.length;
export const FIRST_YEAR = 1975;
export const LAST_YEAR = 2100;
/** The government publishes the calendar one year ahead. Later years are worked out. */
export const LAST_OFFICIAL_YEAR = 2083;

/** First day of every month, plus the day after the last one. */
const monthStarts: number[] = [FIRST_DAY];
let next = FIRST_DAY;
for (const digit of MONTH_TABLE) {
  next += 29 + Number(digit);
  monthStarts.push(next);
}

/** The day after the last one in the table. */
export const END_DAY: number = next;

/** `index` counts months from Baisakh 1975; `MONTH_COUNT` itself gives `END_DAY`. */
export function monthStart(index: number): number {
  const start = monthStarts[index];
  if (start === undefined) throw new RangeError(`no month ${index}`);
  return start;
}

export function monthLength(index: number): number {
  return monthStart(index + 1) - monthStart(index);
}

/** One day. Months are 0 to 11, `weekday` is 0 for Sunday. */
export interface PatroDay {
  readonly serial: number;
  readonly monthIndex: number;
  readonly year: number;
  readonly month: number;
  readonly day: number;
  readonly weekday: number;
  readonly adYear: number;
  readonly adMonth: number;
  readonly adDay: number;
  readonly holiday: Holiday | null;
  /** The sun in Kathmandu. */
  readonly sun: SunDay;
  /** The tithi running at sunrise in Kathmandu. */
  readonly tithi: Tithi;
}

const days = new Map<number, PatroDay>();

/** The day for a serial, or null outside the table. The same object is returned each time. */
export function day(serial: number): PatroDay | null {
  if (!Number.isInteger(serial) || serial < FIRST_DAY || serial >= END_DAY) return null;
  let found = days.get(serial);
  if (!found) {
    found = createDay(serial);
    days.set(serial, found);
  }
  return found;
}

function createDay(serial: number): PatroDay {
  let low = 0;
  let high = MONTH_COUNT;
  while (high - low > 1) {
    const mid = (low + high) >> 1;
    if (monthStart(mid) <= serial) low = mid;
    else high = mid;
  }
  const year = FIRST_YEAR + Math.floor(low / 12);
  const month = low % 12;
  const dayOfMonth = serial - monthStart(low) + 1;
  const ad = new Date(serial * 86_400_000);
  let sun: SunDay | undefined;
  let tithi: Tithi | undefined;
  return {
    serial,
    monthIndex: low,
    year,
    month,
    day: dayOfMonth,
    weekday: ad.getUTCDay(),
    adYear: ad.getUTCFullYear(),
    adMonth: ad.getUTCMonth(),
    adDay: ad.getUTCDate(),
    holiday: holidayOn(year, month, dayOfMonth),
    get sun() {
      sun ??= sunDay(serial, KATHMANDU);
      return sun;
    },
    get tithi() {
      tithi ??= tithiAt(serial, this.sun.rise);
      return tithi;
    },
  };
}

/** Same day of the month `n` BS months away, held inside the month; unchanged if that leaves the table. */
export function addMonthsBs(serial: number, n: number): number {
  const from = day(serial);
  if (!from) return serial;
  const index = from.monthIndex + n;
  if (index < 0 || index >= MONTH_COUNT) return serial;
  return monthStart(index) + Math.min(from.day, monthLength(index)) - 1;
}

/** Same day of the month `n` AD months away, held inside the month; unchanged if that leaves the table. */
export function addMonthsAd(serial: number, n: number): number {
  const from = day(serial);
  if (!from) return serial;
  const total = from.adYear * 12 + from.adMonth + n;
  const year = Math.floor(total / 12);
  // Date.UTC reads the years 0 to 99 as 1900 to 1999, which would land back inside the table.
  if (year < 100) return serial;
  const month = total - year * 12;
  const length = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
  const result = Date.UTC(year, month, Math.min(from.adDay, length)) / 86_400_000;
  return day(result) ? result : serial;
}
