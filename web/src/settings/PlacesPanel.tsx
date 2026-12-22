import { useComputed } from "@preact/signals";
import { useEffect, useState } from "preact/hooks";
import { clock } from "../calendar/names.ts";
import { local, PLACES, type Place } from "../calendar/places.ts";
import { home, instant, language, overlay, places, text, togglePlace } from "../state.ts";
import { findPlaces } from "./find.ts";
import "./settings.css";

const ALL: readonly Place[] = PLACES.includes(home) ? PLACES : [home, ...PLACES];

function PlaceRow({ place }: { place: Place }) {
  const locked = place.id === home.id;
  // A signal as a child changes its own text only, without drawing the row again.
  const time = useComputed(() => clock(local(place, instant.value).minute, language.value));
  return (
    <label class="place-row">
      <span class="setting-words">
        <span class="place-name">{text(place.ne, place.en)}</span>
        <span class="place-country">{text(place.countryNe, place.countryEn)}</span>
      </span>
      <span class="place-time">{time}</span>
      <input
        type="checkbox"
        checked={places.value.includes(place)}
        disabled={locked}
        onChange={() => togglePlace(place)}
      />
      {locked && <span class="hidden-label">{text("सधैँ रहन्छ", "Always included")}</span>}
    </label>
  );
}

export function PlacesPanel() {
  const [query, setQuery] = useState("");
  const found = findPlaces(ALL, query);
  const hint = text("सहर वा देश खोज्नुहोस्", "Find a city or country");

  // Opens with the whole list next time.
  const open = overlay.value === "places";
  useEffect(() => {
    if (!open) setQuery("");
  }, [open]);

  return (
    <>
      <div class="place-search">
        <input
          type="search"
          aria-label={hint}
          placeholder={hint}
          autocomplete="off"
          value={query}
          onInput={(event) => setQuery(event.currentTarget.value)}
        />
      </div>
      <p class="place-none" role="status">
        {found.length === 0 && text("भेटिएन", "No match")}
      </p>
      {found.map((place) => (
        <PlaceRow key={place.id} place={place} />
      ))}
    </>
  );
}
