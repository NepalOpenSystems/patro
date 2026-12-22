import { settings } from "../settings.ts";
import { day, language, select, selected, text } from "../state.ts";
import { bothDates, inDays, nextHolidays } from "./ahead.ts";

/** The next holidays. `withToday` puts the chosen day's own holiday on top, for when no tithi block shows it. */
export function HolidayList({ withToday }: { withToday: boolean }) {
  const lang = language.value;
  const today = withToday ? day.value.holiday : null;
  return (
    <section class="holidays" aria-label={text("आउने बिदा", "Coming holidays")}>
      {today && <h3 class="holiday-name">{today[lang]}</h3>}
      {nextHolidays(selected.value, 3).map(({ day: it, days }) => (
        <button key={it.serial} type="button" class="press" onClick={() => select(it.serial, 1)}>
          <strong>{it.holiday?.[lang]}</strong>
          <span>{bothDates(it, lang, settings.value.showSecondDate)}</span>
          <span class="holiday-days">{inDays(days, lang)}</span>
        </button>
      ))}
    </section>
  );
}
