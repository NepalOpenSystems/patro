import { computed } from "@preact/signals";
import { moonNight, moonPath, moonTimes, sunDay } from "../calendar/astronomy.ts";
import { clock, number, paksha, tithiName } from "../calendar/names.ts";
import { settings } from "../settings.ts";
import {
  day,
  glideShift,
  instant,
  isLive,
  language,
  minute,
  monthOpen,
  place,
  selected,
  shift,
  text,
} from "../state.ts";
import { wide } from "../ui/layout.ts";
import { elongationIn, type TithiSpan, tithiOfDay, tithiRunning, untilText } from "./tithi.ts";

// While the time is dragged, the tithi is searched for again only when the time leaves the one already found.
let running: TithiSpan | null = null;
const tithi = computed(() => {
  if (!isLive.value) return tithiOfDay(day.value);
  const at = instant.value;
  if (!running || at < running.start || at >= running.end) running = tithiRunning(at);
  return running;
});

const elongation = computed(() =>
  isLive.value ? elongationIn(tithi.value, instant.value) : day.value.tithi.elongation,
);
const litPath = computed(() => moonPath(Math.round(elongation.value * 4) / 4, 33));
const litPercent = computed(() => Math.round((1 - Math.cos((elongation.value * Math.PI) / 180)) * 50));

const moonrise = computed(() => moonTimes(selected.value, place.value));
/** The minute to look for the moon. When there is none to see, still a dark one. */
const best = computed(
  () => moonNight(selected.value, place.value) ?? Math.round(sunDay(selected.value, place.value).set + 100),
);
const isThere = computed(() => Math.abs(minute.value - best.value) < 3);

/** The moon of the moment. A press takes the sky to the best minute to see it, and another one back. */
function MoonOrb() {
  return (
    <button
      type="button"
      class="moon-orb"
      aria-label={
        isThere.value
          ? text("अहिलेको आकाशमा फर्कनुहोस्", "Back to the sky now")
          : text("आकाशमा चन्द्रमा हेर्नुहोस्", "See the moon in the sky")
      }
      onClick={() => glideShift(isThere.value ? 0 : shift.value + best.value - minute.value)}
    >
      <svg class="moon-icon" aria-hidden="true" viewBox="-34 -34 68 68">
        <circle class="moon-off" r="33" />
        <path class="moon-on" d={litPath} />
        <g class="moon-off" opacity="0.13">
          <circle cx="-9" cy="-10" r="7" />
          <circle cx="8" cy="4" r="9" />
          <circle cx="-7" cy="14" r="4" />
        </g>
        <circle class="moon-rim" r="32.5" />
      </svg>
    </button>
  );
}

function MoonLine() {
  const lang = language.value;
  const { rise, set } = moonrise.value;
  const lit = litPercent.value;
  if (lit < 2) return <p>{text("आज राति चन्द्रमा देखिँदैन", "No moon to see tonight")}</p>;
  const time = clock(rise ?? set ?? 0, lang);
  const share = text(`${number(lit, "ne")}% उज्यालो`, `${lit}% lit`);
  // Far north the moon can stay up, or down, all day.
  if (rise === null && set === null) return <p>{share}</p>;
  return (
    <p>
      {rise === null ? text("चन्द्रास्त", "Moonset") : text("चन्द्रोदय", "Moonrise")} {time}, {share}
    </p>
  );
}

export function TithiBlock() {
  const lang = language.value;
  const { holiday } = day.value;
  const { index } = tithi.value;
  return (
    <section class="tithi" aria-label={text("तिथि", "Tithi")}>
      <MoonOrb />
      <div>
        <h3>
          {tithiName(index, lang)} <small>{paksha(index, lang)}</small>
        </h3>
        <p>{untilText(tithi.value, place.value, selected.value, lang)}</p>
        {(wide.value || !monthOpen.value) && <MoonLine />}
        {settings.value.showHolidays && holiday && <p class="holiday-name">{holiday[lang]}</p>}
      </div>
    </section>
  );
}
