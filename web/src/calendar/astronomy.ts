import { offsetMinutes, type Place } from "./places.ts";

/** Angles in degrees; `noon`, `rise` and `set` in minutes after local midnight. */
export interface SunDay {
  readonly latitude: number;
  readonly declination: number;
  readonly noon: number;
  readonly rise: number;
  readonly set: number;
}

/** `index` is 0 to 29. `start` and `end` are Nepal time, in minutes from the midnight of the day asked about. */
export interface Tithi {
  readonly index: number;
  readonly elongation: number;
  readonly start: number;
  readonly end: number;
}

/** Angles in degrees; `lit` is the lit share, 0 to 1. */
export interface Moon {
  readonly altitude: number;
  readonly hourAngle: number;
  readonly elongation: number;
  readonly lit: number;
  readonly tilt: number;
  readonly face: number;
}

/** Nepal time is UTC+5:45. */
const NEPAL_OFFSET = 345;
const RAD = Math.PI / 180;

function sin(degrees: number): number {
  return Math.sin(degrees * RAD);
}

function cos(degrees: number): number {
  return Math.cos(degrees * RAD);
}

function mod(x: number, n: number): number {
  return ((x % n) + n) % n;
}

/** Julian centuries from J2000 for a day and minute in Nepal time. */
function centuries(serial: number, minute: number): number {
  return (serial + (minute - NEPAL_OFFSET) / 1440 + 2440587.5 + 69 / 86400 - 2451545) / 36525;
}

function sunLongitude(t: number): number {
  const m = 357.52911 + 35999.05029 * t;
  return (
    280.46646 +
    36000.76983 * t +
    (1.914602 - 0.004817 * t) * sin(m) +
    0.019993 * sin(2 * m) +
    0.000289 * sin(3 * m) -
    0.00569
  );
}

function moonLongitude(t: number): number {
  const l = 218.3164477 + 481267.88123421 * t;
  const d = 297.8501921 + 445267.1114034 * t;
  const s = 357.5291092 + 35999.0502909 * t;
  const m = 134.9633964 + 477198.8675055 * t;
  const f = 93.272095 + 483202.0175233 * t;
  return (
    l +
    6.288774 * sin(m) +
    1.274027 * sin(2 * d - m) +
    0.658314 * sin(2 * d) +
    0.213618 * sin(2 * m) -
    0.185116 * sin(s) -
    0.114332 * sin(2 * f) +
    0.058793 * sin(2 * d - 2 * m) +
    0.057066 * sin(2 * d - s - m) +
    0.053322 * sin(2 * d + m) +
    0.045758 * sin(2 * d - s) -
    0.040923 * sin(s - m) -
    0.03472 * sin(d) -
    0.030383 * sin(s + m) +
    0.015327 * sin(2 * d - 2 * f) -
    0.012528 * sin(m + 2 * f) +
    0.01098 * sin(m - 2 * f) +
    0.010675 * sin(4 * d - m) +
    0.010034 * sin(3 * m) +
    0.008548 * sin(4 * d - 2 * m) -
    0.007888 * sin(2 * d + s - m) -
    0.006766 * sin(2 * d + s) -
    0.005163 * sin(d - m)
  );
}

/** The moon's ecliptic longitude ahead of the sun's, 0 to 360. */
function elongationAt(serial: number, minute: number): number {
  const t = centuries(serial, minute);
  return mod(moonLongitude(t) - sunLongitude(t), 360);
}

/** The offset in force at a local time, found by first guessing with the offset at `guess`. */
function offsetAtLocal(place: Place, wall: number, guess: number): number {
  return offsetMinutes(place, wall - offsetMinutes(place, guess));
}

export function sunDay(serial: number, place: Place): SunDay {
  const midnight = serial * 1440;
  // Kathmandu is held at +5:45 even for the years when Nepal used +5:30.
  const offset = place.id === "ktm" ? NEPAL_OFFSET : offsetAtLocal(place, midnight + 720, midnight);
  const t = centuries(serial, 720 + NEPAL_OFFSET - offset);
  const longitude = sunLongitude(t);
  const obliquity = 23.4373;
  const declination = Math.asin(sin(obliquity) * sin(longitude)) / RAD;
  const rightAscension = Math.atan2(cos(obliquity) * sin(longitude), cos(longitude)) / RAD;
  const meanLongitude = 280.46646 + 36000.76983 * t;
  const equationOfTime = mod(meanLongitude - 0.0057 - rightAscension + 180, 360) - 180;
  const noon = 720 + offset - 4 * place.longitude - 4 * equationOfTime;
  const cosHour = (sin(-0.833) - sin(place.latitude) * sin(declination)) / (cos(place.latitude) * cos(declination));
  const hour = Math.acos(Math.max(-1, Math.min(1, cosHour))) / RAD;
  return { latitude: place.latitude, declination, noon, rise: noon - 4 * hour, set: noon + 4 * hour };
}

/** The sun's height in degrees at a local minute. */
export function altitude(sun: SunDay, minute: number): number {
  const sine =
    sin(sun.latitude) * sin(sun.declination) + cos(sun.latitude) * cos(sun.declination) * cos((minute - sun.noon) / 4);
  return Math.asin(sine) / RAD;
}

