import { type Browser, expect, type Page, test } from "@playwright/test";
import { openSettings } from "./app.ts";

// Two devices of one person, against the emulators in firebase/ with the real rules:
//   npm run emulators                                        in firebase/
//   VITE_FIREBASE_EMULATOR=1 npx playwright test account     in web/
test.skip(process.env.VITE_FIREBASE_EMULATOR !== "1", "needs the Firebase emulators");

const PASSWORD = "only-for-the-emulator";

async function device(browser: Browser, saved: Record<string, unknown>): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await page.goto("./");
  await page.evaluate((it) => localStorage.setItem("patro", JSON.stringify(it)), {
    welcomed: true,
    language: "en",
    ...saved,
  });
  await page.reload();
  await openSettings(page);
  return page;
}

const savedOn = (page: Page) => page.evaluate(() => JSON.parse(localStorage.getItem("patro") ?? "{}"));
const pick = (page: Page, theme: string) => page.getByRole("dialog").getByRole("button", { name: theme }).click();

async function enter(page: Page, email: string, password = PASSWORD): Promise<void> {
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(password);
  await page.locator('.account-form button[type="submit"]').click();
}

test("settings and themes follow the person, and leave when the account does", async ({ browser }) => {
  const email = `patro-${Date.now()}@example.com`;
  const first = await device(browser, { font: "baloo", places: ["syd", "ktm"] });
  await first.getByRole("button", { name: "Sign up free" }).click();
  await enter(first, email);
  await expect(first.getByText("Your devices are in sync")).toBeVisible();

  const mine = { id: "made-on-the-second", name: "Mine", hue: 30, skyline: true, art: null };
  const second = await device(browser, { font: "mukta", look: "dark", places: ["ktm", "doh"], ownThemes: [mine] });
  await second.getByRole("button", { name: "Sign up free" }).click();
  await second.getByRole("button", { name: "Have an account? Sign in" }).click();
  await enter(second, email, "not-the-password");
  await expect(second.getByRole("alert")).toHaveText("The email or password is not right.");
  await enter(second, email);
  await expect(second.getByText("Your devices are in sync")).toBeVisible();

  // What the account has wins, and the second device adds the rest.
  const both = { font: "baloo", look: "dark", places: ["syd", "ktm", "doh"], ownThemes: [{ name: "Mine" }] };
  await expect.poll(() => savedOn(second)).toMatchObject(both);
  await expect.poll(() => savedOn(first)).toMatchObject(both);

  await second.context().setOffline(true);
  await pick(second, "Phewa");
  await second.context().setOffline(false);
  await expect.poll(() => savedOn(first), { timeout: 20_000 }).toMatchObject({ theme: "phewa" });

  // Signing out and in again needs no reload.
  await first.locator(".account-row").click();
  await first.getByRole("button", { name: "Sign out" }).click();
  await expect.poll(() => savedOn(first)).toMatchObject({ theme: "phewa", ownThemes: [] });
  await first.getByRole("button", { name: "Sign up free" }).click();
  await first.getByRole("button", { name: "Have an account? Sign in" }).click();
  await enter(first, email);
  await expect.poll(() => savedOn(first)).toMatchObject(both);

  await first.locator(".account-row").click();
  await first.getByRole("button", { name: "Delete account" }).click();
  await first.getByLabel("Password").fill(PASSWORD);
  await first.getByRole("button", { name: "Delete for good" }).click();
  await expect(first.getByRole("button", { name: "Sign up free" })).toBeVisible();
  await expect.poll(() => savedOn(first)).toMatchObject({ ownThemes: [{ name: "Mine" }] });
  // The other device notices by itself.
  await expect(second.getByRole("button", { name: "Sign up free" })).toBeVisible();
  await expect.poll(() => savedOn(second)).toMatchObject({ theme: "phewa", ownThemes: [] });
});

/** Goes through the emulator's stand-in for Google's window. */
async function chooseInGoogle(page: Page, press: () => Promise<void>, email: string | null): Promise<void> {
  const [google] = await Promise.all([page.waitForEvent("popup"), press()]);
  if (email === null) {
    await google.locator(".js-reuse-account").first().click();
    return;
  }
  await google.getByText("Add new account").click();
  await google.locator("#email-input").fill(email);
  await google.locator("#sign-in").click();
}

test("Google opens an account, and closes it again", async ({ browser }) => {
  const page = await device(browser, { font: "baloo" });
  await page.getByRole("button", { name: "Sign up free" }).click();
  const google = page.getByRole("button", { name: "Continue with Google" });

  // Closing the window is no fault.
  const [closed] = await Promise.all([page.waitForEvent("popup"), google.click()]);
  await closed.close();
  await expect(google).not.toHaveAttribute("aria-disabled", "true", { timeout: 20_000 });
  await expect(page.getByRole("alert")).toBeHidden();

  await chooseInGoogle(page, () => google.click(), `google-${Date.now()}@example.com`);
  await expect(page.getByText("Your devices are in sync")).toBeVisible();

  await page.locator(".account-row").click();
  await page.getByRole("button", { name: "Delete account" }).click();
  await expect(page.getByLabel("Password")).toBeHidden();
  await chooseInGoogle(page, () => page.getByRole("button", { name: "Delete for good" }).click(), null);
  await expect(page.getByRole("button", { name: "Sign up free" })).toBeVisible();
});
