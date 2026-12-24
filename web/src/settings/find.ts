import type { Language } from "../calendar/names.ts";
import { PLACES, type Place, POPULAR } from "../calendar/places.ts";

// The search of core/reference/places.mjs, which every platform matches: core/test-vectors/search.json.

/**
 * Makes spellings that people mix up the same: capitals and accents, long and short vowels, स श ष, ब व, and the many
 * ways to write a nasal (बैंकक, बैङ्कक). Only for comparing, never for showing.
 */
export function fold(text: string): string {
  return text
    .normalize("NFD")
    .toLowerCase()
    .replace(/[\u0300-\u036f\u093c'’.]|\u200c|\u200d/g, "")
    .replace(/[ँं](?=[प-म])/g, "म")
    .replace(/[ँंङञण]/g, "न")
    .replace(/्/g, "")
    .replace(/ी/g, "ि")
    .replace(/ू/g, "ु")
    .replace(/[शष]/g, "स")
    .replace(/व/g, "ब")
    .replace(/[\s,()/-]+/g, " ")
    .trim();
}

const startsWord = (text: string, wanted: string) => ` ${text}`.includes(` ${wanted}`);

interface Words {
  readonly names: readonly string[];
  readonly countries: readonly string[];
  readonly also: string;
}

/** Each place is folded on its first search, and only once. */
const index = new WeakMap<Place, Words>();

function wordsOf(place: Place): Words {
  let words = index.get(place);
  if (!words) {
    words = {
      names: [fold(place.ne), fold(place.en)],
      countries: [place.countryNe, place.countryEn, place.countryAlso].map(fold),
      also: fold(place.also),
    };
    index.set(place, words);
  }
  return words;
}

/** 0 is the best match, null is none. */
function rank(place: Place, wanted: string): number | null {
  const { names, countries, also } = wordsOf(place);
  if (names.some((name) => name.startsWith(wanted)) || countries.includes(wanted)) return 0;
  if ([...names, also].some((name) => startsWord(name, wanted))) return 1;
  if (countries.some((name) => startsWord(name, wanted))) return 2;
  // The middle of a word says little until there are three letters.
  return wanted.length > 2 && [...names, also, ...countries].some((name) => name.includes(wanted)) ? 3 : null;
}

/** Best matches first. Equal ones keep the order of the list. An empty query finds every place. */
export function find(query: string, places: readonly Place[] = PLACES): readonly Place[] {
  const wanted = fold(query);
  if (!wanted) return places;
  return places
    .map((place) => ({ place, rank: rank(place, wanted) }))
    .filter((it): it is { place: Place; rank: number } => it.rank !== null)
    .sort((a, b) => a.rank - b.rank)
    .map((it) => it.place);
}

/** As `find`, with the stand-in for where the person is on top, which the list does not have. */
export function findWith(here: Place, query: string): readonly Place[] {
  if (PLACES.includes(here)) return find(query);
  return [...find(query, [here]), ...find(query)];
}

/** The picker before anything is typed. Each place is in one group only. */
export function groups(yours: readonly Place[], here: Place, language: Language) {
  const others = (list: readonly Place[]) => list.filter((it) => !yours.includes(it));
  const first = PLACES.slice(0, POPULAR);
  const { compare } = new Intl.Collator(language);
  return {
    yours,
    popular: others(PLACES.includes(here) ? first : [here, ...first]),
    rest: others(PLACES.slice(POPULAR)).sort((a, b) => compare(a[language], b[language])),
  };
}
