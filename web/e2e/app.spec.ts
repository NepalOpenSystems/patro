import { AxeBuilder } from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { open, openSettings, PAGES } from "./app.ts";

const PHONE = { width: 390, height: 844 };
const DESKTOP = { width: 1280, height: 800 };

test("the first visit asks for a language and a place, and remembers both", async ({ page }) => {
  await page.goto("./");
  await page.getByRole("dialog").getByRole("button", { name: "English" }).click();
  await page.getByRole("button", { name: "Doha" }).click();
  await page.getByRole("button", { name: "Add 2 places" }).click();
  await expect(page.locator(".app")).not.toHaveAttribute("inert");
  await page.reload();
  await expect(page.locator(".chip").first()).toContainText("Sydney");
  await expect(page.locator(".chip").nth(1)).toContainText("Nepal");
});

test("nobody is put in Sydney without saying so", async ({ page }) => {
  await page.goto("./");
  await page.getByRole("dialog").getByRole("button", { name: "English" }).click();
  await page.getByRole("button", { name: "Not now" }).click();
  await expect(page.locator(".chip").first()).toContainText("Nepal");
  await expect(page.locator(".top-bar")).not.toContainText("Sydney");
});

test("a theme of one's own is made, used and kept", async ({ page }) => {
  await page.setViewportSize(PHONE);
  await open(page);
  await openSettings(page);
  await page.getByRole("button", { name: /Make your own theme/ }).click();
  await page.getByRole("button", { name: "Make a theme" }).click();
  await page.locator(".samples button").first().click();
  await page.getByRole("button", { name: "Next: colours" }).click();
  await page.getByRole("button", { name: "Next: name" }).click();
  await page.getByLabel("Theme name").fill("Our village");
  await page.getByRole("button", { name: "Save theme" }).click();
  await page.locator(".theme-page .main-button").click();
  await expect(page.locator(".theme-page .main-button")).toHaveText("In use now");
  await page.reload();
  const saved = await page.evaluate(() => JSON.parse(localStorage.getItem("patro") ?? "{}"));
  expect(saved.ownThemes).toMatchObject([{ id: saved.theme, name: "Our village", art: { front: true } }]);
});

test("Settings says how sure the dates are, and takes a correction", async ({ page }) => {
  await page.setViewportSize(PHONE);
  await open(page);
  await openSettings(page);
  await page.getByRole("button", { name: /How sure are the dates/ }).click();
  const panel = page.getByRole("dialog", { name: "How sure are the dates?" });
  await expect(panel).toContainText("Years after 2083 BS are forecasts.");
  await panel.getByRole("button", { name: "Looks wrong? Tell us" }).click();
  const wrongDate = page.getByRole("button", { name: "A date, tithi or holiday is wrong" });
  await expect(wrongDate).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  await expect(wrongDate).toBeHidden();
  await panel.getByRole("button", { name: "Close" }).click();
  await expect(panel).toBeHidden();
  await expect(page.locator('dialog[data-name="settings"]')).toBeVisible();
});

test("an account is offered once, and only when there is something to keep", async ({ page }) => {
  await page.setViewportSize(PHONE);
  await open(page);
  await expect(page.getByText("Keep these choices?")).toBeHidden();
  await page.evaluate(() => localStorage.setItem("patro-ask", '{"since":1,"changes":2,"answered":false}'));
  await page.reload();
  await expect(page.getByText("Keep these choices?")).toBeVisible();
  await page.getByRole("button", { name: "Not now" }).click();
  await page.reload();
  await expect(page.locator(".upcoming")).toBeVisible();
  await expect(page.getByText("Keep these choices?")).toBeHidden();
});

test("a friend is sent today's page as a picture, with the link", async ({ page }) => {
  await page.addInitScript(() => {
    Object.assign(navigator, {
      canShare: () => true,
      share: async ({ text, files }: ShareData) => {
        const picture = await createImageBitmap(files?.[0] as File);
        document.title = `${text} ${picture.width}x${picture.height}`;
      },
    });
  });
  await open(page);
  await openSettings(page);
  await page.locator(PAGES.share).click();
  await expect(page.getByRole("img", { name: /Monday, 4 May 2026/ })).toBeVisible();
  // The picture is made ahead, which can take a slow computer a moment.
  await expect(async () => {
    await page.getByRole("button", { name: "Share", exact: true }).click();
    await expect(page).toHaveTitle(/github\.com\/NepalOpenSystems\/patro 900x1176$/, { timeout: 1000 });
  }).toPass();
  await expect(page.locator('.leaf[data-torn="true"]')).toHaveCount(1);
  await expect(page.locator('.leaf[data-torn="true"]')).toHaveCount(0);
});

test("nothing of Firebase loads without an account", async ({ page }) => {
  const asked: string[] = [];
  page.on("request", (it) => asked.push(it.url()));
  await open(page);
  await page.waitForTimeout(1000);
  expect(asked.filter((it) => /firebase|googleapis/.test(it))).toEqual([]);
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

for (const [device, viewport] of Object.entries({ phone: PHONE, desktop: DESKTOP })) {
  for (const look of ["light", "dark"]) {
    for (const language of ["ne", "en"]) {
      test(`has no accessibility faults on a ${device} in ${look}, ${language}`, async ({ page }) => {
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
        for (const screen of ["today", "month", "world", "convert"]) {
          await open(page, { look, language }, `./#${screen}`);
          await check(screen);
        }
        await openSettings(page);
        await check("settings");
        for (const [name, opener] of Object.entries(PAGES)) {
          await page.getByRole("dialog").locator(opener).first().click();
          const dialog = page.locator(`dialog[data-name="${name}"]`);
          await dialog.waitFor();
          await check(name);
          await page.keyboard.press("Escape");
          await expect(dialog).toBeHidden();
        }
      });
    }
  }
}

for (const [width, height] of [
  [390, 844],
  [844, 390],
  [1280, 800],
] as const) {
  test(`the preview stays in view while Settings scrolls at ${width}x${height}`, async ({ page }) => {
    await page.setViewportSize({ width, height });
    await open(page);
    await openSettings(page);
    const week = page.locator(".preview-week");
    await page
      .locator(".dialog[data-name='settings'] .dialog-scroll")
      .evaluate((it) => it.scrollTo(0, it.scrollHeight));
    await expect(week).toBeInViewport({ ratio: 1 });

    // Going back up with the keyboard never ends behind it.
    const settings = page.locator(".dialog-scroll :is(button, input, a):visible");
    await settings.last().focus();
    for (let i = await settings.count(); i > 1; i--) {
      await page.keyboard.press("Shift+Tab");
      const isHidden = await page.evaluate(() => {
        const { activeElement: it } = document;
        const stay = document.querySelector(".preview-stay");
        if (!it?.closest(".dialog-scroll") || !stay) return false;
        const row = it.closest("label") ?? it;
        return row.getBoundingClientRect().top < stay.getBoundingClientRect().bottom - 1;
      });
      expect(isHidden).toBe(false);
    }
  });
}
