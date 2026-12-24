// The search every platform must match, over core/places/places.json.
import { readFileSync } from 'node:fs';

const file = JSON.parse(readFileSync(new URL('../places/places.json', import.meta.url), 'utf8'));

export const popular = file.popular;
export const zoneAliases = file.zoneAliases;
export const places = file.places.map(([id, ne, en, country, zone, latitude, longitude, skyline, also = '']) => {
  const [countryNe, countryEn, countryAlso = ''] = file.countries[country];
  return { id, ne, en, countryNe, countryEn, countryAlso, zone, latitude, longitude, skyline, also };
});

/**
 * Makes spellings that people mix up the same: capitals and accents, long and short vowels, स श ष, ब व, and the many
 * ways to write a nasal (बैंकक, बैङ्कक). Only for comparing, never for showing.
 */
export function fold(text) {
  return text
    .normalize('NFD')
    .toLowerCase()
    .replace(/[\u0300-\u036f\u093c\u200c\u200d'’.]/g, '')
    .replace(/[ँं](?=[प-म])/g, 'म')
    .replace(/[ँंङञण]/g, 'न')
    .replace(/्/g, '')
    .replace(/ी/g, 'ि')
    .replace(/ू/g, 'ु')
    .replace(/[शष]/g, 'स')
    .replace(/व/g, 'ब')
    .replace(/[\s,()\/-]+/g, ' ')
    .trim();
}

const startsWord = (text, wanted) => ` ${text}`.includes(` ${wanted}`);

/** 0 is the best match, null is none. */
function rank(place, wanted) {
  const names = [fold(place.ne), fold(place.en)];
  const countries = [place.countryNe, place.countryEn, place.countryAlso].map(fold);
  if (names.some((name) => name.startsWith(wanted)) || countries.includes(wanted)) return 0;
  const also = fold(place.also);
  if ([...names, also].some((name) => startsWord(name, wanted))) return 1;
  if (countries.some((name) => startsWord(name, wanted))) return 2;
  // The middle of a word says little until there are three letters.
  return wanted.length > 2 && [...names, also, ...countries].some((name) => name.includes(wanted)) ? 3 : null;
}

/** Best matches first. Equal ones keep the order of the list. An empty query finds every place. */
export function find(query) {
  const wanted = fold(query);
  if (!wanted) return places;
  return places
    .map((place) => ({ place, rank: rank(place, wanted) }))
    .filter((it) => it.rank !== null)
    .sort((a, b) => a.rank - b.rank)
    .map((it) => it.place);
}
