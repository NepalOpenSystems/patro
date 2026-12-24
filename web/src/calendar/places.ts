import file from "../../../core/places/places.json";

export type Skyline = "kathmandu" | "sydney" | "gulf" | "city";

export interface Place {
  readonly id: string;
  readonly ne: string;
  readonly en: string;
  readonly countryNe: string;
  readonly countryEn: string;
  /** Other names of the country and of the place, only to search by. */
  readonly countryAlso: string;
  readonly also: string;
  readonly zone: string;
  readonly latitude: number;
  readonly longitude: number;
  readonly skyline: Skyline;
}

/** A wall clock reading: day since 1970-01-01, minute after midnight and minutes ahead of UTC. */
export interface LocalMoment {
  readonly serial: number;
  readonly minute: number;
  readonly offset: number;
}

/** The id of the stand-in for a time zone that the list does not have. It is never sent to an account. */
export const STAND_IN = "here";

/** id, ne, en, country, zone, latitude, longitude, skyline and, if any, other names. */
type Row = [string, string, string, string, string, number, number, Skyline, string?];

const COUNTRIES = file.countries as unknown as Readonly<Record<string, [string, string, string?]>>;

/** The shared list, core/places/places.json. Its order matters. Reading it resolves no time zone. */
export const PLACES: readonly Place[] = (file.places as unknown as Row[]).map(
  ([id, ne, en, country, zone, latitude, longitude, skyline, also = ""]) => {
    const [countryNe = "", countryEn = "", countryAlso = ""] = COUNTRIES[country] ?? [];
    return { id, ne, en, countryNe, countryEn, countryAlso, also, zone, latitude, longitude, skyline };
  },
);

/** How many of the first places are offered first. */
export const POPULAR: number = file.popular;

const byId = new Map(PLACES.map((it) => [it.id, it]));

export function placeById(id: string): Place | undefined {
  return byId.get(id);
}

export const KATHMANDU = byId.get("ktm") as Place;
export const SYDNEY = byId.get("syd") as Place;

const formats = new Map<string, Intl.DateTimeFormat>();
const offsets = new Map<string, number>();

function formatFor(zone: string): Intl.DateTimeFormat {
  let format = formats.get(zone);
  if (!format) {
    format = new Intl.DateTimeFormat("en-US", {
      timeZone: zone,
      hourCycle: "h23",
      year: "numeric",
      month: "numeric",
      day: "numeric",
      hour: "numeric",
      minute: "numeric",
    });
    formats.set(zone, format);
  }
  return format;
}

/**
 * Minutes ahead of UTC at an instant (minutes since 1970), daylight saving included.
 * Read at the start of the instant's hour and cached per hour.
 */
export function offsetMinutes(place: Place, instant: number): number {
  const hour = Math.floor(instant / 60);
  const key = `${place.zone} ${hour}`;
  const cached = offsets.get(key);
  if (cached !== undefined) return cached;

  const parts: Partial<Record<Intl.DateTimeFormatPartTypes, number>> = {};
  for (const part of formatFor(place.zone).formatToParts(new Date(hour * 3_600_000))) {
    parts[part.type] = Number(part.value);
  }
  const { year = 0, month = 0, day = 0, hour: wallHour = 0, minute = 0 } = parts;
  const offset = Date.UTC(year, month - 1, day, wallHour, minute) / 60_000 - hour * 60;
  offsets.set(key, offset);
  return offset;
}

export function local(place: Place, instant: number): LocalMoment {
  const offset = offsetMinutes(place, instant);
  const wall = instant + offset;
  const serial = Math.floor(wall / 1440);
  return { serial, minute: wall - serial * 1440, offset };
}

/** Old zone names that some systems still report. */
const ALIASES: Readonly<Record<string, string>> = file.zoneAliases;
const currentName = (zone: string) => ALIASES[zone] ?? zone;

/**
 * The place for a time zone: the first one in the list, else a stand-in with id "here" whose longitude is guessed
 * from the zone's standard offset. `now` is in minutes since 1970.
 */
export function placeForZone(zone: string, now: number = Date.now() / 60_000): Place {
  const name = currentName(zone);
  const known = PLACES.find((candidate) => currentName(candidate.zone) === name);
  if (known) return known;

  const city = name.slice(name.lastIndexOf("/") + 1).replaceAll("_", " ");
  const here: Place = {
    id: STAND_IN,
    ne: city,
    en: city,
    countryNe: "यो ठाउँ",
    countryEn: "This place",
    countryAlso: "",
    also: "",
    zone: name,
    latitude: 25,
    longitude: 0,
    skyline: "city",
  };
  // Daylight saving only ever adds, so standard time is the smaller of the January and July offsets.
  const year = new Date(now * 60_000).getUTCFullYear();
  const standard = Math.min(
    offsetMinutes(here, Date.UTC(year, 0, 1) / 60_000),
    offsetMinutes(here, Date.UTC(year, 6, 1) / 60_000),
  );
  return { ...here, longitude: standard / 4 };
}
