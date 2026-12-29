import { computed } from "@preact/signals";
import { clock } from "../calendar/names.ts";
import { local, type Place } from "../calendar/places.ts";
import { REPOSITORY } from "../links.ts";
import { settings } from "../settings.ts";
import {
  glideShift,
  home,
  instant,
  isNepali,
  language,
  now,
  openOverlay,
  other,
  place,
  placeName,
  places,
  screen,
  setLanguage,
  shift,
  showPlace,
  text,
} from "../state.ts";
import { wide } from "./layout.ts";
import { GitHubMark, Icon, PLUS } from "./parts.tsx";
import "./TopBar.css";

const SLIDERS =
  "M3.5 8H11.5M17.5 8H20.5M3.5 16H6.5M12.5 16H20.5M11.7 8A2.8 2.8 0 1 0 17.3 8A2.8 2.8 0 1 0 11.7 8Z" +
  "M6.7 16A2.8 2.8 0 1 0 12.3 16A2.8 2.8 0 1 0 6.7 16Z";
const BACK = "M3 6.5h6.5a3.5 3.5 0 0 1 0 7H6M5.8 3.5l-3 3 3 3";

/** Home, and one more place: the one the sky shows, or else the first of the others. */
const chips = computed<readonly Place[]>(() => {
  const away = place.value === home.value ? null : place.value;
  const second = away ?? (settings.value.showSecondClock ? other.value : null);
  return second ? [home.value, second] : [home.value];
});

function PlaceChip({ of }: { of: Place }) {
  const { serial, minute } = local(of, now.value);
  const days = serial - local(home.value, now.value).serial;
  const relative = days < 0 ? `, ${text("हिजो", "yesterday")}` : days > 0 ? `, ${text("भोलि", "tomorrow")}` : "";
  return (
    <button
      type="button"
      class="chip press"
      aria-pressed={other.value !== null && of === place.value}
      onClick={() => showPlace(of)}
    >
      <span>{placeName(of) + relative}</span>
      <strong>{clock(minute, language.value)}</strong>
    </button>
  );
}

export function TopBar() {
  return (
    <div class="top-bar">
      <div class="chips">
        {chips.value.map((it) => (
          <PlaceChip key={it.id} of={it} />
        ))}
        {!other.value && (
          <button
            type="button"
            class="chip chip-add press"
            aria-label={text("ठाउँ थप्नुहोस्", "Add place")}
            onClick={() => openOverlay("places")}
          >
            <Icon path={PLUS} size={20} stroke={2.2} />
          </button>
        )}
      </div>
      {/* A phone has no room for it here. There it is in Settings. */}
      {wide.value && (
        <a
          class="icon-button press"
          href={REPOSITORY}
          target="_blank"
          rel="noreferrer"
          aria-label={text("GitHub मा पात्रोको कोड", "Patro’s code on GitHub")}
          title="GitHub"
        >
          <GitHubMark />
        </a>
      )}
      <button
        type="button"
        class="icon-button language press"
        lang={isNepali.value ? "en" : "ne"}
        aria-label={isNepali.value ? "EN, switch to English" : "नेपालीमा हेर्नुहोस्"}
        onClick={() => setLanguage(isNepali.value ? "en" : "ne")}
      >
        {isNepali.value ? "EN" : "ने"}
      </button>
      <button
        type="button"
        class="icon-button press"
        aria-label={text("सेटिङ", "Settings")}
        onClick={() => openOverlay("settings")}
      >
        <Icon path={SLIDERS} />
      </button>
    </div>
  );
}

const isAway = computed(() => Math.abs(shift.value) >= 10 && (wide.value || screen.value === "today"));

/** While the time is dragged, what it would be in the other places. A press comes back to now. */
export function OtherClocks() {
  const others = places.value.filter((it) => it !== place.value).slice(0, 2);
  return (
    <button
      type="button"
      class="other-clocks press"
      data-shown={isAway.value}
      inert={!isAway.value}
      title={text("अहिलेमा फर्कनुहोस्", "Back to now")}
      onClick={() => glideShift(0)}
    >
      {isAway.value &&
        others.map((it) => (
          <span key={it.id}>
            {placeName(it)} <strong>{clock(local(it, instant.value).minute, language.value)}</strong>
          </span>
        ))}
      <span class="hidden-label">{text("अहिलेमा फर्कनुहोस्", "Back to now")}</span>
      <Icon path={BACK} size={16} stroke={1.8} />
    </button>
  );
}
