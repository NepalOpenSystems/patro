import type { ComponentChildren } from "preact";
import { moonPath } from "../calendar/astronomy.ts";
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

export const ARROW_LEFT = "M12.5 4l-6 6 6 6";
export const ARROW_RIGHT = "M7.5 4l6 6-6 6";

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
  options: readonly (readonly [value: T, label: string])[];
  onPick: (value: T, event: MouseEvent) => void;
}) {
  const index = options.findIndex(([it]) => it === value);
  return (
    <fieldset class="segments" style={{ "--count": options.length, "--index": index }}>
      <legend class="hidden-label">{label}</legend>
      <span class="segments-thumb" />
      {options.map(([it, name]) => (
        <button key={it} type="button" aria-pressed={it === value} onClick={(event) => onPick(it, event)}>
          {name}
        </button>
      ))}
    </fieldset>
  );
}
