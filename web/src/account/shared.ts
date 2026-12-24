import { STAND_IN } from "../calendar/places.ts";
import type { Chosen, Settings } from "../settings.ts";
import { HIMAL, type OwnTheme } from "../theme/themes.ts";

// What an account shares between devices, and how two sides become one. Nothing here talks to Firebase. The rules are in
// firebase/CONTRACT.md: only changed fields are sent, and a field the person never chose stays absent.

const FIELDS = [
  "language",
  "look",
  "font",
  "theme",
  "showTithi",
  "showHolidays",
  "showSecondDate",
  "showSecondClock",
  "openWithOther",
  "otherPlace",
] as const;

type Field = (typeof FIELDS)[number];
/** The account refuses a longer list of places. */
export const MOST_PLACES = 30;

type Fields = { readonly [K in Field]?: Settings[K] };

/** The settings and themes that all devices of an account share. */
export interface Shared {
  readonly fields: Fields;
  readonly places: readonly string[] | null;
  readonly themes: readonly OwnTheme[];
}

export const NOTHING: Shared = { fields: {}, places: null, themes: [] };

const pick = (from: Chosen): Fields =>
  Object.fromEntries(FIELDS.filter((it) => from[it] !== undefined).map((it) => [it, from[it]]));

/** What this device would share. Themes of another account are left out. */
export function sharedOf(chosen: Chosen, account: string): Shared {
  const places = chosen.places?.filter((it) => it !== STAND_IN).slice(0, MOST_PLACES);
  return {
    fields: pick(chosen),
    places: places ?? null,
    themes: (chosen.ownThemes ?? []).filter((it) => (it.account ?? account) === account),
  };
}

const sameList = (a: readonly string[] | null, b: readonly string[] | null) => a?.join() === b?.join();

function sameArt(a: OwnTheme["art"], b: OwnTheme["art"]): boolean {
  if (!a || !b) return a === b;
  return (
    a.picture === b.picture &&
    a.x === b.x &&
    a.y === b.y &&
    a.width === b.width &&
    a.front === b.front &&
    a.soft === b.soft
  );
}

const sameTheme = (a: OwnTheme, b: OwnTheme) =>
  a.name === b.name && a.hue === b.hue && a.skyline === b.skyline && sameArt(a.art, b.art);

/** How the list of places is sent. Two devices that each add one both keep theirs. */
export type PlaceChange =
  { readonly kind: "whole" | "added" | "removed"; readonly ids: readonly string[] } | { readonly kind: "none" };

function placeChange(before: Shared["places"], after: Shared["places"]): PlaceChange {
  if (!after || sameList(before, after)) return { kind: "none" };
  if (!before) return { kind: "whole", ids: after };
  const added = after.filter((it) => !before.includes(it));
  const removed = before.filter((it) => !after.includes(it));
  if (removed.length === 0 && sameList([...before, ...added], after)) return { kind: "added", ids: added };
  const kept = before.filter((it) => !removed.includes(it));
  if (added.length === 0 && sameList(kept, after)) return { kind: "removed", ids: removed };
  return { kind: "whole", ids: after };
}

export interface ThemeEdit {
  readonly before: OwnTheme;
  readonly after: OwnTheme;
}

/** What has to be sent to turn one shared state into another. */
export interface Changes {
  /** Fields with their new values. Undefined means back to the app's own choice. */
  readonly fields: ReadonlyMap<Field, Settings[Field] | undefined>;
  readonly places: PlaceChange;
  readonly added: readonly OwnTheme[];
  readonly edited: readonly ThemeEdit[];
  readonly removed: readonly OwnTheme[];
}

