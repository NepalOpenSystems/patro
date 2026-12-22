import { useLayoutEffect, useRef } from "preact/hooks";
import { isAsking } from "../account/ask.ts";
import { KeepChoices } from "../account/KeepChoices.tsx";
import { FIRST_YEAR } from "../calendar/calendar.ts";
import { MONTHS, number, WEEKDAYS, WEEKDAYS_SHORT } from "../calendar/names.ts";
import { settings } from "../settings.ts";
import {
  backToToday,
  glideShift,
  language,
  monthIndex,
  monthOpen,
  selected,
  shift,
  step,
  text,
  todaySerial,
  toggleMonth,
} from "../state.ts";
import { wide } from "../ui/layout.ts";
import { reduceMotion } from "../ui/motion.ts";
import { ARROW_LEFT, ARROW_RIGHT, Icon, PillButton } from "../ui/parts.tsx";
import { adSpan } from "./cells.ts";
import { useCalendarDrag } from "./drag.ts";
import { HolidayList } from "./HolidayList.tsx";
import { MonthGrid, monthRows } from "./MonthGrid.tsx";
import { TithiBlock } from "./TithiBlock.tsx";
import { Upcoming } from "./Upcoming.tsx";
import "./CalendarSheet.css";

function Handle() {
  return (
    <button
      type="button"
      class="handle"
      aria-label={
        monthOpen.value ? text("हप्ता मात्र देखाउनुहोस्", "Show one week") : text("पूरा महिना देखाउनुहोस्", "Show full month")
      }
      onClick={toggleMonth}
    />
  );
}

function Header() {
  const lang = language.value;
  const index = monthIndex.value;
  const isAway = selected.value !== todaySerial.value || Math.abs(shift.value) >= 1;
  return (
    <div class="month-head">
      <h2 aria-live="polite">
        {MONTHS[lang][index % 12]} {number(FIRST_YEAR + Math.floor(index / 12), lang)}
        <small lang="en">{adSpan(index)}</small>
      </h2>
      {wide.value && isAway && (
        <PillButton
          onClick={() => {
            backToToday();
            glideShift(0);
          }}
        >
          {text("आज", "Today")}
        </PillButton>
      )}
      <button type="button" class="icon-button press" aria-label={text("अघिल्लो", "Previous")} onClick={() => step(-1)}>
        <Icon path={ARROW_LEFT} size={20} stroke={2.2} />
      </button>
      <button type="button" class="icon-button press" aria-label={text("अर्को", "Next")} onClick={() => step(1)}>
        <Icon path={ARROW_RIGHT} size={20} stroke={2.2} />
      </button>
    </div>
  );
}

function Weekdays() {
  const lang = language.value;
  return (
    <div class="weekdays" aria-hidden="true">
      {WEEKDAYS_SHORT[lang].map((name, index) => (
        <span key={WEEKDAYS.en[index]}>{name}</span>
      ))}
    </div>
  );
}

/** What the chosen day is about. Beside the sky there is room for everything. */
function Below() {
  const { showTithi, showHolidays } = settings.value;
  return (
    <>
      {showTithi && <TithiBlock />}
      {isAsking() ? <KeepChoices /> : showTithi && <Upcoming />}
      {showHolidays && (wide.value || !showTithi) && <HolidayList withToday={!showTithi} />}
    </>
  );
}

/** The calendar: one week on the Today screen, the whole month on the Month screen and beside the sky. */
export function CalendarSheet() {
  const slider = useRef<HTMLDivElement>(null);
  const below = useRef<HTMLDivElement>(null);
  const drag = useCalendarDrag((dx) => {
    const { current: weeks } = slider;
    if (!weeks) return;
    if (dx === null) {
      weeks.animate([{ transform: weeks.style.transform }, { transform: "none" }], {
        duration: 300,
        easing: "ease-out",
      });
    }
    weeks.style.transform = dx === null ? "" : `translateX(${dx * 0.6}px)`;
  });

  // The part under the weeks is laid out in its new place at once, then moves there on the same spring as the sheet.
  const height = monthOpen.value ? monthRows.value : 1;
  const lastHeight = useRef(height);
  useLayoutEffect(() => {
    const change = lastHeight.current - height;
    lastHeight.current = height;
    if (change === 0 || reduceMotion.value) return;
    below.current?.animate([{ transform: `translateY(calc(${change} * var(--cell)))` }, { transform: "none" }], {
      duration: 620,
      easing: getComputedStyle(document.documentElement).getPropertyValue("--spring"),
    });
  }, [height]);

  return (
    <div class="calendar">
      <div class="calendar-top" {...drag}>
        {!wide.value && <Handle />}
        <Header />
        <Weekdays />
        <MonthGrid slider={slider} />
      </div>
      <div class="below" ref={below}>
        <Below />
      </div>
    </div>
  );
}
