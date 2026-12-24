import { describe, expect, it } from "vitest";
import { moonPath, sunDay, tithiAt } from "./astronomy.ts";
import {
  addMonthsAd,
  addMonthsBs,
  day,
  END_DAY,
  FIRST_DAY,
  FIRST_YEAR,
  LAST_YEAR,
  MONTH_COUNT,
  monthLength,
  monthStart,
  type PatroDay,
} from "./calendar.ts";
import {
  AD_MONTHS,
  adMonthShort,
  clock,
  clockParts,
  digits,
  isKeyTithi,
  MONTHS,
  number,
  paksha,
  tithiName,
  WEEKDAYS,
  WEEKDAYS_SHORT,
} from "./names.ts";
import { KATHMANDU, local, PLACES, placeById, placeForZone, STAND_IN } from "./places.ts";

/** Month is 1 to 12, to read like a written date. */
function serialOf(year: number, month: number, dayOfMonth: number): number {
  return Date.UTC(year, month - 1, dayOfMonth) / 86_400_000;
}

function dayAt(serial: number): PatroDay {
  const found = day(serial);
  if (!found) throw new Error(`no day ${serial}`);
  return found;
}

const monthIndex = (year: number, month: number) => (year - FIRST_YEAR) * 12 + month;

describe("calendar", () => {
  it.each([
    [2000, 1, 1, 1943, 4, 14, 3],
    [2080, 1, 1, 2023, 4, 14, 5],
    [2081, 1, 1, 2024, 4, 13, 6],
    [2082, 1, 1, 2025, 4, 14, 1],
    [2083, 1, 1, 2026, 4, 14, 2],
    [2083, 9, 7, 2026, 12, 22, 2],
  ])("%i-%i-%i BS is %i-%i-%i", (year, month, dayOfMonth, adYear, adMonth, adDay, weekday) => {
    const found = dayAt(serialOf(adYear, adMonth, adDay));
    expect([found.year, found.month, found.day]).toEqual([year, month - 1, dayOfMonth]);
    expect([found.adYear, found.adMonth, found.adDay, found.weekday]).toEqual([adYear, adMonth - 1, adDay, weekday]);
  });

  it("ends where the table ends", () => {
    expect(day(FIRST_DAY - 1)).toBeNull();
    expect(day(END_DAY)).toBeNull();
    expect(day(FIRST_DAY + 0.5)).toBeNull();
    expect(day(Number.NaN)).toBeNull();
    expect(dayAt(FIRST_DAY).year).toBe(FIRST_YEAR);
    expect(dayAt(END_DAY - 1).year).toBe(LAST_YEAR);
    expect(MONTH_COUNT).toBe((LAST_YEAR - FIRST_YEAR + 1) * 12);
    expect(monthStart(MONTH_COUNT)).toBe(END_DAY);
    expect(() => monthStart(-1)).toThrow(RangeError);
    expect(() => monthLength(MONTH_COUNT)).toThrow(RangeError);
    for (const serial of [FIRST_DAY - 1, END_DAY]) {
      expect(addMonthsBs(serial, 1)).toBe(serial);
      expect(addMonthsAd(serial, 1)).toBe(serial);
    }
    // -23000 months from 1918 is the year 1, which Date.UTC would read as 1901.
    for (const n of [-1, -23000, -(2 ** 31)]) {
      expect(addMonthsBs(FIRST_DAY, n)).toBe(FIRST_DAY);
      expect(addMonthsAd(FIRST_DAY, n)).toBe(FIRST_DAY);
    }
    for (const n of [1, 2 ** 31]) {
      expect(addMonthsBs(END_DAY - 1, n)).toBe(END_DAY - 1);
      expect(addMonthsAd(END_DAY - 1, n)).toBe(END_DAY - 1);
    }
    // Lands in the year 18, which must not be taken for 1918.
    expect(addMonthsAd(serialOf(2000, 6, 1), -1982 * 12)).toBe(serialOf(2000, 6, 1));
  });

  it("returns to the same day after adding and taking away months", () => {
    const wrong: string[] = [];
    for (let serial = monthStart(monthIndex(2070, 0)); serial < monthStart(monthIndex(2090, 0)); serial++) {
      const found = dayAt(serial);
      for (const n of [-13, -1, 1, 12]) {
        if (found.day <= 29 && addMonthsBs(addMonthsBs(serial, n), -n) !== serial) wrong.push(`BS ${serial} ${n}`);
        if (found.adDay <= 28 && addMonthsAd(addMonthsAd(serial, n), -n) !== serial) wrong.push(`AD ${serial} ${n}`);
      }
    }
    expect(wrong).toEqual([]);
  });

  it("holds the day inside the month when adding months", () => {
    expect(addMonthsAd(serialOf(2026, 1, 31), 1)).toBe(serialOf(2026, 2, 28));
    expect(addMonthsAd(serialOf(2024, 3, 31), -1)).toBe(serialOf(2024, 2, 29));
    const index = monthIndex(2083, 0);
    const last = monthStart(index) + monthLength(index) - 1;
    for (let n = 1; n <= 24; n++) {
      const found = dayAt(addMonthsBs(last, n));
      expect(found.monthIndex).toBe(index + n);
      expect(found.day).toBe(Math.min(monthLength(index), monthLength(index + n)));
    }
  });

  it("shares one object for each day, with its sun and tithi", () => {
    const found = dayAt(serialOf(2026, 12, 22));
    expect(dayAt(found.serial)).toBe(found);
    expect(found.tithi).toBe(found.tithi);
    expect(found.sun).toEqual(sunDay(found.serial, KATHMANDU));
    expect(found.tithi).toEqual(tithiAt(found.serial, found.sun.rise));
  });
});

