import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { altitude, moonAt, moonNight, moonTimes, sunDay, tithiAt } from "./astronomy.ts";
import { day, END_DAY, FIRST_DAY, MONTH_COUNT, monthStart } from "./calendar.ts";
import { local, type Place, placeById } from "./places.ts";
import { skyColors } from "./sky.ts";

const DEGREES = 1e-6;
const MINUTES = 1e-4;

/** Row formats are documented in core/reference/generate-vectors.mjs. */
function vectors<T>(name: string): T {
  return JSON.parse(readFileSync(join(import.meta.dirname, "../../../core/test-vectors", name), "utf8")) as T;
}

function place(id: string): Place {
  const found = placeById(id);
  if (!found) throw new Error(`unknown place ${id}`);
  return found;
}

/** Collects differences so that a whole file is checked with one assertion. */
class Mismatches {
  readonly found: string[] = [];

  exact(label: string, expected: unknown, actual: unknown): void {
    if (expected !== actual) this.add(label, expected, actual);
  }

  /** `null` must match `null`; numbers must be within `tolerance`. */
  close(label: string, expected: number | null, actual: number | null, tolerance: number): void {
    if (expected === null || actual === null) this.exact(label, expected, actual);
    else if (!(Math.abs(expected - actual) <= tolerance)) this.add(label, expected, actual);
  }

  private add(label: string, expected: unknown, actual: unknown): void {
    this.found.push(`${label}: expected ${String(expected)}, got ${String(actual)}`);
  }

  verify(rows: readonly unknown[]): void {
    expect(rows.length, "the vector file has no rows").toBeGreaterThan(0);
    expect(this.found.slice(0, 10), `${this.found.length} mismatches, the first few:`).toEqual([]);
  }
}

type DayRow = [number, number, number, number, number, number, number, number, number, [string, string] | null];
type SunRow = [string, number, number, number, number, number, number, [number, number]];
type PositionRow = [string, number, number, number, number, number, number, number, number];
type TimesRow = [string, number, number | null, number | null, number | null];
type TithiRow = [number, number, number, number, number, number];
type ZoneRow = [string, number, number, number, number];
type SkyRow = [string, number, number, string, string, string, number];

