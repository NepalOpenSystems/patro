import type { Page } from "@playwright/test";

const LATEST_RELEASE = "https://api.github.com/repos/NepalOpenSystems/patro/releases/latest";

/** A Monday afternoon in Sydney, and the morning in Kathmandu. */
export const MOMENT = new Date("2026-05-04T03:30:00Z");

/** Opens the app at a fixed time with settings already saved, once its fonts are in. */
export async function open(
  page: Page,
  saved: Record<string, unknown> = {},
  path = "./",
  files: readonly string[] = [],
): Promise<void> {
  await page.clock.setFixedTime(MOMENT);
  // Nothing is released, unless the test says so.
  await page.route(LATEST_RELEASE, (route) => route.fulfill({ json: { assets: files.map((name) => ({ name })) } }));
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

export async function openSettings(page: Page): Promise<void> {
  await page.locator(".top-bar button").last().click();
  await page.locator('dialog[data-name="settings"]').waitFor();
}

/** What opens from Settings, and the button that opens it. */
export const PAGES = {
  account: ".account-card .main-button",
  themes: "button:has-text('Make your own theme'), button:has-text('आफ्नै थिम')",
  places: "button:has-text('Places in World time'), button:has-text('विश्व समयमा देखिने')",
  devices: "button:has-text('other devices'), button:has-text('अरू उपकरणमा')",
  share: "button:has-text('Share with a friend'), button:has-text('साथीलाई पठाउनुहोस्')",
  source: "button:has-text('open source'), button:has-text('यो पात्रो सबैको')",
  dates: "button:has-text('How sure are the dates'), button:has-text('मिति कत्तिको')",
  feedback: "button:has-text('Send feedback'), button:has-text('सुझाव पठाउनुहोस्')",
} as const;
