import { AxeBuilder } from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { open } from "./app.ts";

const PHONE = { width: 390, height: 844 };
const DESKTOP = { width: 1280, height: 800 };

test("the first visit asks for a language, and remembers it", async ({ page }) => {
  await page.goto("./");
  await page.getByRole("dialog").getByRole("button", { name: "English" }).click();
  await expect(page.locator(".app")).not.toHaveAttribute("inert");
  await page.reload();
  await expect(page.getByRole("button", { name: "World" })).toBeVisible();
});

test("damaged settings fall back to the defaults", async ({ page }) => {
  await page.goto("./");
  await page.evaluate(() =>
    localStorage.setItem("patro", '{"language":7,"font":"comic","welcomed":true,"places":[3]}'),
  );
  await page.reload();
  await expect(page.getByRole("button", { name: "विश्व समय" })).toBeVisible();
});

test("both dates, the tithi and the sun are right", async ({ page }) => {
  await open(page);
  await expect(page.locator(".hero")).toContainText("May 2026");
  await expect(page.locator(".hero")).toContainText("Baisakh 2083");
  await expect(page.locator(".tithi")).toContainText("Until 9:55 AM tomorrow, then Chaturthi");
  await expect(page.locator(".sky")).toContainText("6:32 AM");
});

test("the keyboard and the arrows move through the calendar", async ({ page }) => {
  await page.setViewportSize(DESKTOP);
  await open(page);
  const chosen = page.locator('.day[aria-selected="true"]');
  await chosen.focus();
  await page.keyboard.press("ArrowRight");
  await expect(chosen).toBeFocused();
  await expect(chosen).toHaveAccessibleName(/22 Baisakh, 5 May/);
  await page.keyboard.press("PageDown");
  await expect(page.locator(".month-head h2")).toContainText("Jestha 2083");
});

test("the address holds the screen, and Back goes back", async ({ page }) => {
  await page.setViewportSize(PHONE);
  await open(page);
  await page.getByRole("button", { name: "World" }).click();
  await expect(page).toHaveURL(/#world$/);
  await page.reload();
  await expect(page.getByRole("heading", { name: "World time" })).toBeVisible();
  await page.goBack();
  await expect(page.locator(".weeks")).toBeVisible();
});

test("works without a network after the first visit", async ({ page, context }) => {
  await open(page);
  await page.evaluate(() => navigator.serviceWorker.ready);
  await page.reload();
  await context.setOffline(true);
  await page.reload();
  await expect(page.locator(".tithi")).toContainText("Tritiya");
  expect(await page.evaluate(() => document.fonts.check('16px "Anek Devanagari"'))).toBe(true);
});

for (const [name, viewport] of Object.entries({ phone: PHONE, desktop: DESKTOP })) {
  for (const look of ["light", "dark"]) {
    test(`has no accessibility faults on a ${name} in ${look}`, async ({ page }) => {
      await page.setViewportSize(viewport);
      await page.emulateMedia({ reducedMotion: "reduce" });
      const check = async (what: string) => {
        const { violations } = await new AxeBuilder({ page })
          // A day reads as "21 Baisakh, 4 May, Tritiya": all that is seen, with the months said between.
          .disableRules("label-content-name-mismatch")
          // Days of the months around are dimmed on purpose, and are a step away in their own month.
          .exclude('.day[data-outside="true"]')
          .analyze();
        const found = violations.map((it) => `${it.id}: ${it.nodes.map((node) => node.target).join(" ")}`);
        expect(found, what).toEqual([]);
      };
      for (const language of ["ne", "en"]) {
        for (const screen of ["today", "month", "world", "convert"]) {
          await open(page, { look, language }, `./#${screen}`);
          await check(`${screen}, ${language}`);
        }
        await page.locator(".top-bar button").last().click();
        await page.getByRole("dialog").waitFor();
        await check(`settings, ${language}`);
      }
    });
  }
}
