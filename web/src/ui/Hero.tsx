import { adMonthShort, MONTHS, number, WEEKDAYS } from "../calendar/names.ts";
import { settings } from "../settings.ts";
import { day, isCalendar, isNepali, language, rolls } from "../state.ts";
import "./Hero.css";

interface BigDate {
  readonly lang: "ne" | "en";
  readonly day: string;
  readonly month: string;
  readonly weekday: string;
}

function DateBlock({ date, main }: { date: BigDate; main: boolean }) {
  return (
    // A new key on every roll plays the animation again.
    <div key={rolls.value} class={`date ${main ? "date-main" : ""} ${rolls.value > 0 ? "date-roll" : ""}`}>
      <span class="date-day" lang={date.lang}>
        {date.day}
      </span>
      <span class="date-month">{date.month}</span>
      <span class="date-weekday" lang={date.lang}>
        {date.weekday}
      </span>
    </div>
  );
}

/** The two dates. The chosen language's date is the big one. */
export function HeroDates() {
  const it = day.value;
  const lang = language.value;
  const nepali: BigDate = {
    lang: "ne",
    day: number(it.day, "ne"),
    month: `${MONTHS[lang][it.month]} ${number(it.year, lang)}`,
    weekday: WEEKDAYS.ne[it.weekday] ?? "",
  };
  const english: BigDate = {
    lang: "en",
    day: String(it.adDay),
    month: `${adMonthShort(it.adMonth)} ${it.adYear}`,
    weekday: WEEKDAYS.en[it.weekday] ?? "",
  };
  return (
    <>
      <DateBlock date={isNepali.value ? nepali : english} main />
      {settings.value.showSecondDate && <DateBlock date={isNepali.value ? english : nepali} main={false} />}
    </>
  );
}

export function Hero() {
  return (
    <div class="hero" data-shown={isCalendar.value}>
      <HeroDates />
    </div>
  );
}
