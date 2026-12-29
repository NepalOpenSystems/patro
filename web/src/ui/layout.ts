import { computed, effect, signal } from "@preact/signals";

/** Height of the bottom bar on phones, as in styles.css. */
const BAR = 78;

/** Whether something lies at the foot of the sheet. On phones the sky gives way to it, not the calendar. */
export const hasFooter = signal(false);

const size = signal({ width: innerWidth, height: innerHeight });
addEventListener("resize", () => {
  size.value = { width: innerWidth, height: innerHeight };
});

const sideBySide = matchMedia("(min-width: 900px), (min-width: 640px) and (max-height: 540px)");

/** Room for the sky and a panel side by side: desktops, tablets on their side, and phones on their side. */
export const wide = signal(sideBySide.matches);
sideBySide.addEventListener("change", () => {
  wide.value = sideBySide.matches;
});

const clamp = (value: number, low: number, high: number) => Math.min(high, Math.max(low, value));

/** The room it takes on phones: less on a short one, and none where the calendar needs all there is. */
export const footer = computed(() => {
  const { height } = size.value;
  if (!hasFooter.value || wide.value || height < 620) return 0;
  return height < 700 ? 58 : 76;
});

/**
 * Sizes in CSS pixels. `unit` is one pixel of the 390 wide phone design: the sky and the big dates are laid out in it.
 * The sheet positions are measured from the top of the window.
 */
export const layout = computed(() => {
  const { width, height } = size.value;
  const low = height - BAR - footer.value;
  if (wide.value) {
    const panel = clamp(width * 0.38, 340, 560);
    return { unit: clamp(Math.min(height / 560, (width - panel) / 400), 0.6, 2.2), panel, today: 0, month: 0, full: 0 };
  }
  const unit = clamp(width / 390, 0.8, 1.25);
  return {
    unit,
    panel: 0,
    // The smaller number leaves out what is coming up, so that a short phone still shows the sun under the dates.
    // Any lower, and the sunrise would run into the dates.
    today: clamp(
      Math.min(408 * unit, low - 345),
      Math.max(Math.min(345 * unit, low - 288), footer.value && 264 * unit),
      520,
    ),
    month: clamp(Math.min(202 * unit, height - BAR - 548), 74 * unit, 300),
    full: 74 * unit,
  };
});

// The style sheet reads the same numbers.
effect(() => {
  const { unit, panel, today, month, full } = layout.value;
  const { style } = document.documentElement;
  style.setProperty("--u", `${unit}px`);
  style.setProperty("--panel", `${panel}px`);
  style.setProperty("--footer", `${footer.value}px`);
  style.setProperty("--sheet-today", `${today}px`);
  style.setProperty("--sheet-month", `${month}px`);
  style.setProperty("--sheet-full", `${full}px`);
});
