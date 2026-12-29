import type { ComponentChildren } from "preact";
import { moonPath } from "../calendar/astronomy.ts";
import { text } from "../state.ts";
import "./parts.css";

/** A line icon in the design's own style, drawn from one path. */
export function Icon({
  path,
  size = 24,
  box = size,
  stroke = 2,
}: {
  path: string;
  size?: number;
  box?: number;
  stroke?: number;
}) {
  return (
    <svg
      aria-hidden="true"
      width={size}
      height={size}
      viewBox={`0 0 ${box} ${box}`}
      fill="none"
      stroke="currentColor"
      stroke-width={stroke}
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      <path d={path} />
    </svg>
  );
}

const GITHUB =
  "M12 .3a12 12 0 0 0-3.8 23.4c.6.1.8-.3.8-.6v-2c-3.3.7-4-1.6-4-1.6-.6-1.4-1.4-1.8-1.4-1.8-1-.7.1-.7.1-.7 1.2 0 1.9 1.2 1.9" +
  " 1.2 1 1.8 2.8 1.3 3.5 1 0-.8.4-1.3.7-1.6-2.7-.3-5.5-1.3-5.5-6 0-1.2.5-2.3 1.3-3.1-.2-.4-.6-1.6 0-3.2 0 0 1-.3 3.4 1.2a11.5" +
  " 11.5 0 0 1 6 0c2.3-1.5 3.3-1.2 3.3-1.2.6 1.6.2 2.8 0 3.2.9.8 1.3 1.9 1.3 3.2 0 4.6-2.8 5.6-5.5 5.9.5.4.9 1 .9 2.2v3.3c0 .3" +
  ".1.7.8.6A12 12 0 0 0 12 .3";

export function GitHubMark() {
  return (
    <svg aria-hidden="true" width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
      <path d={GITHUB} />
    </svg>
  );
}

export const ARROW_LEFT = "M12.5 4l-6 6 6 6";
export const ARROW_RIGHT = "M7.5 4l6 6-6 6";
export const PLUS = "M10 4v12M4 10h12";
export const CROSS = "M5 5l10 10M15 5L5 15";
export const TICK = "M4.5 10.5l3.8 3.8 7.2-8";

/** The moon as it looks at an angle from the sun, in degrees. */
export function MoonIcon({ elongation, size }: { elongation: number; size: number }) {
  const r = size / 2 - 0.5;
  return (
    <svg
      aria-hidden="true"
      class="moon-icon"
      width={size}
      height={size}
      viewBox={`${-size / 2} ${-size / 2} ${size} ${size}`}
    >
      <circle class="moon-off" r={r} />
      <path class="moon-on" d={moonPath(elongation, r)} />
      <circle class="moon-rim" r={r} />
    </svg>
  );
}

/** The head of a page that fills a phone. */
export function BackButton({ onClick }: { onClick: () => void }) {
  return (
    <button type="button" class="icon-button press" aria-label={text("पछाडि", "Back")} onClick={onClick}>
      <Icon path="M14.5 5L8 12l6.5 7" />
    </button>
  );
}

export function PillButton({ onClick, children }: { onClick: () => void; children: ComponentChildren }) {
  return (
    <button type="button" class="pill press" onClick={onClick}>
      {children}
    </button>
  );
}

/** A row of choices with a thumb that springs to the chosen one. */
export function Segments<T extends string>({
  label,
  value,
  options,
  onPick,
}: {
  label: string;
  value: T;
  /** With an icon, the label is only read out. */
  options: readonly (readonly [value: T, label: string, icon?: string])[];
  onPick: (value: T, event: MouseEvent) => void;
}) {
  const index = options.findIndex(([it]) => it === value);
  return (
    <fieldset class="segments" style={{ "--count": options.length, "--index": index }}>
      <legend class="hidden-label">{label}</legend>
      <span class="segments-thumb" />
      {options.map(([it, name, icon]) => (
        <button
          key={it}
          type="button"
          aria-label={icon && name}
          aria-pressed={it === value}
          onClick={(event) => onPick(it, event)}
        >
          {icon ? <Icon path={icon} size={22} box={24} /> : name}
        </button>
      ))}
    </fieldset>
  );
}
