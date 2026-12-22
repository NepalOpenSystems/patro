import { useEffect, useLayoutEffect, useRef, useState } from "preact/hooks";
import { day as dayOf, type PatroDay } from "../calendar/calendar.ts";
import type { Language } from "../calendar/names.ts";
import { day as shownDay, turnTo } from "../state.ts";
import { reduceMotion } from "../ui/motion.ts";
import { bounds, current, type Field, label, pick, typed } from "./wheels.ts";

/** Older browsers have no scrollend, so there a pause stands for it. */
const SCROLL_END = "onscrollend" in window;

/** Height of a row, as in convert.css. */
const ROW = 44;

// Only the wheel the person touched last may turn the date. Every other scroll is us keeping a wheel in step.
let hand: (() => void) | null = null;

/** Stops whatever wheel is still rolling. */
export function dropHand(): void {
  hand?.();
  hand = null;
}

/** How far a key turns. The wheel shows smaller values above, so Up goes back. */
function keyStep(key: string, field: Field): number {
  const page = field.endsWith("Month") ? 3 : field.endsWith("Year") ? 10 : 7;
  const steps: Record<string, number> = {
    ArrowUp: -1,
    ArrowDown: 1,
    PageUp: -page,
    PageDown: page,
    Home: -1000,
    End: 1000,
  };
  return steps[key] ?? 0;
}

/**
 * A column of dates that scrolls and snaps as the browser does, with the chosen one in the middle. Day and year wheels
 * can also be typed into.
 */
export function Wheel({ field, name, day, lang }: { field: Field; name: string; day: PatroDay; lang: Language }) {
  const box = useRef<HTMLDivElement>(null);
  const scroller = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLInputElement>(null);
  /** The day the wheel was on when it started rolling, so that turning away and back returns to it. Null at rest. */
  const anchor = useRef<number | null>(null);
  const idle = useRef(0);
  const [draft, setDraft] = useState<string | null>(null);

  const { min, max } = bounds(day, field);
  const value = current(day, field);
  const typeable = !field.endsWith("Month");
  const text = label(field, value, lang);

  /** Puts the chosen value in the middle, unless the person is the one moving the wheel. */
  const sync = () => {
    const wheel = scroller.current;
    if (!wheel || anchor.current !== null) return;
    const now = shownDay.peek();
    wheel.scrollTop = (current(now, field) - bounds(now, field).min) * ROW;
  };
  const rest = () => {
    clearTimeout(idle.current);
    anchor.current = null;
    box.current?.removeAttribute("data-moving");
    sync();
  };
  // The hand holds one function for this wheel's whole life, though the wheel draws itself again while it rolls.
  const latestRest = useRef(rest);
  latestRest.current = rest;
  const [mine] = useState(() => () => latestRest.current());
  const take = () => {
    if (hand === mine) return;
    dropHand();
    hand = mine;
  };

  useLayoutEffect(sync, [value, min, max]);
  useEffect(() => () => clearTimeout(idle.current), []);

  const onScroll = () => {
    const wheel = scroller.current;
    if (!wheel || hand !== mine) return;
    if (!SCROLL_END) {
      clearTimeout(idle.current);
      idle.current = window.setTimeout(rest, 160);
    }
    const from = anchor.current ?? shownDay.peek().serial;
    const rolled = dayOf(from);
    if (!rolled) return;
    const next = pick(from, field, bounds(rolled, field).min + Math.round(wheel.scrollTop / ROW));
    if (anchor.current === null && next === from) return;
    anchor.current = from;
    box.current?.setAttribute("data-moving", "");
    input.current?.blur();
    turnTo(next);
  };

  const onKeyDown = (event: KeyboardEvent) => {
    if (event.key === "Enter") input.current?.blur();
    const by = keyStep(event.key, field);
    if (!by) return;
    event.preventDefault();
    take();
    rest();
    const to = Math.min(max, Math.max(min, value + by));
    turnTo(pick(day.serial, field, to));
    if (draft !== null) setDraft(label(field, to, lang));
  };

  const spin = {
    "aria-label": name,
    "aria-valuemin": min,
    "aria-valuemax": max,
    "aria-valuenow": value,
    "aria-valuetext": text,
  } as const;

  return (
    <div ref={box} role="presentation" class="wheel" data-typeable={typeable} onPointerDown={take} onWheel={take}>
      {/* biome-ignore lint/a11y/noStaticElementInteractions: it is the spinbutton, or only the input's scroller. */}
      <div
        ref={scroller}
        class="wheel-scroll"
        tabIndex={typeable ? -1 : 0}
        role={typeable ? "presentation" : "spinbutton"}
        {...(typeable ? {} : spin)}
        onKeyDown={typeable ? undefined : onKeyDown}
        onScroll={onScroll}
        onScrollEnd={rest}
      >
        <div class="wheel-list">
          {typeable && (
            // Sticks over the middle row while the rows scroll under it, so a drag that starts on it still scrolls.
            <input
              ref={input}
              class="wheel-input"
              role="spinbutton"
              {...spin}
              inputMode="numeric"
              enterKeyHint="done"
              autocomplete="off"
              maxLength={4}
              value={draft ?? text}
              onFocus={(event) => {
                setDraft(text);
                event.currentTarget.select();
              }}
              // Releasing the mouse would put a cursor where everything was just selected.
              onMouseUp={(event) => event.preventDefault()}
              onBlur={() => setDraft(null)}
              onKeyDown={onKeyDown}
              onInput={(event) => {
                const entered = event.currentTarget.value;
                setDraft(entered);
                const serial = typed(day, field, entered);
                if (serial === null) return;
                take();
                rest();
                turnTo(serial);
              }}
            />
          )}
          {Array.from({ length: max - min + 1 }, (_, i) => (
            <button
              key={min + i}
              type="button"
              class="wheel-item"
              tabIndex={-1}
              aria-hidden="true"
              data-current={min + i === value}
              onClick={() => {
                take();
                input.current?.blur();
                scroller.current?.scrollTo({ top: i * ROW, behavior: reduceMotion.value ? "instant" : "smooth" });
              }}
            >
              <span>{label(field, min + i, lang)}</span>
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
