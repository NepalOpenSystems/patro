import type { Place } from "../calendar/places.ts";

/** The places whose city or country, in either language, holds what was typed. */
export function findPlaces(places: readonly Place[], query: string): readonly Place[] {
  const wanted = query.trim().toLowerCase();
  return places.filter((place) =>
    [place.ne, place.en, place.countryNe, place.countryEn].some((name) => name.toLowerCase().includes(wanted)),
  );
}