describe("astronomy", () => {
  // The total lunar eclipse of 3 March 2026 peaked at about 11:34 UTC, 17:19 in Nepal,
  // and the total solar eclipse of 12 August 2026 at about 17:46 UTC, 23:31 in Nepal.
  it("has a full and a new moon at the eclipses of 2026", () => {
    expect(Math.abs(tithiAt(serialOf(2026, 3, 3), 1039).elongation - 180)).toBeLessThan(1);
    const newMoon = tithiAt(serialOf(2026, 8, 12), 1411).elongation;
    expect(Math.min(newMoon, 360 - newMoon)).toBeLessThan(1);
  });

  it("has a low winter sun in Kathmandu", () => {
    const sun = sunDay(serialOf(2026, 12, 22), KATHMANDU);
    expect(sun.declination).toBeCloseTo(-23.43, 1);
    expect(sun.rise).toBeGreaterThan(400);
    expect(sun.rise).toBeLessThan(420);
    expect(sun.set).toBeGreaterThan(1025);
    expect(sun.set).toBeLessThan(1045);
  });

  it("draws the lit part of the moon", () => {
    expect(moonPath(90, 10)).toBe("M0 -10A10 10 0 0 1 0 10A0.01 10 0 0 0 0 -10Z");
    expect(moonPath(180, 10)).toBe("M0 -10A10 10 0 0 0 0 10A10.00 10 0 0 0 0 -10Z");
    expect(moonPath(45, 10)).toBe("M0 -10A10 10 0 0 1 0 10A7.07 10 0 0 0 0 -10Z");
  });
});