/** The tithi running at a minute in Nepal time, with its start and end. */
export function tithiAt(serial: number, minute: number): Tithi {
  const elongation = elongationAt(serial, minute);
  const index = Math.floor(elongation / 12);
  const from = index * 12;

  let low = minute;
  let high = minute + 1700;
  for (let i = 0; i < 24; i++) {
    const mid = (low + high) / 2;
    if (mod(elongationAt(serial, mid) - from, 360) < 12) low = mid;
    else high = mid;
  }
  const end = low;

  low = minute - 1700;
  high = minute;
  for (let i = 0; i < 24; i++) {
    const mid = (low + high) / 2;
    if (mod(elongationAt(serial, mid) - from + 180, 360) >= 180) high = mid;
    else low = mid;
  }
  return { index, elongation, start: high, end };
}

/** Where the moon stands for a place at a local time, and how it tilts to a person looking up. */
export function moonAt(serial: number, minute: number, place: Place): Moon {
  const offset = offsetAtLocal(place, serial * 1440 + minute, serial * 1440);
  const t = centuries(serial, minute + NEPAL_OFFSET - offset);
  const d = 297.8501921 + 445267.1114034 * t;
  const m = 134.9633964 + 477198.8675055 * t;
  const f = 93.272095 + 483202.0175233 * t;
  const l = moonLongitude(t);
  const e = 23.4393 - 0.013 * t;
  const b =
    5.128122 * sin(f) +
    0.280602 * sin(m + f) +
    0.277693 * sin(m - f) +
    0.173237 * sin(2 * d - f) +
    0.055413 * sin(2 * d - m + f) +
    0.046271 * sin(2 * d - m - f) +
    0.032573 * sin(2 * d + f);
  const dec = Math.asin(sin(b) * cos(e) + cos(b) * sin(e) * sin(l)) / RAD;
  const ra = Math.atan2(sin(l) * cos(e) - Math.tan(b * RAD) * sin(e), cos(l)) / RAD;
  const sunL = sunLongitude(t);
  const sunDec = Math.asin(sin(e) * sin(sunL)) / RAD;
  const sunRa = Math.atan2(cos(e) * sin(sunL), cos(sunL)) / RAD;
  const sidereal = 280.46061837 + 360.98564736629 * (serial + (minute - offset) / 1440 + 2440587.5 - 2451545);
  const hourAngle = mod(sidereal + place.longitude - ra + 180, 360) - 180;
  const lat = place.latitude;
  const geocentric = Math.asin(sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(hourAngle)) / RAD;
  const elongation = mod(l - sunL, 360);
  const tilt = Math.atan2(sin(hourAngle), Math.tan(lat * RAD) * cos(dec) - sin(dec) * cos(hourAngle)) / RAD;
  const limb =
    Math.atan2(cos(sunDec) * sin(sunRa - ra), sin(sunDec) * cos(dec) - cos(sunDec) * sin(dec) * cos(sunRa - ra)) / RAD;
  return {
    // Parallax: the moon looks lower from the surface than from the Earth's centre.
    altitude: geocentric - 0.95 * cos(geocentric),
    hourAngle,
    elongation,
    lit: (1 - cos(elongation)) / 2,
    tilt,
    face: tilt - limb - 90,
  };
}

/** Moonrise and moonset on a local day, or null when it does not happen that day. */
export function moonTimes(serial: number, place: Place): { rise: number | null; set: number | null } {
  const times: { rise: number | null; set: number | null } = { rise: null, set: null };
  const height = (minute: number) => moonAt(serial, minute, place).altitude + 0.83;
  let below = height(0) < 0;
  for (let m = 10; m <= 1440; m += 10) {
    const nowBelow = height(m) < 0;
    if (below !== nowBelow) {
      let low = m - 10;
      let high = m;
      for (let i = 0; i < 8; i++) {
        const mid = (low + high) / 2;
        if (height(mid) < 0 === below) low = mid;
        else high = mid;
      }
      times[below ? "rise" : "set"] = (low + high) / 2;
    }
    below = nowBelow;
  }
  return times;
}

/**
 * The best minute of the day to see the moon in a dark sky: evening first, then before dawn.
 * Null around the new moon.
 */
export function moonNight(serial: number, place: Place): number | null {
  const sun = sunDay(serial, place);
  if (moonAt(serial, sun.set, place).lit < 0.015) return null;
  const heightAt = (minute: number) => moonAt(serial, minute, place).altitude;

  let best: number | null = null;
  let height = 12;
  for (let m = Math.ceil(sun.set + 45); m < 1440; m += 10) {
    const found = heightAt(m);
    if (found > height) {
      height = found;
      best = m;
      if (found > 40) break;
    }
  }
  if (best === null) {
    for (let m = Math.floor(sun.rise - 45); m > 0; m -= 10) {
      const found = heightAt(m);
      if (found > height) {
        height = found;
        best = m;
        if (found > 40) break;
      }
    }
  }
  if (best === null) {
    // A young or old moon low in the twilight.
    height = 3;
    for (let m = Math.ceil(sun.set + 25); m < sun.set + 60; m += 5) {
      const found = heightAt(m);
      if (found > height) {
        height = found;
        best = m;
      }
    }
  }
  return best;
}

/** SVG path of the lit part of the moon in a circle of the given radius at 0,0. */
export function moonPath(elongation: number, radius: number): string {
  const c = Math.cos(elongation * RAD);
  const waxing = elongation < 180;
  const rx = Math.max(0.01, Math.abs(c) * radius).toFixed(2);
  const limb = `A${radius} ${radius} 0 0 ${waxing ? 1 : 0} 0 ${radius}`;
  const terminator = `A${rx} ${radius} 0 0 ${c > 0 === waxing ? 0 : 1} 0 ${-radius}`;
  return `M0 ${-radius}${limb}${terminator}Z`;
}
