import { batch, computed, signal } from "@preact/signals";
import { local } from "../calendar/places.ts";
import { settings, update } from "../settings.ts";
import { dragShift, goTo, now, overlays, place, tryout } from "../state.ts";
import { colorsOf, encode, encodeFile, type NewPicture } from "./encode.ts";
import { moved, placed } from "./make.ts";
import { drawSample, pictureCount, pictureOf, savePicture, showPicture, sweepPictures } from "./pictures.ts";
import type { Art, OwnTheme } from "./themes.ts";

// What is being made. It is kept outside the pages, so that it is still there after a look at the calendar.

export type Step = "picture" | "colors" | "name";

export interface Draft extends OwnTheme {
  readonly step: Step;
  /** The minute of the day the sky is shown at. */
  readonly minute: number;
  /** False while the picture stands where it was put, to show that it can be moved. */
  readonly touched: boolean;
}

const MORNING = 545;
const FIRST_HUE = 212;
export const MOST_THEMES = 50;
export const LONGEST_NAME = 24;

export const draft = signal<Draft | null>(null);
/** The theme whose own page is open. */
export const opened = signal<string | null>(null);

/** Files of new pictures, until the theme is saved. */
const files = new Map<string, Blob>();

const newId = () => crypto.randomUUID();

export function startTheme(from: OwnTheme | null = null): void {
  draft.value = {
    ...(from ?? { id: newId(), name: "", hue: FIRST_HUE, skyline: true, art: null }),
    step: "picture",
    minute: MORNING,
    touched: from !== null,
  };
}

export function change(part: Partial<Draft>): void {
  if (draft.value) draft.value = { ...draft.value, ...part };
}

const ratioOf = (art: Art): number => {
  const picture = pictureOf(art.picture);
  return picture ? picture.width / picture.height : 1;
};

/** Where the picture stands on the stage, for the frame around it. */
export const frame = computed(() => {
  pictureCount.value;
  const art = draft.value?.art;
  if (!art) return null;
  const height = art.width / ratioOf(art);
  return { left: art.x - art.width / 2, top: art.y - height / 2, width: art.width, height };
});

export const hues = computed(() => {
  pictureCount.value;
  const id = picture.value;
  const pixels = id && pictureOf(id);
  return pixels ? colorsOf(pixels).hues : [];
});
const picture = computed(() => draft.value?.art?.picture);

export function movePicture(change: Partial<Art>): void {
  const { value } = draft;
  if (value?.art) draft.value = { ...value, art: moved(value.art, change, ratioOf(value.art)), touched: true };
}

function put({ file, pixels, isCutOut }: NewPicture): void {
  const id = newId();
  files.set(id, file);
  batch(() => {
    showPicture(id, pixels);
    const [hue = draft.value?.hue ?? FIRST_HUE] = colorsOf(pixels).hues;
    const art = placed(id, pixels.width / pixels.height, isCutOut);
    change({ art, hue, skyline: isCutOut, touched: false });
  });
}

/** How many pictures are being made ready. The theme cannot be saved without them. */
export const placing = signal(0);

/** Makes a picture ready and puts it on the theme, unless another theme or picture was chosen in the meantime. */
async function bring(making: Promise<NewPicture | null>, then?: () => void): Promise<void> {
  const id = draft.value?.id;
  const turn = ++lastTurn;
  change({ step: "picture" });
  placing.value++;
  try {
    const made = await making;
    if (!made || turn !== lastTurn || draft.value?.id !== id) return;
    batch(() => {
      put(made);
      then?.();
    });
  } finally {
    placing.value--;
  }
}
let lastTurn = 0;

export const putFile = (file: Blob): Promise<void> => bring(encodeFile(file));

export interface Sample {
  readonly name: string;
  readonly ne: string;
  readonly en: string;
  readonly place: Omit<Art, "picture">;
  readonly hue: number;
}

export const SAMPLES: readonly Sample[] = [
  sample("stupa", "स्तुप", "Stupa", 44, 206, 262, 224),
  sample("changa", "चङ्गा", "Kite", 196, 128, 232, 104),
  sample("ping", "पिङ", "Swing", 150, 196, 264, 168),
  sample("gaun", "गाउँको तस्बिर", "Village photo", 22, 195, 284, 400, true),
];

function sample(name: string, ne: string, en: string, hue: number, x: number, y: number, width: number, soft = false) {
  return { name, ne, en, hue, place: { x, y, width, front: true, soft } };
}

/** A sample becomes a picture like any other, so that it can be saved and sent like one. */
export function putSample({ name, place: where, hue }: Sample): Promise<void> {
  const drawing = drawSample(name).then((it) => it && encode(it));
  return bring(drawing, () => {
    const { value } = draft;
    if (value?.art) change({ art: { ...value.art, ...where }, hue });
  });
}

/** Keeps the theme and opens its page. It fails when the browser has no room for the picture. */
export async function saveTheme(): Promise<void> {
  const { value } = draft;
  if (!value) return;
  const { step: _, minute: __, touched: ___, ...theme } = { ...value, name: value.name.trim() };
  const file = theme.art && files.get(theme.art.picture);
  if (theme.art && file) await savePicture(theme.art.picture, file);
  const { ownThemes } = settings.value;
  const isNew = !ownThemes.some((it) => it.id === theme.id);
  batch(() => {
    update({ ownThemes: isNew ? [theme, ...ownThemes] : ownThemes.map((it) => (it.id === theme.id ? theme : it)) });
    draft.value = null;
    opened.value = theme.id;
  });
  files.clear();
}

/** Takes a theme away and returns what brings it back. */
export function deleteTheme(theme: OwnTheme): () => void {
  const before = settings.value;
  const at = before.ownThemes.indexOf(theme);
  const wasUsed = before.theme === theme.id;
  batch(() => {
    opened.value = null;
    update({ ownThemes: before.ownThemes.filter((it) => it !== theme), ...(wasUsed && { theme: "himal" }) });
  });
  return () =>
    update({ ownThemes: settings.value.ownThemes.toSpliced(at, 0, theme), ...(wasUsed && { theme: theme.id }) });
}

/** Pictures of deleted themes go the next time the app starts, when it is too late to undo. */
export function tidyPictures(): void {
  const used = settings.value.ownThemes.flatMap(({ art }) => art?.picture ?? []);
  sweepPictures(new Set(used)).catch(() => {}); // The store is blocked. Then there is nothing in it either.
}

/** Shows the calendar in the theme that is being made. */
export function peek(): void {
  const { value } = draft;
  if (!value) return;
  batch(() => {
    tryout.value = value;
    overlays.value = [];
    goTo("today");
    dragShift(value.minute - local(place.value, now.value).minute);
  });
}

export function endPeek(): void {
  batch(() => {
    tryout.value = null;
    dragShift(0);
    overlays.value = ["settings", "themes"];
  });
}
