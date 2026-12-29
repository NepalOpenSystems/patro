import { expect, type Page, test } from "@playwright/test";
import { open, openSettings } from "./app.ts";

const REPOSITORY = "https://github.com/NepalOpenSystems/patro";
const ANDROID =
  "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36";
const IPHONE =
  "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1";
const WINDOWS =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36";

const banner = (page: Page) => page.getByRole("complementary", { name: "Install Patro" });
const devices = (page: Page) => page.locator('dialog[data-name="devices"]');

/** What Chrome does when a page may be installed. */
const offer = (page: Page) =>
  page.evaluate(() => {
    const event = Object.assign(new Event("beforeinstallprompt", { cancelable: true }), {
      prompt: async () => {
        document.title = "asked";
      },
    });
    dispatchEvent(event);
  });

test("the banner stays away once it is closed", async ({ page }) => {
  await open(page);
  await banner(page).getByRole("button", { name: "Close" }).click();
  await expect(banner(page)).toBeHidden();
  await page.reload();
  await page.locator(".weeks").first().waitFor();
  await expect(banner(page)).toBeHidden();
});

test("the banner never covers the calendar", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await open(page);
  const content = await page.locator(".sheet-content").boundingBox();
  const box = await banner(page).boundingBox();
  expect((content?.y ?? 0) + (content?.height ?? 0)).toBeLessThanOrEqual(box?.y ?? 0);
});

test.describe("on Android", () => {
  test.use({ userAgent: ANDROID, viewport: { width: 390, height: 844 } });

  test("it leads to the app once there is a release", async ({ page }) => {
    await open(page, {}, "./", ["Patro-android.apk", "Patro-mac.dmg"]);
    await expect.poll(() => page.evaluate(() => localStorage.getItem("patro-released"))).toContain("Patro-android.apk");
    await banner(page).getByRole("button", { name: "Install" }).click();
    await expect(devices(page).getByRole("link", { name: "Download" })).toHaveAttribute(
      "href",
      `${REPOSITORY}/releases/latest/download/Patro-android.apk`,
    );
  });

  test("it offers no download before there is a release", async ({ page }) => {
    await open(page);
    await banner(page).getByRole("button", { name: "Install" }).click();
    await expect(devices(page).getByRole("heading", { name: "Android" })).toBeVisible();
    await expect(devices(page).getByRole("link", { name: "Download" })).toHaveCount(0);
  });
});

test.describe("on an iPhone", () => {
  test.use({ userAgent: IPHONE, viewport: { width: 390, height: 844 } });

  test("it shows how to add Patro to the home screen", async ({ page }) => {
    await open(page);
    await banner(page).getByRole("button", { name: "Install" }).click();
    await expect(devices(page).getByText("Choose Add to Home Screen")).toBeVisible();
  });
});

test.describe("on Windows", () => {
  test.use({ userAgent: WINDOWS });

  test("it asks the browser's own question", async ({ page }) => {
    await open(page);
    await offer(page);
    await banner(page).getByRole("button", { name: "Install" }).click();
    await expect(page).toHaveTitle("asked");
  });
});

test("the code on GitHub is one press away", async ({ page }) => {
  await open(page);
  await expect(page.getByRole("link", { name: "Patro’s code on GitHub" })).toHaveAttribute("href", REPOSITORY);
  await openSettings(page);
  await expect(page.getByRole("link", { name: "GitHub Patro’s code" })).toHaveAttribute("href", REPOSITORY);
});
