// Writes core/test-vectors from patro.js, the reference every platform must match.
// Run: node core/reference/generate-vectors.mjs
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import vm from 'node:vm';
import { find, places } from './places.mjs';

const window = {};
vm.runInNewContext(readFileSync(new URL('./patro.js', import.meta.url), 'utf8'), { window });
const P = window.Patro;
const out = new URL('../test-vectors/', import.meta.url);
mkdirSync(out, { recursive: true });

const round = (x) => (x == null ? null : Math.round(x * 1e8) / 1e8);
const serialOf = (y, m, d) => Date.UTC(y, m - 1, d) / 864e5;
const first = P.monthStart(0);
const end = P.monthStart(P.MONTHS);

// Each section is an array of rows, one row per line so that diffs stay readable.
function write(name, data) {
  const sections = Object.entries(data).map(([key, value]) =>
    Array.isArray(value)
      ? `${JSON.stringify(key)}:[\n${value.map((row) => JSON.stringify(row)).join(',\n')}\n]`
      : `${JSON.stringify(key)}:${JSON.stringify(value)}`);
  writeFileSync(new URL(name, out), `{${sections.join(',\n')}}\n`);
}

// days: [serial, year, month, day, adYear, adMonth, adDay, weekday, tithi, holiday]
const serials = new Set([first, end - 1]);
for (let M = 0; M < P.MONTHS; M++) serials.add(P.monthStart(M));
for (let s = first; s < end; s += 101) serials.add(s);
for (let y = 1920; y <= 2040; y += 4) serials.add(serialOf(y, 2, 29)).add(serialOf(y, 3, 1));
for (let s = P.monthStart(P.month(2083, 0)); s < P.monthStart(P.month(2084, 0)); s++) serials.add(s);
write('days.json', {
  monthCount: P.MONTHS,
  first,
  end,
  days: [...serials].sort((a, b) => a - b).map((s) => {
    const d = P.day(s);
    return [s, d.y, d.m, d.d, d.gy, d.gm, d.gd, d.wd, d.tithi.k, d.holiday && [d.holiday[0], d.holiday[1]]];
  }),
});

// Places at the edges of the maths: far north and south, near the equator, by the date line, and odd time zones.
for (const id of ['reykjavik', 'helsinki', 'christchurch', 'quito', 'honolulu', 'suva', 'adelaide', 'st-johns', 'kabul',
  'yangon', 'tehran']) {
  const p = places.find((it) => it.id === id);
  P.PLACES.push({ id, ne: p.ne, en: p.en, tz: p.zone, lat: p.latitude, lon: p.longitude, scene: p.skyline });
}
const ids = P.PLACES.map((p) => p.id);
const dates = [[1996, 1, 15], [2010, 6, 21], [2024, 2, 29], [2026, 3, 8], [2026, 3, 29], [2026, 4, 5], [2026, 4, 14],
  [2026, 6, 21], [2026, 10, 4], [2026, 10, 25], [2026, 11, 1], [2026, 12, 22], [2035, 9, 23]].map((d) => serialOf(...d));
// Kathmandu also covers the years before Nepal moved from +5:30 to +5:45.
const oldDates = [[1925, 5, 10], [1975, 8, 1], [1985, 12, 31]].map((d) => serialOf(...d));
const eachPlaceDate = (f) => ids.flatMap((id) => (id === 'ktm' ? [...oldDates, ...dates] : dates).map((s) => f(id, s)));

// sun: [place, serial, latitude, declination, noon, rise, set, [minute, altitude]]
write('sun.json', {
  sun: eachPlaceDate((id, s) => {
    const sun = P.solar(s, id);
    const minute = 60 * (((s % 24) + 24) % 24) + 17;
    return [id, s, round(sun.lat), round(sun.dec), round(sun.noon), round(sun.rise), round(sun.set),
      [minute, round(P.altitude(sun, minute))]];
  }),
});

// positions: [place, serial, minute, altitude, hourAngle, elongation, lit, tilt, face]
// times: [place, serial, rise, set, best]
const positions = [];
const times = [];
eachPlaceDate((id, s) => {
  for (const minute of [95.5, 1180]) {
    const m = P.moonAt(s, minute, id);
    positions.push([id, s, minute, ...[m.alt, m.ha, m.e, m.lit, m.tilt, m.face].map(round)]);
  }
  const t = P.moonTimes(s, id);
  times.push([id, s, round(t.rise), round(t.set), round(P.moonNight(s, id))]);
});
// A run of consecutive days, to include new moons and days without a moonrise or moonset.
for (const id of ['ktm', 'lon']) {
  for (let s = serialOf(2026, 12, 1); s < serialOf(2027, 1, 1); s++) {
    const t = P.moonTimes(s, id);
    times.push([id, s, round(t.rise), round(t.set), round(P.moonNight(s, id))]);
  }
}
write('moon.json', { positions, times });

// tithi: [serial, minute, index, elongation, start, end]
const tithi = [];
for (let i = 0; i < 500; i++) {
  const s = first + ((i * 977) % (end - first));
  const minute = (i * 131) % 1440 + 0.25;
  const t = P.tithiAt(s, minute);
  tithi.push([s, minute, t.k, round(t.elong), round(t.start), round(t.end)]);
}
write('tithi.json', { tithi });

// zones: [place, instant, serial, minute, offset], instants around the 2026 clock changes
const changes = [[3, 8, 7], [3, 8, 8], [3, 29, 1], [4, 4, 16], [10, 3, 16], [10, 25, 1], [11, 1, 6], [11, 1, 7]]
  .map(([m, d, h]) => Date.UTC(2026, m - 1, d, h) / 6e4);
write('zones.json', {
  zones: ids.flatMap((id) => changes.flatMap((change) => [-61, -1, 0, 59.5].map((delta) => {
    const l = P.local(id, change + delta);
    return [id, change + delta, l.serial, l.min, l.off];
  }))),
});

// sky: [place, serial, minute, top, low, land, stars]
const sky = [];
for (const id of ['ktm', 'syd', 'lon']) {
  for (const s of [serialOf(2026, 6, 21), serialOf(2026, 12, 22)]) {
    const sun = P.solar(s, id);
    const minutes = [0, 720, 1439, sun.noon - 0.01, sun.noon];
    for (let x = -120; x <= 230; x += 13) minutes.push(sun.rise + x, sun.set - x);
    for (const minute of minutes.map(round)) {
      const k = P.sky(sun, minute);
      sky.push([id, s, minute, k.top, k.low, k.land, round(k.stars)]);
    }
  }
}
write('sky.json', { sky });

// search: [query, how many places are found, the ids of the first eight]
const queries = ['', ' ', 'syd', ' Syd ', 'SAO', 'são', 'zurich', 'Zürich', 'xian', "xi'an", 'st johns', 'washington dc', 'york',
  'del', 'nepal', 'नेपाल', 'united', 'uk', 'usa', 'uae', 'texas', 'bombay', 'saigon', 'patan', 'पाटन', 'chitwan', 'chitawan',
  'पोखरा', 'पोख', 'काठमाडौँ', 'काठमाडौ', 'बिराटनगर', 'वीरगंज', 'बिरगन्ज', 'बैंकक', 'बैङ्कक', 'मुंबई', 'इन', 'इन्', 'शिकागो',
  'सिंगापुर', 'दिल्लि', 'अस्ट्रेलिया', 'australia', 'korea', 'par', 'an', 'al', 'new', 'zzz', '-', 'गोवा', 'म', 'न'];
write('search.json', {
  search: queries.map((query) => {
    const found = find(query).map((place) => place.id);
    return [query, found.length, found.slice(0, 8)];
  }),
});
