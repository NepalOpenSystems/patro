import { useState } from "preact/hooks";
import { clock, digits } from "../calendar/names.ts";
import { KATHMANDU, local, type Place, placeById } from "../calendar/places.ts";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { fullText, here, isFull, isNepali, language, now, placeName, text, theme } from "../state.ts";
import { CROSS, Icon, PLUS, TICK } from "../ui/parts.tsx";
import { say, Toast } from "../ui/Toast.tsx";
import { findWith } from "./find.ts";

const LENS = "M9.5 3.5a6 6 0 1 0 0 12 6 6 0 0 0 0-12M14 14l4.5 4.5";
/** Where most Nepalis abroad live. */
const COMMON = ["doh", "dxb", "kul", "tyo", "syd", "nyc", "lon", "sel"].map(placeById).filter((it) => it !== undefined);
const MOST_PANES = 4;
const MOST_CHIPS = 9;

const abroad = here !== KATHMANDU;

function Pane({ place }: { place: Place }) {
  const { serial, minute } = local(place, now.value);
  return (
    <span class="place-pane">
      <SkyPicture
        theme={theme.value}
        place={place}
        serial={serial}
        minute={Math.floor(minute)}
        crop={[196, 212, 194, 112]}
      />
      <span class="place-pane-words">
        <span>{placeName(place)}</span>
        <b>{clock(minute, language.value)}</b>
      </span>
    </span>
  );
}

function addWords(picked: readonly Place[]): string {
  const [first] = picked;
  if (!first) return text("नेपालको समयबाट सुरु गर्नुहोस्", "Start with Nepal time");
  if (picked.length === 1) return text(`${first.ne} थप्नुहोस्`, `Add ${first.en}`);
  return text(`${digits(picked.length)} ठाउँ थप्नुहोस्`, `Add ${picked.length} places`);
}

/**
 * The second question on first open. The place is a guess from the time zone, and it is added only when the person says
 * so.
 */
export function PlaceQuestion({ onAnswer }: { onAnswer: (places: readonly Place[]) => void }) {
  const [picked, setPicked] = useState<readonly Place[]>(abroad ? [here] : []);
  const [query, setQuery] = useState<string | null>(null);

  const suggested = [
    ...new Set([...(abroad ? [here] : []), ...picked.filter((it) => !COMMON.includes(it)), ...COMMON]),
  ];
  const shown = query?.trim() ? findWith(here, query).filter((it) => it !== KATHMANDU) : suggested;
  const more = text("अरू ठाउँ पनि?", "Any other places?");
  const hint = text("सहर वा देश खोज्नुहोस्", "Find a city or country");

  function flip(place: Place) {
    if (picked.includes(place)) setPicked(picked.filter((other) => other !== place));
    // Nepal is always added, so it takes one of the places.
    else if (isFull([KATHMANDU, ...picked].map((it) => it.id))) say(fullText());
    else setPicked([...picked, place]);
  }

  return (
    <>
      <div class="place-panes" aria-hidden="true">
        {[...picked, KATHMANDU].slice(-MOST_PANES).map((it) => (
          <Pane key={it.id} place={it} />
        ))}
      </div>
      <h2 id="welcome-title">
        {abroad
          ? text(`तपाईं ${here.ne}मा हुनुहुन्छ जस्तो छ`, `Looks like you are in ${here.en}`)
          : text("तपाईं नेपालमा हुनुहुन्छ जस्तो छ", "Looks like you are in Nepal")}
      </h2>
      <p class="place-why">
        {abroad
          ? text(
              `पात्रोमा थप्ने? नेपालको र ${here.ne}को समय सँगै देखिन्छ।`,
              `Add it to your calendar? You will see ${here.en} and Nepal side by side.`,
            )
          : text(
              "पात्रो तयार छ। विदेशमा आफन्त छन् भने त्यहाँको समय पनि राख्नुहोस्।",
              "Your calendar is ready. Family abroad? Keep their time here too.",
            )}
      </p>
      <div class="place-more">
        {query === null ? (
          <span>{more}</span>
        ) : (
          <input
            type="search"
            aria-label={hint}
            placeholder={hint}
            autocomplete="off"
            value={query}
            ref={(it) => {
              if (it && !query) it.focus({ preventScroll: true });
            }}
            onInput={(event) => setQuery(event.currentTarget.value)}
          />
        )}
        <button
          type="button"
          class="icon-button press"
          aria-expanded={query !== null}
          aria-label={query === null ? text("ठाउँ खोज्नुहोस्", "Find a place") : text("खोज बन्द गर्नुहोस्", "Close search")}
          onClick={() => setQuery(query === null ? "" : null)}
        >
          <Icon path={query === null ? LENS : CROSS} size={22} box={query === null ? 22 : 20} />
        </button>
      </div>
      <fieldset class="place-chips">
        <legend class="hidden-label">{more}</legend>
        {shown.slice(0, isNepali.value ? MOST_CHIPS : MOST_CHIPS - 1).map((it) => {
          const chosen = picked.includes(it);
          return (
            <button key={it.id} type="button" aria-pressed={chosen} onClick={() => flip(it)}>
              <Icon path={chosen ? TICK : PLUS} size={16} box={20} stroke={2.8} />
              {text(it.ne, it.en)}
            </button>
          );
        })}
        <p role="status">{shown.length === 0 && text("यो नामको ठाउँ भेटिएन", "No place with that name")}</p>
      </fieldset>
      <button type="button" class="main-button wide-button press" onClick={() => onAnswer(picked)}>
        {addWords(picked)}
      </button>
      {picked.length > 0 && (
        <button type="button" class="quiet-button" onClick={() => onAnswer([])}>
          {text("अहिले होइन", "Not now")}
        </button>
      )}
      <Toast />
    </>
  );
}
