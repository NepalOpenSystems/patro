import { computed } from "@preact/signals";
import type { RefObject } from "preact";
import { useLayoutEffect, useRef } from "preact/hooks";
import { settings } from "../settings.ts";
import {
  direction,
  language,
  monthIndex,
  monthOpen,
  rolls,
  select,
  selected,
  step,
  text,
  todaySerial,
} from "../state.ts";
import { reduceMotion } from "../ui/motion.ts";
import { type Cell, gridStart, monthCells } from "./cells.ts";

const weeks = computed(() => monthCells(monthIndex.value, settings.value));
export const monthRows = computed(() => weeks.value.length);

function DayCell({ cell, isSelected, isToday }: { cell: Cell; isSelected: boolean; isToday: boolean }) {
  return (
    <button
      type="button"
      role="gridcell"
      class="day"
      aria-label={cell.label}
      aria-selected={isSelected}
      aria-current={isToday ? "date" : undefined}
      tabIndex={isSelected ? 0 : -1}
      data-off={cell.dayOff}
      data-outside={!cell.inMonth}
      data-holiday={cell.holiday}
      onClick={() => select(cell.serial)}
    >
      <span class="day-dates">
        <span class="day-big">{cell.big}</span>
        {(cell.small || cell.monthTag) && (
          <span class="day-small">
            {cell.monthTag && <b>{cell.monthTag}</b>}
            {cell.small}
          </span>
        )}
      </span>
      {cell.tithi && (
        <span class="day-tithi" data-key={cell.keyTithi}>
          {cell.tithi}
        </span>
      )}
    </button>
  );
}

const KEYS: Readonly<Record<string, number>> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 };

/**
 * The weeks of the month. Folded, all of them lie on the first line and only the chosen one can be seen, so opening and
 * folding only moves and fades them.
 */
export function MonthGrid({ slider }: { slider: RefObject<HTMLDivElement | null> }) {
  const focusNext = useRef(false);
  const rows = weeks.value;
  const open = monthOpen.value;
  const chosen = selected.value;
  const offset = chosen - gridStart(monthIndex.value);
  const chosenRow = Math.floor(offset / 7);
  const roll = rolls.value;

  // A new week or month comes in from the side it lies on.
  useLayoutEffect(() => {
    if (slider.current) slider.current.style.transform = "";
    if (roll === 0 || direction.value === 0 || reduceMotion.value) return;
    slider.current?.animate([{ transform: `translateX(${60 * direction.value}px)`, opacity: 0 }, {}], {
      duration: 420,
      easing: "cubic-bezier(.2, .9, .3, 1)",
    });
  }, [roll, slider]);

  // The keyboard's focus stays with the chosen day.
  useLayoutEffect(() => {
    if (focusNext.current) slider.current?.querySelector<HTMLElement>('[aria-selected="true"]')?.focus();
    focusNext.current = false;
  }, [chosen, slider]);

  const onKeyDown = (event: KeyboardEvent) => {
    const by = KEYS[event.key];
    const column = offset % 7;
    if (by) select(chosen + by);
    else if (event.key === "Home") select(chosen - column);
    else if (event.key === "End") select(chosen + 6 - column);
    else if (event.key === "PageUp") step(-1);
    else if (event.key === "PageDown") step(1);
    else return;
    event.preventDefault();
    focusNext.current = true;
  };

  return (
    <div
      ref={slider}
      class="weeks"
      role="grid"
      tabIndex={-1}
      aria-label={text("पात्रो", "Calendar")}
      data-open={open}
      style={{ "--rows": open ? rows.length : 1, "--column": offset % 7, "--row": open ? chosenRow : 0 }}
      onKeyDown={onKeyDown}
    >
      <span class="day-highlight" data-today={chosen === todaySerial.value} />
      {rows.map((week, row) => (
        // biome-ignore lint/a11y/useFocusableInteractive: the days in it take the focus.
        <div
          key={row}
          role="row"
          class="week"
          lang={language.value}
          inert={!open && row !== chosenRow}
          style={{ "--row": row }}
        >
          {week.map((cell, column) =>
            cell ? (
              <DayCell
                key={cell.serial}
                cell={cell}
                isSelected={cell.serial === chosen}
                isToday={cell.serial === todaySerial.value}
              />
            ) : (
              <span key={column} />
            ),
          )}
        </div>
      ))}
    </div>
  );
}
