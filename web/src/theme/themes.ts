import { mix, type SkyKeys } from "../calendar/sky.ts";

// The themes and their colours, from design/patro.js. Himal is the look the app already has: its colours are in styles.css
// and calendar/sky.ts, and its land follows the place. Saturday and holidays stay red in all of them.

/** The colours of the panels, from which the quieter ones are mixed. */
interface Tone {
  readonly accent: string;
  readonly bg: string;
  readonly bar: string;
  readonly selected: string;
  readonly ink: string;
}

export interface Palette {
  readonly sky: SkyKeys;
  readonly light: Tone;
  readonly dark: Tone;
}

/** Land that a theme brings with it. "place" is the skyline of the place, "plain" only hills. */
export type Land = "place" | "plain" | "lali" | "phewa" | "saya" | "dhaka";

/** A picture on the sky. `x` and `y` are its middle, in the units of the 390 wide sky. Its shape gives its height. */
export interface Art {
  /** The key of a picture the person added, or one of the drawn samples as `sample:stupa`. */
  readonly picture: string;
  readonly x: number;
  readonly y: number;
  readonly width: number;
  /** False puts it behind the hills. */
  readonly front: boolean;
  readonly soft: boolean;
}

/** A theme somebody made. Its colours all come from one hue, so that words can always be read. */
export interface OwnTheme {
  readonly id: string;
  readonly name: string;
  readonly hue: number;
  readonly skyline: boolean;
  readonly art: Art | null;
  /** The account it belongs to. Left out for a theme made without one. */
  readonly account?: string;
}

export interface Theme {
  readonly id: string;
  readonly ne: string;
  readonly en: string;
  /** Null for the app's own colours. */
  readonly palette: Palette | null;
  readonly land: Land;
  readonly art: Art | null;
}

export interface DrawnTheme extends Theme {
  readonly aboutNe: string;
  readonly aboutEn: string;
}

function tone(accent: string, bg: string, bar: string, selected: string, ink: string): Tone {
  return { accent, bg, bar, selected, ink };
}

export const HIMAL: DrawnTheme = {
  id: "himal",
  ne: "हिमाल",
  en: "Himal",
  aboutNe: "तपाईंको ठाउँको आकाश",
  aboutEn: "The sky where you are",
  palette: null,
  land: "place",
  art: null,
};

export const THEMES: readonly DrawnTheme[] = [
  HIMAL,
  {
    id: "lali",
    ne: "लालीगुराँस",
    en: "Laliguras",
    aboutNe: "फुलेको गुराँसको वन",
    aboutEn: "Rhododendrons in bloom",
    land: "lali",
    art: null,
    palette: {
      sky: [
        ["#1e0e2c", "#4a2347", "#16242e"],
        ["#3b1c4a", "#a3557a", "#1f2c38"],
        ["#7a2a5c", "#ffb79a", "#2a3c3c"],
        ["#96305f", "#fbcbc2", "#255243"],
        ["#9c2f5b", "#f4b9c4", "#1f5b46"],
      ],
      light: tone("#b5245f", "#ffffff", "#fbeff3", "#f7dbe5", "#331426"),
      dark: tone("#cc3d74", "#2a1226", "#3b1c36", "#55294a", "#fbeef4"),
    },
  },
  {
    id: "phewa",
    ne: "फेवा",
    en: "Phewa",
    aboutNe: "ताल र माछापुच्छ्रे",
    aboutEn: "The lake and Machhapuchhre",
    land: "phewa",
    art: null,
    palette: {
      sky: [
        ["#05202c", "#164a5c", "#06303e"],
        ["#0e3b50", "#6e8f9e", "#0c3f50"],
        ["#176075", "#ffcf9e", "#14505e"],
        ["#0e6675", "#b4e6d9", "#10606c"],
        ["#0b6472", "#95d9cd", "#0e5c68"],
      ],
      light: tone("#0b6e75", "#ffffff", "#e9f5f3", "#cfeae6", "#0f2e36"),
      dark: tone("#11797f", "#0a2630", "#12363f", "#1d4e5a", "#eaf7f6"),
    },
  },
  {
    id: "saya",
    ne: "सयपत्री",
    en: "Sayapatri",
    aboutNe: "तिहारको फूल र दियो",
    aboutEn: "Tihar marigolds and lamps",
    land: "saya",
    art: null,
    palette: {
      sky: [
        ["#23101f", "#5e2a2c", "#2e1218"],
        ["#47192e", "#b4583c", "#3c161c"],
        ["#8a3218", "#ffbe6e", "#5a2217"],
        ["#98400f", "#ffcf85", "#6e2c14"],
        ["#a64a0c", "#ffc868", "#722f12"],
      ],
      light: tone("#b4470a", "#ffffff", "#fdf2e3", "#fbe1be", "#3a1b0d"),
      dark: tone("#be5009", "#2b1612", "#3e231b", "#5a3426", "#fdf1e4"),
    },
  },
  {
    id: "dhaka",
    ne: "ढाका",
    en: "Dhaka",
    aboutNe: "ढाका कपडाको बुट्टा",
    aboutEn: "The woven Dhaka pattern",
    land: "dhaka",
    art: null,
    palette: {
      sky: [
        ["#120d33", "#3a2f78", "#1a1140"],
        ["#2a1c5c", "#8a5aa0", "#251550"],
        ["#4a3090", "#f7b2a8", "#321c60"],
        ["#4e3ca0", "#d3c2f5", "#38206a"],
        ["#4b3a9c", "#bda9ee", "#351f66"],
      ],
      light: tone("#5b3ca8", "#ffffff", "#f2effb", "#e1d9f7", "#211645"),
      dark: tone("#7a5bd0", "#1a133d", "#292056", "#3c3076", "#f1edfd"),
    },
  },
];

