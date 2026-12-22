import { describe, expect, test } from "vitest";
import { day, monthLength, monthStart } from "../calendar/calendar.ts";
import { KATHMANDU, SYDNEY } from "../calendar/places.ts";
import { bothDates, inDays, nextHolidays, nextTithis } from "./ahead.ts";
import { adSpan, gridStart, monthCells } from "./cells.ts";
import { elongationIn, tithiOfDay, tithiRunning, untilText } from "./tithi.ts";

const serialOf = (date: string) => Date.parse(date) / 86_400_000;
const on = (date: string) => {
  const found = day(serialOf(date));
  if (!found) throw new Error(`No day for ${date}`);
  return found;
};
const all = { language: "ne", showTithi: true, showHolidays: true, showSecondDate: true } as const;
const baisakh = on("2026-05-04").monthIndex;

describe("the month grid", () => {
  test("starts on a Sunday and holds the whole month", () => {
    for (let index = baisakh - 24; index < baisakh + 24; index++) {
      const weeks = monthCells(index, all);
      const cells = weeks.flat();
      expect(day(gridStart(index))?.weekday).toBe(0);
      expect(weeks.every((week) => week.length === 7)).toBe(true);
      expect(cells.filter((cell) => cell?.inMonth)).toHaveLength(monthLength(index));
      expect(cells.find((cell) => cell?.inMonth)?.serial).toBe(monthStart(index));
      expect(weeks.at(-1)?.some((cell) => cell?.inMonth)).toBe(true);
    }
  });

  test("puts the main calendar's day first", () => {
    const find = (options: Parameters<typeof monthCells>[1]) =>
      monthCells(baisakh, options)
        .flat()
        .find((cell) => cell?.serial === serialOf("2026-05-01"));
    expect(find(all)).toMatchObject({ big: "१८", small: "1", monthTag: "May", keyTithi: true, dayOff: true });
    expect(find({ ...all, language: "en" })).toMatchObject({ big: "1", small: "१८", monthTag: "", tithi: "Purnima" });
    const bare = { ...all, showTithi: false, showHolidays: false, showSecondDate: false };
    expect(find(bare)).toMatchObject({ small: "", monthTag: "", tithi: "", keyTithi: false, dayOff: false });
  });

  test("names the English months a month runs over", () => {
    expect(adSpan(baisakh)).toBe("Apr – May 2026");
    expect(adSpan(on("2026-12-20").monthIndex)).toBe("Dec 2026 – Jan 2027");
  });
});

describe("what is coming up", () => {
  test("lists the key tithis, nearest first", () => {
    const next = nextTithis(serialOf("2026-05-04"));
    expect(next.map((it) => it.days)).toEqual([9, 27, 42]);
    expect(next.map((it) => bothDates(it.day, "en", true))[0]).toBe("13 May, ३० वैशाख");
    expect(next.map((it) => bothDates(it.day, "ne", false))[0]).toBe("३० वैशाख");
  });

  test("counts a holiday of several days once", () => {
    const names = nextHolidays(serialOf("2026-10-01"), 6).map((it) => it.day.holiday?.en);
    expect(names.length).toBeGreaterThan(2);
    names.slice(1).forEach((name, i) => {
      expect(name).not.toBe(names[i]);
    });
  });

  test("says how far away it is", () => {
    expect([inDays(1, "ne"), inDays(9, "ne")]).toEqual(["भोलि", "९ दिनमा"]);
    expect([inDays(1, "en"), inDays(9, "en")]).toEqual(["Tomorrow", "In 9 days"]);
  });
});

describe("the tithi", () => {
  const instant = Date.parse("2026-05-04T03:30:00Z") / 60_000;

  test("that is running holds the instant", () => {
    const now = tithiRunning(instant);
    expect(now.start).toBeLessThanOrEqual(instant);
    expect(now.end).toBeGreaterThan(instant);
    expect(Math.floor(elongationIn(now, instant) / 12)).toBe(now.index);
  });

  test("of a day runs at sunrise in Kathmandu", () => {
    const today = on("2026-05-04");
    expect(tithiOfDay(today).index).toBe(tithiRunning(Date.parse("2026-05-03T23:45:00Z") / 60_000).index);
  });

  test("ends on the clock of the place", () => {
    const now = tithiRunning(instant);
    expect(untilText(now, SYDNEY, serialOf("2026-05-04"), "en")).toBe("Until 9:55 AM tomorrow, then Chaturthi");
    expect(untilText(now, KATHMANDU, serialOf("2026-05-04"), "ne")).toMatch(/^भोलि .+ सम्म, त्यसपछि चतुर्थी$/);
  });
});
