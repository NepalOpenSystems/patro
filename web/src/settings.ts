import { computed, effect, signal } from "@preact/signals";
import type { Language } from "./calendar/names.ts";
import { type Art, HIMAL, type OwnTheme } from "./theme/themes.ts";

export type Look = "auto" | "light" | "dark";
export type FontChoice = "anek" | "mukta" | "noto" | "baloo";

/** Everything the person can choose. Saved in the browser. */
export interface Settings {
  readonly language: Language;
  readonly look: Look;
  readonly font: FontChoice;
  /** The id of one of the drawn themes, or of one the person made. */
  readonly theme: string;
  /** The themes the person made, newest first. Their pictures are in theme/pictures.ts. */
  readonly ownThemes: readonly OwnTheme[];
  readonly showTithi: boolean;
  readonly showHolidays: boolean;
  readonly showSecondDate: boolean;
  readonly showSecondClock: boolean;
  /** False opens on the first place, true on the other one. */
  readonly openWithOther: boolean;
  /** The place of the second clock, chosen on a device that lets the person pick one. Null is the next place after home. */
  readonly otherPlace: string | null;
  /** Ids of the places in World time. Null until the person was asked about the place they are in. */
  readonly places: readonly string[] | null;
  /** False until the questions on first open have been answered. */
  readonly welcomed: boolean;
}

export const DEFAULTS: Settings = {
  language: "ne",
  look: "auto",
  font: "anek",
  theme: HIMAL.id,
  ownThemes: [],
  showTithi: true,
  showHolidays: true,
  showSecondDate: true,
  showSecondClock: true,
  openWithOther: false,
  otherPlace: null,
  places: null,
  welcomed: false,
};

const KEY = "patro";

const isNumber = (value: unknown): value is number => typeof value === "number" && Number.isFinite(value);
export const isObject = (value: unknown): value is Record<string, unknown> =>
  typeof value === "object" && value !== null;

function parseArt(value: unknown): Art | null {
  if (!isObject(value)) return null;
  const { picture, x, y, width, front, soft } = value;
  if (typeof picture !== "string" || !isNumber(x) || !isNumber(y)) return null;
  if (!isNumber(width) || width <= 0) return null;
  return { picture, x, y, width, front: front !== false, soft: soft === true };
}

function parseOwnTheme(value: unknown): OwnTheme | null {
  if (!isObject(value)) return null;
  const { id, name, hue, skyline, art, account } = value;
  if (typeof id !== "string" || typeof name !== "string" || !isNumber(hue)) return null;
  const own = { id, name, hue, skyline: skyline !== false, art: parseArt(art) };
  return typeof account === "string" ? { ...own, account } : own;
}

type Check<T> = (value: unknown) => T | undefined;

const oneOf =
  <T extends string>(...choices: T[]): Check<T> =>
  (value) =>
    choices.find((it) => it === value);
const flag: Check<boolean> = (value) => (typeof value === "boolean" ? value : undefined);
const text: Check<string> = (value) => (typeof value === "string" ? value : undefined);
const texts: Check<readonly string[]> = (value) =>
  Array.isArray(value) ? value.filter((it) => typeof it === "string") : undefined;
const ownThemes: Check<readonly OwnTheme[]> = (value) =>
  Array.isArray(value) ? value.map(parseOwnTheme).filter((it) => it !== null) : undefined;

const CHECKS: { readonly [K in keyof Settings]: Check<Settings[K]> } = {
  language: oneOf("ne", "en"),
  look: oneOf("auto", "light", "dark"),
  font: oneOf("anek", "mukta", "noto", "baloo"),
  theme: text,
  ownThemes,
  showTithi: flag,
  showHolidays: flag,
  showSecondDate: flag,
  showSecondClock: flag,
  openWithOther: flag,
  otherPlace: text,
  places: texts,
  welcomed: flag,
};

/** What the person has chosen. Whatever they never touched is left out, so that it follows the app's own default. */
export type Chosen = Partial<Settings>;

/** Reads what was saved. Anything damaged is dropped. */
export function parseChosen(value: unknown): Chosen {
  if (!isObject(value)) return {};
  const found = Object.entries(CHECKS).map(([key, check]) => [key, check(value[key])]);
  return Object.fromEntries(found.filter(([, it]) => it !== undefined));
}

function read(): string | null {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return null; // Storage is blocked: the app still works, it only forgets.
  }
}

function parse(json: string | null): Chosen {
  try {
    return parseChosen(JSON.parse(json ?? "{}"));
  } catch {
    return {}; // Not ours, or cut short: start again from the defaults.
  }
}

export const chosen = signal<Chosen>(parse(read()));
export const settings = computed<Settings>(() => ({ ...DEFAULTS, ...chosen.value }));

export function update(change: Chosen): void {
  chosen.value = { ...chosen.value, ...change };
}

effect(() => {
  const json = JSON.stringify(chosen.value);
  try {
    localStorage.setItem(KEY, json);
  } catch {
    // Storage is full or blocked.
  }
});

// Another tab changed the settings.
addEventListener("storage", (event) => {
  if (event.key === KEY) chosen.value = parse(event.newValue);
});