describe("shared test vectors", () => {
  it("days.json", () => {
    const file = vectors<{ monthCount: number; first: number; end: number; days: DayRow[] }>("days.json");
    expect([MONTH_COUNT, FIRST_DAY, END_DAY]).toEqual([file.monthCount, file.first, file.end]);
    const bad = new Mismatches();
    for (const [serial, year, month, dayOfMonth, adYear, adMonth, adDay, weekday, tithi, holiday] of file.days) {
      const found = day(serial);
      if (!found) {
        bad.exact(`day ${serial}`, "a day", null);
        continue;
      }
      const label = (field: string) => `${field} of ${serial}`;
      bad.exact(label("year"), year, found.year);
      bad.exact(label("month"), month, found.month);
      bad.exact(label("day"), dayOfMonth, found.day);
      bad.exact(label("adYear"), adYear, found.adYear);
      bad.exact(label("adMonth"), adMonth, found.adMonth);
      bad.exact(label("adDay"), adDay, found.adDay);
      bad.exact(label("weekday"), weekday, found.weekday);
      bad.exact(label("tithi"), tithi, found.tithi.index);
      bad.exact(label("holiday ne"), holiday?.[0], found.holiday?.ne);
      bad.exact(label("holiday en"), holiday?.[1], found.holiday?.en);
      bad.exact(label("monthIndex"), serial, monthStart(found.monthIndex) + found.day - 1);
    }
    bad.verify(file.days);
  });

  it("sun.json", () => {
    const { sun: rows } = vectors<{ sun: SunRow[] }>("sun.json");
    const bad = new Mismatches();
    for (const [id, serial, latitude, declination, noon, rise, set, [minute, height]] of rows) {
      const sun = sunDay(serial, place(id));
      const label = (field: string) => `${field} of ${id} ${serial}`;
      bad.close(label("latitude"), latitude, sun.latitude, DEGREES);
      bad.close(label("declination"), declination, sun.declination, DEGREES);
      bad.close(label("noon"), noon, sun.noon, MINUTES);
      bad.close(label("rise"), rise, sun.rise, MINUTES);
      bad.close(label("set"), set, sun.set, MINUTES);
      bad.close(label("altitude"), height, altitude(sun, minute), DEGREES);
    }
    bad.verify(rows);
  });

  it("moon.json positions", () => {
    const { positions } = vectors<{ positions: PositionRow[] }>("moon.json");
    const bad = new Mismatches();
    for (const [id, serial, minute, height, hourAngle, elongation, lit, tilt, face] of positions) {
      const moon = moonAt(serial, minute, place(id));
      const label = (field: string) => `${field} of ${id} ${serial} ${minute}`;
      bad.close(label("altitude"), height, moon.altitude, DEGREES);
      bad.close(label("hourAngle"), hourAngle, moon.hourAngle, DEGREES);
      bad.close(label("elongation"), elongation, moon.elongation, DEGREES);
      bad.close(label("lit"), lit, moon.lit, DEGREES);
      bad.close(label("tilt"), tilt, moon.tilt, DEGREES);
      bad.close(label("face"), face, moon.face, DEGREES);
    }
    bad.verify(positions);
  });

  it("moon.json times", () => {
    const { times } = vectors<{ times: TimesRow[] }>("moon.json");
    const bad = new Mismatches();
    for (const [id, serial, rise, set, best] of times) {
      const found = moonTimes(serial, place(id));
      const label = (field: string) => `${field} of ${id} ${serial}`;
      bad.close(label("rise"), rise, found.rise, MINUTES);
      bad.close(label("set"), set, found.set, MINUTES);
      bad.close(label("best"), best, moonNight(serial, place(id)), MINUTES);
    }
    bad.verify(times);
  });

  it("tithi.json", () => {
    const { tithi: rows } = vectors<{ tithi: TithiRow[] }>("tithi.json");
    const bad = new Mismatches();
    for (const [serial, minute, index, elongation, start, end] of rows) {
      const tithi = tithiAt(serial, minute);
      const label = (field: string) => `${field} of ${serial} ${minute}`;
      bad.exact(label("index"), index, tithi.index);
      bad.close(label("elongation"), elongation, tithi.elongation, DEGREES);
      bad.close(label("start"), start, tithi.start, MINUTES);
      bad.close(label("end"), end, tithi.end, MINUTES);
    }
    bad.verify(rows);
  });

  it("zones.json", () => {
    const { zones } = vectors<{ zones: ZoneRow[] }>("zones.json");
    const bad = new Mismatches();
    for (const [id, instant, serial, minute, offset] of zones) {
      const moment = local(place(id), instant);
      const label = (field: string) => `${field} of ${id} ${instant}`;
      bad.exact(label("serial"), serial, moment.serial);
      bad.close(label("minute"), minute, moment.minute, MINUTES);
      bad.exact(label("offset"), offset, moment.offset);
    }
    bad.verify(zones);
  });

  it("sky.json", () => {
    const { sky } = vectors<{ sky: SkyRow[] }>("sky.json");
    const bad = new Mismatches();
    for (const [id, serial, minute, top, low, land, stars] of sky) {
      const colors = skyColors(sunDay(serial, place(id)), minute);
      const label = (field: string) => `${field} of ${id} ${serial} ${minute}`;
      bad.exact(label("top"), top, colors.top);
      bad.exact(label("low"), low, colors.low);
      bad.exact(label("land"), land, colors.land);
      bad.close(label("stars"), stars, colors.stars, 1e-6);
    }
    bad.verify(sky);
  });
});
