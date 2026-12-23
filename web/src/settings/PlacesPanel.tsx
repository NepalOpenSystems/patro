import { useComputed, useSignal } from "@preact/signals";
import { useLayoutEffect, useMemo, useRef, useState } from "preact/hooks";
import { clock } from "../calendar/names.ts";
import { local, type Place } from "../calendar/places.ts";
import { giveFeedback } from "../feedback/feedback.ts";
import { fullText, here, home, instant, language, places, text, togglePlace } from "../state.ts";
import { say } from "../ui/Toast.tsx";
import { findWith, fold, groups } from "./find.ts";
import "./settings.css";

/** Whether a row is near enough to the screen to be drawn, as `content-visibility: auto` tells it. */
function useDrawn() {
  const row = useRef<HTMLLabelElement>(null);
  const drawn = useSignal(false);
  useLayoutEffect(() => {
    const { current: it } = row;
    if (!it) return;
    if (!("oncontentvisibilityautostatechange" in it)) {
      drawn.value = true;
      return;
    }
    const tell = (event: Event) => {
      drawn.value = !(event as ContentVisibilityAutoStateChangeEvent).skipped;
    };
    it.addEventListener("contentvisibilityautostatechange", tell);
    return () => it.removeEventListener("contentvisibilityautostatechange", tell);
  }, []);
  return { row, drawn };
}

function PlaceRow({ place }: { place: Place }) {
  const locked = useComputed(() => place === home.value).value;
  const listed = useComputed(() => places.value.includes(place)).value;
  const { row, drawn } = useDrawn();
  // A signal as a child changes its own text only, without drawing the row again. A time zone is read only once the row
  // is on screen.
  const time = useComputed(() => (drawn.value ? clock(local(place, instant.value).minute, language.value) : ""));
  return (
    <label ref={row} class="place-row">
      <span class="setting-words">
        <span class="place-name">{text(place.ne, place.en)}</span>
        <span class="place-country">{text(place.countryNe, place.countryEn)}</span>
      </span>
      <span class="place-time">{time}</span>
      <input
        type="checkbox"
        checked={listed}
        disabled={locked}
        onChange={(event) => {
          if (togglePlace(place)) return;
          event.currentTarget.checked = false;
          say(fullText());
        }}
      />
      {locked && <span class="hidden-label">{text("सधैँ रहन्छ", "Always included")}</span>}
    </label>
  );
}

const rows = (list: readonly Place[]) => list.map((place) => <PlaceRow key={place.id} place={place} />);

export function PlacesPanel() {
  const [query, setQuery] = useState("");
  // As they were when the picker opened, so that no row moves from under the finger.
  const [yours] = useState(() => places.peek());
  const { value: shownIn } = language;
  const all = useMemo(() => groups(yours, here, shownIn), [yours, shownIn]);
  const found = fold(query) ? findWith(here, query) : null;
  const wanted = query.trim();
  const hint = text("सहर वा देश खोज्नुहोस्", "Find a city or country");

  const search = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const scroller = search.current?.closest(".dialog-scroll");
    if (scroller) scroller.scrollTop = 0;
  }, [query]);

  return (
    <>
      <div ref={search} class="place-search">
        <input
          type="search"
          aria-label={hint}
          placeholder={hint}
          autocomplete="off"
          value={query}
          onInput={(event) => setQuery(event.currentTarget.value)}
        />
      </div>
      <div class="place-none" role="status">
        {found?.length === 0 && (
          <>
            <b>{text(`“${wanted}” भेटिएन`, `“${wanted}” is not here yet`)}</b>
            <p>{text("भन्नुहोस्, हामी थप्छौँ।", "Tell us and we will add it.")}</p>
            <button type="button" class="main-button press" onClick={() => giveFeedback("idea", wanted)}>
              {text("यो ठाउँ थपिदिनुहोस्", "Ask for this place")}
            </button>
          </>
        )}
      </div>
      {found ? (
        <div key="found">{rows(found)}</div>
      ) : (
        [
          [text("तपाईंका ठाउँ", "Your places"), all.yours] as const,
          [text("धेरैले राख्ने", "Popular"), all.popular] as const,
          [text("सबै ठाउँ", "All places"), all.rest] as const,
        ].map(
          ([title, list], at) =>
            list.length > 0 && (
              <section key={at} class="place-group">
                <h3>{title}</h3>
                {rows(list)}
              </section>
            ),
        )
      )}
    </>
  );
}
