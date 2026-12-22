import { describe, expect, test } from "vitest";
import { moved, placed, readColors } from "./make.ts";
import { contrastWithWhite, paletteFrom, THEMES, themeFrom, themeVariables } from "./themes.ts";

const pixels = (...colors: [number, number, number, number][]) => new Uint8ClampedArray(colors.flat());

describe("a picture in a theme", () => {
  test("a photo fills the width and melts in, a cut-out stands on the ground", () => {
    const photo = placed("a", 1.5, false);
    expect(photo).toMatchObject({ width: 390, soft: true, y: 408 - 130 });
    const cutOut = placed("b", 0.5, true);
    expect(cutOut).toMatchObject({ width: 100, soft: false });
    expect(cutOut.y + 100).toBe(336);
  });

  test("never becomes too large, too small or unreachable, whatever its shape", () => {
    for (const ratio of [0.02, 0.5, 1, 3, 60]) {
      for (const isCutOut of [true, false]) {
        const art = placed("a", ratio, isCutOut);
        for (const it of [art, moved(art, { width: 9000 }, ratio), moved(art, { width: 1 }, ratio)]) {
          expect(it.width).toBeGreaterThanOrEqual(40);
          expect(it.width).toBeLessThanOrEqual(620);
        }
        for (const far of [-1e4, 1e4]) {
          const it = moved(art, { x: far, y: far }, ratio);
          const [w, h] = [it.width / 2, it.width / ratio / 2];
          expect(Math.min(it.x + w, 390 - (it.x - w))).toBeGreaterThanOrEqual(30 - 1e-6);
          expect(it.y).toBeGreaterThanOrEqual(40 - h - 1e-6);
          expect(it.y).toBeLessThanOrEqual(380 + h + 1e-6);
        }
      }
    }
  });
});

describe("the colours of a picture", () => {
  test("are its strongest hues, without greys and clear parts", () => {
    const red = [200, 20, 20, 255] as [number, number, number, number];
    const { hues, clear } = readColors(pixels(red, red, [20, 40, 200, 255], [128, 128, 128, 255], [0, 255, 0, 0]));
    expect(hues).toHaveLength(2);
    expect(hues[0]).toBeLessThan(15);
    expect(hues[1]).toBeGreaterThan(220);
    expect(clear).toBeCloseTo(0.2);
  });

  test("are none in a grey picture", () => {
    expect(readColors(pixels([9, 9, 9, 255], [250, 250, 250, 255])).hues).toEqual([]);
  });
});

test("white can be read on the accent of every theme and every hue", () => {
  const palettes = [...THEMES.map((it) => it.palette), ...Array.from({ length: 360 }, (_, hue) => paletteFrom(hue))];
  for (const palette of palettes) {
    if (!palette) continue;
    for (const { accent } of [palette.light, palette.dark]) {
      expect(contrastWithWhite(accent), accent).toBeGreaterThanOrEqual(4.5);
    }
  }
});

test("a theme of one's own needs no more than a hue", () => {
  const theme = themeFrom({ id: "mine1234", name: "Village", hue: 22, skyline: false, art: null });
  expect(theme.land).toBe("plain");
  expect(themeVariables(theme)["--accent"]).toMatch(/^light-dark\(#[0-9a-f]{6}, #[0-9a-f]{6}\)$/);
});
