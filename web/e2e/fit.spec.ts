import { expect, test } from "@playwright/test";
import { open } from "./app.ts";

const SIZES = [
  [320, 640],
  [360, 740],
  [390, 844],
  [430, 932],
  [768, 1024],
  [844, 390],
  [900, 700],
  [1280, 800],
  [1920, 1080],
] as const;

for (const [width, height] of SIZES) {
  test(`every word fits its place at ${width}x${height}, in every font and language`, async ({ page }) => {
    await page.setViewportSize({ width, height });
    for (const font of ["anek", "mukta", "noto", "baloo"]) {
      for (const language of ["ne", "en"]) {
        await open(page, { font, language }, "./#month");
        const wrong = await page.evaluate(() => {
          const found: string[] = [];
          const box = (element: Element) => {
            const range = document.createRange();
            range.selectNodeContents(element);
            return range.getBoundingClientRect();
          };
          for (const day of document.querySelectorAll(".day")) {
            const cell = day.getBoundingClientRect();
            const tithi = day.querySelector(".day-tithi");
            if (tithi && box(tithi).width > cell.width) found.push(`tithi ${tithi.textContent}`);
            const dates = day.querySelector(".day-dates");
            if (dates && box(dates).width > cell.width + 6) found.push(`dates ${dates.textContent}`);
          }
          for (const button of document.querySelectorAll(".tabs button, .chip")) {
            if (button.scrollWidth > button.clientWidth) found.push(`button ${button.textContent}`);
          }
          const page = document.documentElement;
          if (page.scrollWidth > page.clientWidth) found.push("the page scrolls sideways");
          return found;
        });
        expect(wrong, `${font}, ${language}`).toEqual([]);
      }
    }
  });
}
