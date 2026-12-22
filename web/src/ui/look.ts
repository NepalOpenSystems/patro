import { effect } from "@preact/signals";
import { type FontChoice, type Look, settings, update } from "../settings.ts";
import { theme } from "../state.ts";
import { themeVariables } from "../theme/themes.ts";
import { reduceMotion } from "./motion.ts";

const root = document.documentElement;
const systemDark = matchMedia("(prefers-color-scheme: dark)");
const isDark = (look: Look) => look === "dark" || (look === "auto" && systemDark.matches);

effect(() => {
  const { look, font, language } = settings.value;
  root.dataset.look = look;
  root.dataset.font = font;
  root.lang = language;
});

let toned: string[] = [];
let toning = 0;
let shownTheme = "";

// The panels take the colours of the theme. They change slowly when another theme is picked, but not when one is made
// and its colour is dragged, nor when the look changes, which has its own animation.
effect(() => {
  const { id } = theme.value;
  const variables = Object.entries(themeVariables(theme.value));
  if (shownTheme && shownTheme !== id) {
    root.dataset.toning = "";
    clearTimeout(toning);
    toning = window.setTimeout(() => delete root.dataset.toning, 800);
  }
  shownTheme = id;
  for (const name of toned) root.style.removeProperty(name);
  for (const [name, value] of variables) root.style.setProperty(name, value);
  toned = variables.map(([name]) => name);
});

/** Changes between light and dark as a circle that opens from the point that was pressed. */
export function setLook(look: Look, event: MouseEvent): void {
  const changes = isDark(look) !== isDark(settings.value.look);
  if (!changes || reduceMotion.value || !document.startViewTransition) {
    update({ look });
    return;
  }
  const { clientX: x, clientY: y } = event;
  const radius = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
  const transition = document.startViewTransition(() => update({ look }));
  transition.ready.then(
    () => {
      root.animate(
        { clipPath: [`circle(0 at ${x}px ${y}px)`, `circle(${radius}px at ${x}px ${y}px)`] },
        { duration: 700, easing: "cubic-bezier(.45, .05, .3, 1)", pseudoElement: "::view-transition-new(root)" },
      );
    },
    () => {}, // Skipped, such as when the tab is hidden. The look has changed all the same.
  );
}

export const FONTS: Record<FontChoice, { name: string; family: string }> = {
  anek: { name: "Anek", family: '"Anek Devanagari"' },
  mukta: { name: "Mukta", family: '"Mukta"' },
  noto: { name: "Noto Sans", family: '"Noto Sans Devanagari"' },
  baloo: { name: "Baloo 2", family: '"Baloo 2"' },
};
