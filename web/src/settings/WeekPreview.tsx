import { useEffect, useRef } from "preact/hooks";
import { day as dayOf, type PatroDay } from "../calendar/calendar.ts";
import { adMonthShort, clock, digits, isKeyTithi, tithiName } from "../calendar/names.ts";
import { local, type Place } from "../calendar/places.ts";
import { settings } from "../settings.ts";
import { home, language, now, other, placeName, todaySerial } from "../state.ts";
import { reduceMotion } from "../ui/motion.ts";
import { todayIn } from "./today.ts";

function Clock({ place }: { place: Place }) {
  return (
    <span>
      {placeName(place)} <b>{clock(local(place, now.value).minute, language.value)}</b>
    </span>
  );
}

function Day({ day, index }: { day: PatroDay; index: number }) {
  const lang = language.value;
  const nepali = lang === "ne";
  return (
    <span
      class="preview-day"
      style={{ "--i": index }}
      data-today={day.serial === todaySerial.value}
      data-saturday={day.weekday === 6}
      data-holiday={day.holiday !== null}
    >
      <span class="preview-date">
        <span class="preview-number">{nepali ? digits(day.day) : day.adDay}</span>
        <span class="preview-second">
          {nepali && day.adDay === 1 && <b>{adMonthShort(day.adMonth)}</b>}
          <span>{nepali ? day.adDay : digits(day.day)}</span>
        </span>
      </span>
      <span class="preview-tithi" data-key={isKeyTithi(day.tithi.index)}>
        {tithiName(day.tithi.index, lang)}
      </span>
      {day.holiday && <span class="preview-dot" />}
    </span>
  );
}

/** This week as the calendar will show it. What a switch turns off folds away, one day after the other. */
export function WeekPreview() {
  const box = useRef<HTMLDivElement>(null);
  const { font, showTithi, showHolidays, showSecondDate, showSecondClock } = settings.value;
  const today = todayIn(home, now.value);
  const week = Array.from({ length: 7 }, (_, i) => dayOf(today.serial - today.weekday + i));

  // The week writes itself again in a new font, but not when the panel opens.
  const shownFont = useRef(font);
  useEffect(() => {
    if (shownFont.current === font) return;
    shownFont.current = font;
    if (reduceMotion.value) return;
    box.current?.animate([{ opacity: 0, translate: "0 5px" }, {}], { duration: 400, easing: "ease-out" });
  }, [font]);

  return (
    <div
      class="preview"
      aria-hidden="true"
      data-tithi={showTithi}
      data-holidays={showHolidays}
      data-second={showSecondDate}
      data-clock={showSecondClock}
    >
      <div ref={box}>
        <div class="preview-clocks">
          <Clock place={home} />
          <Clock place={other} />
        </div>
        <div class="preview-week">
          {week.map((day, index) => day && <Day key={day.serial} day={day} index={index} />)}
        </div>
      </div>
    </div>
  );
}