export function changesBetween(before: Shared, after: Shared): Changes {
  const fields = FIELDS.filter((it) => before.fields[it] !== after.fields[it]);
  const old = new Map(before.themes.map((it) => [it.id, it]));
  const current = new Set(after.themes.map((it) => it.id));
  return {
    fields: new Map(fields.map((it) => [it, after.fields[it]])),
    places: placeChange(before.places, after.places),
    added: after.themes.filter((it) => !old.has(it.id)),
    edited: after.themes.flatMap((it) => {
      const was = old.get(it.id);
      return was && !sameTheme(was, it) ? [{ before: was, after: it }] : [];
    }),
    removed: before.themes.filter((it) => !current.has(it.id)),
  };
}

export const isNothing = ({ fields, places, added, edited, removed }: Changes) =>
  fields.size + added.length + edited.length + removed.length === 0 && places.kind === "none";

/** Puts shared settings and themes into what this device has, which keeps the rest. */
function withShared(chosen: Chosen, shared: Shared, account: string): Chosen {
  const rest = Object.fromEntries(
    Object.entries(chosen).filter(([key]) => !(FIELDS as readonly string[]).includes(key)),
  );
  const standIn = chosen.places?.includes(STAND_IN) ? [STAND_IN] : [];
  const places = shared.places ? [...standIn, ...shared.places] : chosen.places;
  const others = (chosen.ownThemes ?? []).filter((it) => (it.account ?? account) !== account);
  const own = shared.themes.map((it) => ({ ...it, account }));
  return { ...rest, ...shared.fields, ...(places && { places }), ownThemes: [...own, ...others] };
}

/**
 * The first time an account is used on a device. What the account has wins, and what only the device has is added.
 */
export function join(chosen: Chosen, remote: Shared, account: string): Chosen {
  const mine = sharedOf(chosen, account);
  const known = new Set(remote.themes.map((it) => it.id));
  return withShared(
    chosen,
    {
      fields: { ...mine.fields, ...remote.fields },
      places:
        remote.places && mine.places
          ? [...new Set([...remote.places, ...mine.places])].slice(0, MOST_PLACES)
          : (remote.places ?? mine.places),
      themes: [...remote.themes, ...mine.themes.filter((it) => !it.account && !known.has(it.id))],
    },
    account,
  );
}

/** Takes in what the server has now, except where this device has changed something that was not sent yet. */
export function receive(chosen: Chosen, before: Shared, remote: Shared, account: string): Chosen {
  const mine = sharedOf(chosen, account);
  const waiting = changesBetween(before, mine);
  const fields = { ...remote.fields, ...Object.fromEntries(waiting.fields) } as Fields;
  const removed = new Set(waiting.removed.map((it) => it.id));
  const edited = new Map(waiting.edited.map(({ after }) => [after.id, after]));
  const known = new Set(remote.themes.map((it) => it.id));
  return withShared(
    chosen,
    {
      fields: Object.fromEntries(Object.entries(fields).filter(([, value]) => value !== undefined)),
      places: waiting.places.kind === "none" ? remote.places : mine.places,
      themes: [
        ...waiting.added.filter((it) => !known.has(it.id)),
        ...remote.themes.filter((it) => !removed.has(it.id)).map((it) => edited.get(it.id) ?? it),
      ],
    },
    account,
  );
}

/** What stays on the device after signing out: everything but the themes of the account. */
export function leave(chosen: Chosen, account: string): Chosen {
  const gone = new Set(chosen.ownThemes?.filter((it) => it.account === account).map((it) => it.id));
  return {
    ...chosen,
    ownThemes: (chosen.ownThemes ?? []).filter((it) => !gone.has(it.id)),
    ...(chosen.theme !== undefined && gone.has(chosen.theme) && { theme: HIMAL.id }),
  };
}

/** After the account is deleted, its themes stay on the device and belong to nobody's account. */
export function release(chosen: Chosen, account: string): Chosen {
  const ownThemes = (chosen.ownThemes ?? []).map((it) => {
    if (it.account !== account) return it;
    const { account: _, ...free } = it;
    return free;
  });
  return { ...chosen, ownThemes };
}
