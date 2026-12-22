import { describe, expect, it } from "vitest";
import { day, END_DAY, FIRST_DAY, monthLength, type PatroDay } from "../calendar/calendar.ts";
import { bounds, distance, pick, typed } from "./wheels.ts";

const at = (serial: number): PatroDay => {
  const found = day(serial);
  if (!found) throw new Error("outside the table");
  return found;
};
const ad = (year: number, month: number, date: number) => Date.UTC(year, month - 1, date) / 86_400_000;
const shown = (serial: number) => new Date(serial * 86_400_000).toISOString().slice(0, 10);

describe("pick", () => {
  it("holds the day inside a shorter English month", () => {
    expect(shown(pick(ad(2028, 1, 31), "adMonth", 1))).toBe("2028-02-29");
    expect(shown(pick(ad(2028, 2, 29), "adYear", 2027))).toBe("2027-02-28");
  });

  it("holds the day inside a shorter Nepali month", () => {
    const from = at(ad(2026, 12, 22));
    for (let month = 0; month < 12; month++) {
      const to = at(pick(pick(from.serial, "bsDay", 32), "bsMonth", month));
      expect(to.month).toBe(month);
      expect(to.day).toBeLessThanOrEqual(monthLength(to.monthIndex));
    }
  });

  it("stays inside the table", () => {
    expect(pick(ad(2000, 1, 5), "adYear", 1918)).toBe(FIRST_DAY);
    expect(pick(ad(2000, 12, 31), "adYear", 2044)).toBe(END_DAY - 1);
    expect(at(pick(FIRST_DAY, "bsYear", 2100)).year).toBe(2100);
  });
});

describe("bounds", () => {
  it("shortens the English wheels at the two ends", () => {
    expect(bounds(at(FIRST_DAY), "adMonth")).toEqual({ min: 3, max: 11 });
    expect(bounds(at(FIRST_DAY), "adDay")).toEqual({ min: 13, max: 30 });
    expect(bounds(at(END_DAY - 1), "adDay").max).toBe(at(END_DAY - 1).adDay);
    expect(bounds(at(END_DAY - 1), "adMonth").max).toBe(at(END_DAY - 1).adMonth);
  });
});

describe("typed", () => {
  const today = at(ad(2026, 12, 22));

  it("takes Latin and Devanagari digits", () => {
    expect(at(typed(today, "bsDay", "१५") ?? 0).day).toBe(15);
    expect(at(typed(today, "bsYear", "2080") ?? 0).year).toBe(2080);
    expect(shown(typed(today, "adDay", "3") ?? 0)).toBe("2026-12-03");
  });

  it("waits while the number is not a date", () => {
    expect(typed(today, "bsYear", "20")).toBeNull();
    expect(typed(today, "adDay", "32")).toBeNull();
    expect(typed(today, "adDay", "")).toBeNull();
    expect(typed(at(ad(2000, 1, 5)), "adYear", "1918")).toBeNull();
  });
});

it("says how far a day is", () => {
  expect(distance(0, "en")).toBe("Today");
  expect(distance(-1, "en")).toBe("1 day ago");
  expect(distance(1200, "ne")).toBe("आजभन्दा १,२०० दिन पछि");
});
