export type Skyline = "kathmandu" | "sydney" | "gulf" | "city";

export interface Place {
  readonly id: string;
  readonly ne: string;
  readonly en: string;
  readonly countryNe: string;
  readonly countryEn: string;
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

function place(
  id: string,
  ne: string,
  en: string,
  countryNe: string,
  countryEn: string,
  zone: string,
  latitude: number,
  longitude: number,
  skyline: Skyline = "city",
): Place {
  return { id, ne, en, countryNe, countryEn, zone, latitude, longitude, skyline };
}

export const KATHMANDU: Place = place(
  "ktm",
  "काठमाडौं",
  "Kathmandu",
  "नेपाल",
  "Nepal",
  "Asia/Kathmandu",
  27.7172,
  85.324,
  "kathmandu",
);

export const SYDNEY: Place = place(
  "syd",
  "सिड्नी",
  "Sydney",
  "अस्ट्रेलिया",
  "Australia",
  "Australia/Sydney",
  -33.8688,
  151.2093,
  "sydney",
);

export const PLACES: readonly Place[] = [
  KATHMANDU,
  SYDNEY,
  place("mel", "मेलबर्न", "Melbourne", "अस्ट्रेलिया", "Australia", "Australia/Melbourne", -37.8136, 144.9631),
  place("doh", "दोहा", "Doha", "कतार", "Qatar", "Asia/Qatar", 25.2854, 51.531, "gulf"),
  place("dxb", "दुबई", "Dubai", "यूएई", "UAE", "Asia/Dubai", 25.2048, 55.2708, "gulf"),
  place("ruh", "रियाद", "Riyadh", "साउदी अरब", "Saudi Arabia", "Asia/Riyadh", 24.7136, 46.6753, "gulf"),
  place("kul", "क्वालालम्पुर", "Kuala Lumpur", "मलेसिया", "Malaysia", "Asia/Kuala_Lumpur", 3.139, 101.6869),
  place("tyo", "टोकियो", "Tokyo", "जापान", "Japan", "Asia/Tokyo", 35.6762, 139.6503),
  place("sel", "सोल", "Seoul", "दक्षिण कोरिया", "South Korea", "Asia/Seoul", 37.5665, 126.978),
  place("del", "दिल्ली", "Delhi", "भारत", "India", "Asia/Kolkata", 28.6139, 77.209),
  place("lon", "लन्डन", "London", "बेलायत", "United Kingdom", "Europe/London", 51.5074, -0.1278),
  place("lis", "लिस्बन", "Lisbon", "पोर्चुगल", "Portugal", "Europe/Lisbon", 38.7223, -9.1393),
  place("nyc", "न्यूयोर्क", "New York", "अमेरिका", "United States", "America/New_York", 40.7128, -74.006),
  place("dfw", "डालस", "Dallas", "अमेरिका", "United States", "America/Chicago", 32.7767, -96.797),
  place("lax", "लस एन्जलस", "Los Angeles", "अमेरिका", "United States", "America/Los_Angeles", 34.0522, -118.2437),
  place("tor", "टोरन्टो", "Toronto", "क्यानडा", "Canada", "America/Toronto", 43.6532, -79.3832),
];

export function placeById(id: string): Place | undefined {
  return PLACES.find((candidate) => candidate.id === id);
}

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
const ALIASES: Readonly<Record<string, string>> = {
  "Asia/Katmandu": "Asia/Kathmandu",
  "Asia/Calcutta": "Asia/Kolkata",
};

/**
 * The place for a time zone: a known one, else a stand-in with id "here" whose longitude is guessed
 * from the zone's standard offset. `now` is in minutes since 1970.
 */
export function placeForZone(zone: string, now: number = Date.now() / 60_000): Place {
  const name = ALIASES[zone] ?? zone;
  const known = PLACES.find((candidate) => candidate.zone === name);
  if (known) return known;

  const city = name.slice(name.lastIndexOf("/") + 1).replaceAll("_", " ");
  const here = place("here", city, city, "यो ठाउँ", "This place", name, 25, 0);
  // Daylight saving only ever adds, so standard time is the smaller of the January and July offsets.
  const year = new Date(now * 60_000).getUTCFullYear();
  const standard = Math.min(
    offsetMinutes(here, Date.UTC(year, 0, 1) / 60_000),
    offsetMinutes(here, Date.UTC(year, 6, 1) / 60_000),
  );
  return { ...here, longitude: standard / 4 };
}