// Colours from one hue

function hsl(hue: number, saturation: number, lightness: number): string {
  const s = Math.min(1, saturation) * Math.min(lightness, 1 - lightness);
  const part = (n: number) => {
    const k = (((n + hue / 30) % 12) + 12) % 12;
    const value = lightness - s * Math.max(-1, Math.min(k - 3, 9 - k, 1));
    return Math.round(value * 255)
      .toString(16)
      .padStart(2, "0");
  };
  return `#${part(0)}${part(8)}${part(4)}`;
}

/** How well white can be read on a colour, as in WCAG. */
export function contrastWithWhite(hex: string): number {
  const [r = 0, g = 0, b = 0] = [1, 3, 5].map((at) => {
    const value = Number.parseInt(hex.slice(at, at + 2), 16) / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });
  return 1.05 / (0.2126 * r + 0.7152 * g + 0.0722 * b + 0.05);
}

/** The lightest shade, no lighter than asked for, on which white can be read. */
function deep(hue: number, saturation: number, lightness: number, contrast: number): string {
  let l = lightness;
  while (l > 0.05 && contrastWithWhite(hsl(hue, saturation, l)) < contrast) l -= 0.01;
  return hsl(hue, saturation, l);
}

const SATURATION = 0.6;

export function paletteFrom(hue: number): Palette {
  const s = SATURATION;
  return {
    sky: [
      [hsl(hue, 0.8 * s, 0.11), hsl(hue, 0.7 * s, 0.27), hsl(hue, 0.75 * s, 0.12)],
      [hsl(hue, 0.75 * s, 0.22), hsl(hue + 18, 0.5 * s, 0.52), hsl(hue, 0.7 * s, 0.16)],
      [deep(hue, 0.85 * s, 0.36, 6.5), hsl(28, 0.95, 0.8), hsl(hue, 0.7 * s, 0.21)],
      [deep(hue, s, 0.4, 6), hsl(hue, 0.9 * s, 0.85), hsl(hue, 0.75 * s, 0.24)],
      [deep(hue, s, 0.4, 6.4), hsl(hue, 0.9 * s, 0.78), hsl(hue, 0.75 * s, 0.21)],
    ],
    light: tone(
      deep(hue, Math.min(0.85, s + 0.12), 0.45, 5.4),
      "#ffffff",
      hsl(hue, 0.8 * s, 0.96),
      hsl(hue, 0.8 * s, 0.9),
      hsl(hue, 0.75 * s, 0.13),
    ),
    dark: tone(
      deep(hue, s, 0.52, 4.6),
      hsl(hue, 0.65 * s, 0.12),
      hsl(hue, 0.6 * s, 0.18),
      hsl(hue, 0.6 * s, 0.27),
      hsl(hue, 0.6 * s, 0.96),
    ),
  };
}

export function themeFrom(own: OwnTheme): Theme {
  const { id, name, hue, art, skyline } = own;
  return { id, ne: name, en: name, palette: paletteFrom(hue), land: skyline ? "place" : "plain", art };
}

/** The style sheet's variables in a theme's colours. Himal needs none. */
export function themeVariables({ palette }: Theme): Record<`--${string}`, string> {
  if (!palette) return {};
  const { light, dark } = palette;
  const both = (pick: (tone: Tone, dark: boolean) => string) =>
    `light-dark(${pick(light, false)}, ${pick(dark, true)})`;
  return {
    "--accent": both((it) => it.accent),
    "--now": both((it) => it.accent),
    "--bg": both((it) => it.bg),
    "--bar": both((it) => it.bar),
    "--selected": both((it) => it.selected),
    "--ink": both((it) => it.ink),
    "--mute": both((it, isDark) => mix(it.ink, it.bg, isDark ? 0.32 : 0.3)),
    "--line": both((it) => mix(it.bar, it.ink, 0.09)),
    "--grab": both((it, isDark) => mix(it.selected, it.ink, isDark ? 0.18 : 0.14)),
    "--thumb": both((it, isDark) => (isDark ? mix(it.selected, "#ffffff", 0.08) : "#ffffff")),
    "--switch-off": both((it, isDark) => mix(it.selected, it.ink, isDark ? 0.2 : 0.32)),
    "--moon-rim": both((it, isDark) => (isDark ? mix(it.selected, it.ink, 0.15) : "#24305a")),
    "--accent-ink": both((it, isDark) => (isDark ? mix(it.accent, "#ffffff", 0.45) : it.accent)),
  };
}
