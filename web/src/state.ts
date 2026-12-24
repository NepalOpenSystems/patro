import { batch, computed, signal } from "@preact/signals";
import { MOST_PLACES } from "./account/shared.ts";
import { addMonthsBs, day as dayOf, END_DAY, FIRST_DAY, monthStart, type PatroDay } from "./calendar/calendar.ts";
import type { Language } from "./calendar/names.ts";
import {
  KATHMANDU,
  type LocalMoment,
  local,
  type Place,
  placeById,
  placeForZone,
  STAND_IN,
} from "./calendar/places.ts";
import { chosen, settings, update } from "./settings.ts";
import { HIMAL, type OwnTheme, THEMES, type Theme, themeFrom } from "./theme/themes.ts";
import { wide } from "./ui/layout.ts";
import { ease, reduceMotion, tween } from "./ui/motion.ts";

// The whole app hangs off one instant: the real time, plus the shift the person has dragged. Every screen reads from it.
// `shift`, `instant` and `minute` change on every frame of a drag, so read them where they are drawn, not in a component
// that would have to render again.

export type Screen = "today" | "month" | "world" | "convert";
/** What can lie over the screens. The last four fill a phone, as pages of their own. */
export type Overlay =
  "settings" | "places" | "account" | "feedback" | "dates" | "themes" | "devices" | "source" | "share";

const SCREENS: readonly string[] = ["today", "month", "world", "convert"] satisfies Screen[];

export const language = computed(() => settings.value.language);
export const isNepali = computed(() => language.value === "ne");

/** Picks the string for the current language. */
export function text(ne: string, en: string): string {
  return isNepali.value ? ne : en;
}

// Time, in minutes since the Unix epoch

const clockMinutes = () => Date.now() / 60_000;

export const now = signal(clockMinutes());
export const shift = signal(0);
export const instant = computed(() => now.value + shift.value);

/** Keeps `now` in step with the clock: on every minute, and at once when the page comes back into view. */
export function startClock(): void {
  let timer = 0;
  const tick = () => {
    clearTimeout(timer);
    now.value = clockMinutes();
    timer = window.setTimeout(tick, 60_000 - (Date.now() % 60_000) + 20);
  };
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) tick();
  });
  tick();
}

let stopGlide = () => {};

export function dragShift(to: number): void {
  stopGlide();
  shift.value = to;
}

/** Moves the time smoothly, so that the sky travels there. */
export function glideShift(to: number): void {
  stopGlide();
  const from = shift.value;
  if (reduceMotion.value || from === to) {
    shift.value = to;
    return;
  }
  const duration = 900 + Math.min(900, Math.abs(to - from));
  stopGlide = tween(duration, ease.inOutQuad, (k) => {
    shift.value = from + (to - from) * k;
  });
}

// Places

function findHome(): Place {
  try {
    return placeForZone(Intl.DateTimeFormat().resolvedOptions().timeZone);
  } catch {
    return KATHMANDU; // Browsers say "Etc/Unknown" when the computer's zone is not set, and then reject that name.
  }
}

/** Where the person seems to be, from the time zone. It is only theirs to add: see `places`. */
export const here: Place = findHome();

/** A "here" saved before the list had a place for this zone now means that place. */
const currentId = (id: string) => (id === STAND_IN ? here.id : id);

const knownPlace = (saved: string) => {
  const id = currentId(saved);
  return id === here.id ? here : placeById(id);
};

const secondClock = computed(() => knownPlace(settings.value.otherPlace ?? ""));

/** The places in World time, the one the person is in first. Without it, Nepal leads. */
export const places = computed<readonly Place[]>(() => {
  const { places: saved, welcomed } = settings.value;
  // Before there was a question, the place the person is in was simply there.
  const ids = saved ?? (welcomed ? [KATHMANDU.id, here.id] : [KATHMANDU.id]);
  const listed = ids.map(knownPlace).filter((it) => it !== undefined);
  const first = listed.includes(here) ? here : KATHMANDU;
  const { value: second } = secondClock;
  return [...new Set([first, ...listed, ...(second ? [second] : [])])];
});

