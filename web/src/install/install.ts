import { computed, effect, signal } from "@preact/signals";
import { isAsking } from "../account/ask.ts";
import { DOWNLOADS } from "../links.ts";
import { settings } from "../settings.ts";
import { isCalendar, openOverlay, screen } from "../state.ts";
import { footer, hasFooter, wide } from "../ui/layout.ts";
import { deviceOf } from "./device.ts";

// How Patro gets onto this device: as a native app where there is one, or from the browser as an app of its own.

export const thisDevice = deviceOf(navigator.userAgent, navigator.maxTouchPoints);

function read(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

function save(key: string, value: string): void {
  try {
    localStorage.setItem(key, value);
  } catch {
    // Storage is blocked: it is asked again next time.
  }
}

// The browser's own install question. Chrome and Edge let a page ask it, Safari and Firefox do not.

interface InstallPrompt extends Event {
  prompt(): Promise<unknown>;
}

const question = signal<InstallPrompt | null>(null);
export const canAsk = computed(() => question.value !== null);

addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  question.value = event as InstallPrompt;
});
addEventListener("appinstalled", () => {
  question.value = null;
  dismiss();
});

/** The browser allows each question to be asked once. */
export function askToInstall(): void {
  const asked = question.value;
  question.value = null;
  asked?.prompt().catch(() => {});
}

// The banner

const DISMISSED = "patro-install";
const dismissed = signal(read(DISMISSED) !== null);

export function dismiss(): void {
  dismissed.value = true;
  save(DISMISSED, "dismissed");
}

const standalone = matchMedia("(display-mode: standalone)");
const isInstalled = standalone.matches || ("standalone" in navigator && navigator.standalone === true);

/** Until it is installed or closed, and never together with another question. */
const isDue = computed(() => !isInstalled && !dismissed.value && settings.value.welcomed && !isAsking());

effect(() => {
  hasFooter.value = isDue.value;
});

/** Whether to offer it here: only under the calendar, and on a phone not under the full month, which needs the room. */
export const isOffered = computed(
  () => isDue.value && isCalendar.value && (wide.value || (screen.value === "today" && footer.value > 0)),
);

/** The device that the devices page opens at. */
export const wanted = signal<string | null>(null);

export function install(): void {
  if (canAsk.value && !(thisDevice in DOWNLOADS)) {
    askToInstall();
    return;
  }
  wanted.value = thisDevice;
  openOverlay("devices");
}
