import { describe, expect, test } from "vitest";
import { KATHMANDU, SYDNEY } from "../calendar/places.ts";
import { HORIZON, moonBetween, moonClearance, pillAt, skyDay, skyFrame, xAt, yAt } from "./model.ts";

const SERIAL = Date.parse("2026-05-04") / 86_400_000;
const WIDTH = 390;
const frameAt = (minute: number, now: number | null = null, width = WIDTH, place = SYDNEY) =>
  skyFrame(skyDay(SERIAL, place), minute, now, width, (goal) => goal);

describe("the sun", () => {
  const { sun } = skyDay(SERIAL, SYDNEY);

  test("meets the horizon at sunrise and sunset", () => {
    expect(Math.abs(yAt(sun, sun.rise) - HORIZON)).toBeLessThan(4);
    expect(Math.abs(yAt(sun, sun.set) - HORIZON)).toBeLessThan(4);
  });

  test("is highest at noon and never sinks out of the picture", () => {
    const heights = Array.from({ length: 1440 }, (_, minute) => yAt(sun, minute));
    expect(Math.abs(heights.indexOf(Math.min(...heights)) - sun.noon)).toBeLessThan(2);
    expect(Math.max(...heights)).toBeLessThanOrEqual(HORIZON + 40);
  });

  test("crosses the whole sky in a day", () => {
    expect([xAt(0, 800), xAt(720, 800), xAt(1440, 800)]).toEqual([0, 400, 800]);
  });
});

describe("the frame", () => {
  test("marks the real now only when another time is shown", () => {
    expect(frameAt(600, 603).ghost).toBeNull();
    expect(frameAt(600, 700).ghost).toBe(700);
    expect(frameAt(600).ghost).toBeNull();
  });

  test("has stars at night and none at noon", () => {
    expect(frameAt(720).stars).toBe(0);
    expect(frameAt(60).stars).toBeGreaterThan(0.4);
  });

  test("keeps the time on the picture all day, in any width", () => {
    for (const width of [320, 390, 700]) {
      for (let minute = 0; minute < 1440; minute += 15) {
        for (const nepaliFirst of [true, false]) {
          const { x } = pillAt(frameAt(minute, null, width), 172, nepaliFirst);
          expect(x).toBeGreaterThanOrEqual(58);
          expect(x).toBeLessThanOrEqual(width - 58);
        }
      }
    }
  });
});

describe("the moon", () => {
  test("fades before the hills can cut it", () => {
    for (const place of [KATHMANDU, SYDNEY]) {
      expect(moonClearance(195, 100, place.skyline, WIDTH)).toBe(1);
      expect(moonClearance(195, 300, place.skyline, WIDTH)).toBe(0);
    }
  });

  test("turns the short way round between two nights", () => {
    const pose = { x: 0, y: 0, e: 0, o: 1, face: 350, tilt: -170 };
    const half = moonBetween(pose, { ...pose, face: 10, tilt: 170 }, 0.5);
    expect(half.face).toBe(360);
    expect(half.tilt).toBe(-180);
  });
});