describe("names", () => {
  it.each([
    [0, "12:00", "AM", "राति", "१२:००"],
    [239, "3:59", "AM", "राति", "३:५९"],
    [240, "4:00", "AM", "बिहान", "४:००"],
    [545, "9:05", "AM", "बिहान", "९:०५"],
    [720, "12:00", "PM", "दिउँसो", "१२:००"],
    [959, "3:59", "PM", "दिउँसो", "३:५९"],
    [960, "4:00", "PM", "साँझ", "४:००"],
    [1139, "6:59", "PM", "साँझ", "६:५९"],
    [1140, "7:00", "PM", "राति", "७:००"],
    [1439.6, "12:00", "AM", "राति", "१२:००"],
    [-1, "11:59", "PM", "राति", "११:५९"],
  ])("reads minute %d as %s %s", (minute, time, half, part, nepali) => {
    expect(clock(minute, "en")).toBe(`${time} ${half}`);
    expect(clock(minute, "ne")).toBe(`${part} ${nepali}`);
    expect(clockParts(minute, "en")).toEqual({ before: "", time, after: half });
    expect(clockParts(minute, "ne")).toEqual({ before: part, time: nepali, after: "" });
  });

  it("writes numbers and names", () => {
    expect(number(2083, "ne")).toBe("२०८३");
    expect(number(2083, "en")).toBe("2083");
    expect(digits("0123456789 a-b")).toBe("०१२३४५६७८९ a-b");
    expect([MONTHS.ne[8], MONTHS.en[8]]).toEqual(["पुस", "Poush"]);
    expect([WEEKDAYS.ne[2], WEEKDAYS_SHORT.en[2]]).toEqual(["मंगलबार", "Tue"]);
    expect([AD_MONTHS[11], adMonthShort(11)]).toEqual(["December", "Dec"]);
    expect(tithiName(14, "en")).toBe("Purnima");
    expect(tithiName(29, "ne")).toBe("औंसी");
    expect(tithiName(15, "en")).toBe("Pratipada");
    expect(paksha(0, "ne")).toBe("शुक्ल पक्ष");
    expect(paksha(15, "en")).toBe("Krishna, waning");
    expect(Array.from({ length: 30 }, (_, i) => i).filter(isKeyTithi)).toEqual([10, 14, 25, 29]);
  });
});

describe("places", () => {
  const now = Date.UTC(2026, 11, 22) / 60_000;

  it("knows its zones and the old aliases", () => {
    expect(placeForZone("Asia/Kathmandu")).toBe(KATHMANDU);
    expect(placeForZone("Asia/Katmandu")).toBe(KATHMANDU);
    expect(placeForZone("Asia/Calcutta")).toBe(placeById("del"));
    expect(placeForZone("Australia/Sydney")).toBe(placeById("syd"));
    expect(placeForZone("Australia/Canberra")).toBe(placeById("syd"));
    expect(placeForZone("Australia/Perth")).toBe(placeById("perth"));
    for (const place of PLACES) {
      // The first of the zone, which is not always this one.
      const first = PLACES.find((it) => it.zone === place.zone);
      expect(placeForZone(place.zone)).toBe(first);
      expect(placeById(place.id)).toBe(place);
    }
    expect(new Set(PLACES.map((place) => place.id)).size).toBe(PLACES.length);
    expect(placeById(STAND_IN)).toBeUndefined();
  });

  it("makes a stand-in for an unknown zone", () => {
    expect(placeForZone("Etc/GMT+3", now)).toEqual({
      id: "here",
      ne: "GMT+3",
      en: "GMT+3",
      countryNe: "यो ठाउँ",
      countryEn: "This place",
      countryAlso: "",
      also: "",
      zone: "Etc/GMT+3",
      latitude: 25,
      longitude: -45,
      skyline: "city",
    });
  });

  it("guesses longitude from standard time, not daylight saving, in either hemisphere", () => {
    for (const at of [now, Date.UTC(2026, 6, 15) / 60_000]) {
      expect(placeForZone("Australia/Broken_Hill", at).longitude).toBe(142.5);
      expect(placeForZone("Europe/Tirane", at).longitude).toBe(15);
    }
  });

  it("keeps Nepal five hours and forty five minutes ahead", () => {
    const serial = serialOf(2026, 12, 22);
    expect(local(KATHMANDU, serial * 1440)).toEqual({ serial, minute: 345, offset: 345 });
  });
});
