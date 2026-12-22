import { describe, expect, it } from "vitest";
import { placeById, SYDNEY } from "../calendar/places.ts";
import { ghost, skyDay, skyDays, WIDTH } from "./skyDay.ts";
import { dragged, duration, hourSteps, quarterStep } from "./time.ts";

describe("moving through time", () => {
  it("lands a drag on a home quarter hour and settles on now", () => {
    // The home clock would read 9:07 at this shift.
    expect(dragged(120, 9 * 60 + 7)).toBe(113);
    expect(dragged(-9, 100)).toBe(0);
  });

  it("steps an arrow key to the next quarter, even right beside now", () => {
    expect(quarterStep(0, 547, 1)).toBe(8);
    expect(quarterStep(0, 547, -1)).toBe(-7);
    expect(quarterStep(8, 555, 1)).toBe(23);
    expect(quarterStep(8, 555.0000001, -1)).toBeCloseTo(-7);
    expect(quarterStep(-7, 540, 1)).toBe(8);
  });

  it("adds up quick hour presses while the sky is still gliding", () => {
    let time = 0;
    const steps = hourSteps(() => time);
    expect(steps.next(0, 60)).toBe(60);
    time = 100;
    expect(steps.next(12, 60)).toBe(120);
    time = 2000;
    expect(steps.next(120, -60)).toBe(60);
    steps.forget();
    expect(steps.next(5, 60)).toBe(65);
  });

  it("words a length of time", () => {
    expect(duration(0, "en")).toBe("");
    expect(duration(-315, "en")).toBe("5 h 15 min");
    expect(duration(45, "ne")).toBe("४५ मिनेट");
  });
});

describe("a day of sky", () => {
  const serial = Date.UTC(2026, 11, 22) / 86_400_000;

  it("is light at noon, dark at midnight, with the sun high by day", () => {
    const day = skyDay(SYDNEY, serial);
    expect(day.light(day.noon)).toBe(1);
    expect(day.light(day.noon + 720)).toBe(0);
    expect(day.height(day.noon)).toBeCloseTo(15);
    expect(day.height(day.rise)).toBeCloseTo(45);
    expect(day.height(day.noon + 720)).toBeGreaterThan(45);
  });

  it("keeps the days it has drawn", () => {
    const days = skyDays(placeById("lon") ?? SYDNEY);
    expect(days(serial)).toBe(days(serial));
  });

  it("keeps the mark for now inside the strip and its words off the middle", () => {
    expect(ghost(10_000)).toEqual({ x: 9, before: false });
    expect(ghost(-10_000)).toEqual({ x: WIDTH - 9, before: true });
    expect(ghost(120).before).toBe(true);
    expect(ghost(-120).before).toBe(false);
  });
});