export const home = computed<Place>(() => places.value[0] ?? KATHMANDU);
/** The place of the second clock. Null while there is only one clock. */
export const other = computed<Place | null>(() => {
  const { value: second } = secondClock;
  return second && second !== home.value ? second : (places.value[1] ?? null);
});

const placeChoice = signal<Place | null>(null);
export const place = computed(
  () => placeChoice.value ?? (settings.value.openWithOther ? other.value : null) ?? home.value,
);

export function placeName(of: Place): string {
  return of.id === KATHMANDU.id ? text("नेपाल", "Nepal") : text(of.ne, of.en);
}

/** Whether a list of saved ids has no room for one more. The stand-in does not count. */
export const isFull = (ids: readonly string[]) => ids.filter((it) => it !== STAND_IN).length >= MOST_PLACES;

export const fullText = () =>
  text("३० वटासम्म ठाउँ राख्न सकिन्छ। पहिले एउटा हटाउनुहोस्।", "You can keep up to 30 places. Remove one first.");

/** Adds or removes a place. False when the list has no room for it. */
export function togglePlace(which: Place): boolean {
  if (which === home.value) return true;
  const isListed = places.value.includes(which);
  // The saved order is kept, since it is shared with the person's other devices.
  const ids = settings.value.places ?? places.value.map((it) => it.id);
  if (!isListed && isFull(ids)) return false;
  const next = isListed ? ids.filter((it) => currentId(it) !== which.id) : [...ids, which.id];
  batch(() => {
    if (placeChoice.value === which) placeChoice.value = null;
    const { otherPlace, ...rest } = chosen.value;
    const isSecond = isListed && otherPlace !== undefined && currentId(otherPlace ?? "") === which.id;
    chosen.value = { ...(isSecond ? rest : chosen.value), places: next };
  });
  return true;
}

/** The answer to the question on first open. */
export function choosePlaces(chosen: readonly Place[]): void {
  batch(() => {
    placeChoice.value = null;
    const list = new Set([...chosen.filter((it) => it === here), KATHMANDU, ...chosen]);
    update({ places: [...list].map((it) => it.id) });
    backToToday();
  });
}

// The theme

/** A theme on trial in the calendar, which is not chosen yet. */
export const tryout = signal<OwnTheme | null>(null);

export const theme = computed<Theme>(() => {
  if (tryout.value) return themeFrom(tryout.value);
  const { theme: id, ownThemes } = settings.value;
  const own = ownThemes.find((it) => it.id === id);
  return own ? themeFrom(own) : (THEMES.find((it) => it.id === id) ?? HIMAL);
});

/** The clock in the chosen place at the shown instant. */
export const moment = computed<LocalMoment>(() => local(place.value, instant.value));
export const minute = computed(() => moment.value.minute);
const momentSerial = computed(() => moment.value.serial);

/** Today in the chosen place, whatever has been dragged. */
export const todaySerial = computed(() => local(place.value, now.value).serial);

// The chosen day. A clock outside the table shows the table's nearest day.

const selectedChoice = signal<number | null>(null);
export const selected = computed(() =>
  Math.min(END_DAY - 1, Math.max(FIRST_DAY, selectedChoice.value ?? momentSerial.value)),
);
export const day = computed<PatroDay>(() => {
  const found = dayOf(selected.value);
  if (!found) throw new Error(`Day ${selected.value} is outside the calendar`);
  return found;
});

/** The chosen day is the day of the shown instant, so its tithi can be the one running at that very time. */
export const isLive = computed(() => selected.value === momentSerial.value);

const monthChoice = signal<number | null>(null);
export const monthIndex = computed(() => monthChoice.value ?? day.value.monthIndex);

