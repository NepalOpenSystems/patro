import { effect, signal } from "@preact/signals";
import type { Language } from "./calendar/names.ts";

export type Look = "auto" | "light" | "dark";
export type FontChoice = "anek" | "mukta" | "noto" | "baloo";

/** Everything the person can choose. Saved in the browser. */
export interface Settings {
  readonly language: Language;
  readonly look: Look;
  readonly font: FontChoice;
  readonly showTithi: boolean;
  readonly showHolidays: boolean;
  readonly showSecondDate: boolean;
  readonly showSecondClock: boolean;
  /** False opens on the place the person is in, true on the other place. */
  readonly openWithOther: boolean;
  /** Ids of the places in World time. Null until the list is first edited. */
  readonly places: readonly string[] | null;
  /** False until a language has been picked on first open. */
  readonly welcomed: boolean;
}

export const DEFAULTS: Settings = {
  language: "ne",
  look: "auto",
  font: "anek",
  showTithi: true,
  showHolidays: true,
  showSecondDate: true,
  showSecondClock: true,
  openWithOther: false,
  places: null,
  welcomed: false,
};

const KEY = "patro";
const LANGUAGES: readonly unknown[] = ["ne", "en"] satisfies Language[];
const LOOKS: readonly unknown[] = ["auto", "light", "dark"] satisfies Look[];
const FONTS: readonly unknown[] = ["anek", "mukta", "noto", "baloo"] satisfies FontChoice[];

/** Reads saved settings. Anything missing or damaged falls back to its default. */
export function parseSettings(json: string | null): Settings {
  let saved: Partial<Record<keyof Settings, unknown>> = {};
  try {
    const value: unknown = JSON.parse(json ?? "{}");
    if (typeof value === "object" && value !== null) saved = value;
  } catch {
    // Not ours, or cut short: start again from the defaults.
  }
  const flag = (
    key: "showTithi" | "showHolidays" | "showSecondDate" | "showSecondClock" | "openWithOther" | "welcomed",
  ) => (typeof saved[key] === "boolean" ? saved[key] : DEFAULTS[key]);
  return {
    language: LANGUAGES.includes(saved.language) ? (saved.language as Language) : DEFAULTS.language,
    look: LOOKS.includes(saved.look) ? (saved.look as Look) : DEFAULTS.look,
    font: FONTS.includes(saved.font) ? (saved.font as FontChoice) : DEFAULTS.font,
    showTithi: flag("showTithi"),
    showHolidays: flag("showHolidays"),
    showSecondDate: flag("showSecondDate"),
    showSecondClock: flag("showSecondClock"),
    openWithOther: flag("openWithOther"),
    places: Array.isArray(saved.places) ? saved.places.filter((id) => typeof id === "string") : DEFAULTS.places,
    welcomed: flag("welcomed"),
  };
}

function read(): string | null {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return null; // Storage is blocked: the app still works, it only forgets.
  }
}

export const settings = signal<Settings>(parseSettings(read()));

export function update(change: Partial<Settings>): void {
  settings.value = { ...settings.value, ...change };
}

effect(() => {
  const json = JSON.stringify(settings.value);
  try {
    localStorage.setItem(KEY, json);
  } catch {
    // Storage is full or blocked.
  }
});

// Another tab changed the settings.
addEventListener("storage", (event) => {
  if (event.key === KEY) settings.value = parseSettings(event.newValue);
});
