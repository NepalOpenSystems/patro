import { computed } from "@preact/signals";
import { tithiName } from "../calendar/names.ts";
import { settings } from "../settings.ts";
import { language, select, selected, text } from "../state.ts";
import { MoonIcon } from "../ui/parts.tsx";
import { bothDates, inDays, nextTithis } from "./ahead.ts";

const next = computed(() => nextTithis(selected.value));

/** The next Ekadashi, Purnima and Aunsi. */
export function Upcoming() {
  const lang = language.value;
  return (
    <section class="upcoming" aria-label={text("आउने तिथि", "Coming up")}>
      {next.value.map(({ day, days }) => (
        <button key={day.serial} type="button" class="press" onClick={() => select(day.serial, 1)}>
          <strong>
            {/* The middle of the tithi, which is close enough at this size. */}
            <MoonIcon elongation={day.tithi.index * 12 + 6} size={16} />
            {tithiName(day.tithi.index, lang)}
          </strong>
          <span>{inDays(days, lang)}</span>
          <span>{bothDates(day, lang, settings.value.showSecondDate)}</span>
        </button>
      ))}
    </section>
  );
}