/** Goes up by one each time the big dates should roll. */
export const rolls = signal(0);
/** 1 when the calendar last moved forward, -1 when back, 0 when it stayed. */
export const direction = signal<-1 | 0 | 1>(0);

const sign = (value: number) => Math.sign(value) as -1 | 0 | 1;

export function select(serial: number, towards?: number): void {
  const found = dayOf(serial);
  if (!found) return;
  batch(() => {
    direction.value = sign(towards ?? found.monthIndex - monthIndex.value);
    selectedChoice.value = serial;
    monthChoice.value = found.monthIndex;
    rolls.value++;
  });
}

/** Selects a day without the roll, for the converter wheels. */
export function turnTo(serial: number): void {
  const found = dayOf(serial);
  if (!found) return;
  batch(() => {
    direction.value = 0;
    selectedChoice.value = serial;
    monthChoice.value = found.monthIndex;
  });
}

/** One week on the folded calendar, one month on the open one. */
export function step(by: -1 | 1): void {
  if (!monthOpen.value) {
    select(selected.value + 7 * by, by);
    return;
  }
  const first = monthStart(monthIndex.value);
  const next = addMonthsBs(first, by);
  if (next === first) return;
  const inThisMonth = selected.value - day.value.day + 1 === first;
  select(inThisMonth ? addMonthsBs(selected.value, by) : next, by);
}

export function backToToday(): void {
  batch(() => {
    selectedChoice.value = null;
    monthChoice.value = null;
    direction.value = 0;
    rolls.value++;
  });
}

export function showPlace(which: Place): void {
  stopGlide();
  batch(() => {
    placeChoice.value = which;
    backToToday();
  });
}

/** Opens a place from World time. */
export function openPlace(which: Place): void {
  batch(() => {
    showPlace(which);
    shift.value = 0;
    showScreen("today");
  });
}

export function setOpenWithOther(value: boolean): void {
  batch(() => {
    update({ openWithOther: value });
    placeChoice.value = null;
    backToToday();
  });
}

export function setLanguage(to: Language): void {
  batch(() => {
    update({ language: to });
    direction.value = 0;
    rolls.value++;
  });
}

/** The converter's Today button. */
export function convertToday(): void {
  batch(() => {
    selectedChoice.value = null;
    monthChoice.value = null;
    shift.value = 0;
  });
}

// Where the person is. The address holds the screen, so Back and a reload work as people expect.

const screenInAddress = (): Screen => {
  const name = location.hash.slice(1);
  return SCREENS.includes(name) ? (name as Screen) : "today";
};

export const screen = signal<Screen>(screenInAddress());
/** What lies over the screens, the last one on top. */
export const overlays = signal<readonly Overlay[]>([]);
export const covered = computed(() => overlays.value.length > 0);

export function openOverlay(which: Overlay): void {
  overlays.value = [...overlays.value.filter((it) => it !== which), which];
}

export function closeOverlay(which: Overlay): void {
  if (overlays.value.includes(which)) overlays.value = overlays.value.filter((it) => it !== which);
}

/** Wide windows have room for the whole month beside the sky. */
export const monthOpen = computed(() => wide.value || screen.value === "month");
export const isCalendar = computed(() => screen.value === "today" || screen.value === "month");

function showScreen(to: Screen): void {
  if (to === screen.value) return;
  screen.value = to;
  history.pushState(null, "", to === "today" ? location.pathname + location.search : `#${to}`);
}

addEventListener("popstate", () => {
  stopGlide();
  batch(() => {
    shift.value = 0;
    direction.value = 0;
    screen.value = screenInAddress();
  });
});

export function goTo(to: Screen): void {
  stopGlide();
  batch(() => {
    shift.value = 0;
    if (to === "today") backToToday();
    else direction.value = 0;
    showScreen(to);
  });
}

/** Opens or folds the month without losing the chosen day. */
export function toggleMonth(): void {
  direction.value = 0;
  showScreen(screen.value === "month" ? "today" : "month");
}
