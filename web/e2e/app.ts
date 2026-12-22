import type { Page } from "@playwright/test";

/** A Monday afternoon in Sydney, and the morning in Kathmandu. */
export const MOMENT = new Date("2026-05-04T03:30:00Z");

/** Opens the app at a fixed time with settings already saved, once its fonts are in. */
export async function open(page: Page, saved: Record<string, unknown> = {}, path = "./"): Promise<void> {
  await page.clock.setFixedTime(MOMENT);
  await page.goto(path);
  await page.evaluate((it) => localStorage.setItem("patro", JSON.stringify(it)), {
    welcomed: true,
    language: "en",
    ...saved,
  });
  await page.reload();
  await page.locator(".weeks, .rise").first().waitFor();
  await page.evaluate(() => document.fonts.ready);
}
