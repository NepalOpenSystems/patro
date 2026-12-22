// Patro core: Bikram Sambat, tithi and sun times for Kathmandu. No dependencies.
(function () {
  'use strict';
  var OFF = 345; // Nepal time is UTC+5:45, in minutes
  var R = Math.PI / 180;
  var START = Date.UTC(2026, 3, 14) / 864e5; // 1 Baisakh 2083
  // Month lengths minus 29, twelve digits a year, 1975 to 2100 BS. Later years are forecasts until the official patro is out.
  var Y0 = 1975, TAB = '223321101011232321110012132321110102223222101011223321101011232321110012222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110012222322011011223222101011232321110011232321110102223222101011223222101011232321110011232321110102223222101011223222101011232321110012132321110102223222101011223321101011232321110012132321110102223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110102222322101011223222101011232321110011232321110102222322101011223222101011232321110012132321110102223222101011223231101011232321110012132321110102223222101011223321101011232321110012132322011002223222101011223321101011232321110012222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110012222322101011223222101011232321110011232321110102222322101011223222101011232321110011232321110102223222101011223231101011232321110012132321110102223222101011223321101011232321110012222322010102223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011223222101011232321101011232321110012222322101011223222101011232321110011232321110102222322101011223222101011232321110011232321110102223222101011223222101011223221110111232312110111132321110111223222101111123312110111132321110111132321110111223222110111123321110111132321110111223221110111223222101111123321101011232321110111223222010102223222100111232312101011';
  var MS = [Date.UTC(1918, 3, 13) / 864e5]; // first day of every month
  for (var q = 0; q < TAB.length; q++) MS.push(MS[q] + 29 + +TAB[q]);
  function len(M) { return 29 + +TAB[M]; }
  function month(y, m) { return (y - Y0) * 12 + m; } // running month number

  // Places. scene picks the skyline in the sky picture.
  var PLACES = [
    ['ktm', 'काठमाडौं', 'Kathmandu', 'नेपाल', 'Nepal', 'Asia/Kathmandu', 27.7172, 85.324, 'ktm'], ['syd', 'सिड्नी', 'Sydney', 'अस्ट्रेलिया', 'Australia', 'Australia/Sydney', -33.8688, 151.2093, 'syd'],
    ['mel', 'मेलबर्न', 'Melbourne', 'अस्ट्रेलिया', 'Australia', 'Australia/Melbourne', -37.8136, 144.9631, 'city'], ['doh', 'दोहा', 'Doha', 'कतार', 'Qatar', 'Asia/Qatar', 25.2854, 51.531, 'gulf'],
    ['dxb', 'दुबई', 'Dubai', 'यूएई', 'UAE', 'Asia/Dubai', 25.2048, 55.2708, 'gulf'], ['ruh', 'रियाद', 'Riyadh', 'साउदी अरब', 'Saudi Arabia', 'Asia/Riyadh', 24.7136, 46.6753, 'gulf'],
    ['kul', 'क्वालालम्पुर', 'Kuala Lumpur', 'मलेसिया', 'Malaysia', 'Asia/Kuala_Lumpur', 3.139, 101.6869, 'city'], ['tyo', 'टोकियो', 'Tokyo', 'जापान', 'Japan', 'Asia/Tokyo', 35.6762, 139.6503, 'city'],
    ['sel', 'सोल', 'Seoul', 'दक्षिण कोरिया', 'South Korea', 'Asia/Seoul', 37.5665, 126.978, 'city'], ['del', 'दिल्ली', 'Delhi', 'भारत', 'India', 'Asia/Kolkata', 28.6139, 77.209, 'city'],
    ['lon', 'लन्डन', 'London', 'बेलायत', 'United Kingdom', 'Europe/London', 51.5074, -0.1278, 'city'], ['lis', 'लिस्बन', 'Lisbon', 'पोर्चुगल', 'Portugal', 'Europe/Lisbon', 38.7223, -9.1393, 'city'],
    ['nyc', 'न्यूयोर्क', 'New York', 'अमेरिका', 'United States', 'America/New_York', 40.7128, -74.006, 'city'], ['dfw', 'डालस', 'Dallas', 'अमेरिका', 'United States', 'America/Chicago', 32.7767, -96.797, 'city'],
    ['lax', 'लस एन्जलस', 'Los Angeles', 'अमेरिका', 'United States', 'America/Los_Angeles', 34.0522, -118.2437, 'city'], ['tor', 'टोरन्टो', 'Toronto', 'क्यानडा', 'Canada', 'America/Toronto', 43.6532, -79.3832, 'city']
  ].map(function (p) { return { id: p[0], ne: p[1], en: p[2], cne: p[3], cen: p[4], tz: p[5], lat: p[6], lon: p[7], scene: p[8] }; });
  function place(id) { for (var i = 0; i < PLACES.length; i++) if (PLACES[i].id === id) return PLACES[i]; return PLACES[0]; }
  // Minutes ahead of UTC at an instant (minutes since 1970), daylight saving included
  var fmt = {}, offs = {};
  function offset(id, inst) {
    var tz = place(id).tz, h = Math.floor(inst / 60), key = tz + h;
    if (offs[key] != null) return offs[key];
    var f = fmt[tz] || (fmt[tz] = new Intl.DateTimeFormat('en-US', { timeZone: tz, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric' })), o = {};
    f.formatToParts(new Date(h * 36e5)).forEach(function (x) { o[x.type] = +x.value; });
    return (offs[key] = Date.UTC(o.year, o.month - 1, o.day, o.hour, o.minute) / 6e4 - h * 60);
  }
  function local(id, inst) { var t = inst + offset(id, inst), s = Math.floor(t / 1440); return { serial: s, min: t - s * 1440, off: offset(id, inst) }; }
  // The place this device is in, from its time zone
  function home() {
    var tz = 'Asia/Kathmandu';
    try { tz = Intl.DateTimeFormat().resolvedOptions().timeZone || tz; } catch (e) {}
    if (tz === 'Asia/Katmandu') tz = 'Asia/Kathmandu';
    if (tz === 'Asia/Calcutta') tz = 'Asia/Kolkata';
    for (var i = 0; i < PLACES.length; i++) if (PLACES[i].tz === tz) return PLACES[i].id;
    var name = tz.split('/').pop().replace(/_/g, ' '), p = { id: 'here', ne: name, en: name, cne: 'यो ठाउँ', cen: 'This place', tz: tz, lat: 25, lon: 0, scene: 'city' };
    PLACES.push(p); p.lon = -new Date().getTimezoneOffset() / 4; // a guess: the real app asks for the location
    return 'here';
  }

  var MONTH = {
    ne: ['वैशाख', 'जेठ', 'असार', 'साउन', 'भदौ', 'असोज', 'कात्तिक', 'मंसिर', 'पुस', 'माघ', 'फागुन', 'चैत'],
    en: ['Baisakh', 'Jestha', 'Asar', 'Shrawan', 'Bhadra', 'Ashwin', 'Kartik', 'Mangsir', 'Poush', 'Magh', 'Falgun', 'Chaitra']
  };
  var WEEK = {
    ne: ['आइतबार', 'सोमबार', 'मंगलबार', 'बुधबार', 'बिहीबार', 'शुक्रबार', 'शनिबार'],
    neS: ['आइत', 'सोम', 'मंगल', 'बुध', 'बिही', 'शुक्र', 'शनि'],
    en: ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'],
    enS: ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
  };
  var GM = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
  var TITHI = {
    ne: ['प्रतिपदा', 'द्वितीया', 'तृतीया', 'चतुर्थी', 'पञ्चमी', 'षष्ठी', 'सप्तमी', 'अष्टमी', 'नवमी', 'दशमी', 'एकादशी', 'द्वादशी', 'त्रयोदशी', 'चतुर्दशी'],
    en: ['Pratipada', 'Dwitiya', 'Tritiya', 'Chaturthi', 'Panchami', 'Shashthi', 'Saptami', 'Ashtami', 'Navami', 'Dashami', 'Ekadashi', 'Dwadashi', 'Trayodashi', 'Chaturdashi']
  };
  // Public holidays for everyone, 2083 BS. Key: month-day.
  var HOL = {
    '1-1': ['नयाँ वर्ष २०८३', 'Nepali New Year'], '1-18': ['बुद्ध जयन्ती, मजदुर दिवस', 'Buddha Jayanti, Labour Day'],
    '2-15': ['गणतन्त्र दिवस', 'Republic Day'], '5-12': ['रक्षाबन्धन', 'Raksha Bandhan'], '5-19': ['कृष्ण जन्माष्टमी', 'Krishna Janmashtami'],
    '6-3': ['संविधान दिवस', 'Constitution Day'], '6-25': ['घटस्थापना', 'Ghatasthapana'], '6-31': ['दशैं बिदा', 'Dashain holiday'],
    '7-29': ['छठ पर्व', 'Chhath'], '9-9': ['उधौली, योमरी पुन्हि', 'Udhauli, Yomari Punhi'], '9-10': ['क्रिसमस', 'Christmas Day'],
    '9-15': ['तमु ल्होसार', 'Tamu Lhosar'], '9-27': ['पृथ्वी जयन्ती', 'Prithvi Jayanti'], '10-1': ['माघे संक्रान्ति', 'Maghe Sankranti'],
    '10-16': ['शहीद दिवस', 'Martyrs’ Day'], '10-24': ['सोनाम ल्होसार', 'Sonam Lhosar'], '11-7': ['प्रजातन्त्र दिवस', 'Democracy Day'],
    '11-22': ['महाशिवरात्रि', 'Maha Shivaratri'], '11-24': ['महिला दिवस', 'Women’s Day'], '11-25': ['ग्याल्पो ल्होसार', 'Gyalpo Lhosar'],
    '12-7': ['फागु पूर्णिमा (पहाड)', 'Fagu Purnima (hills)'], '12-8': ['फागु पूर्णिमा (तराई)', 'Fagu Purnima (Terai)']
  };
  for (var i = 1; i <= 6; i++) HOL['7-' + i] = ['दशैं बिदा', 'Dashain holiday'];
  for (i = 22; i <= 26; i++) HOL['7-' + i] = ['तिहार बिदा', 'Tihar holiday'];

  function sin(d) { return Math.sin(d * R); }
  function cos(d) { return Math.cos(d * R); }
  function mod(x, n) { return ((x % n) + n) % n; }
  function digits(s) { return String(s).replace(/[0-9]/g, function (c) { return '०१२३४५६७८९'[c]; }); }

  function sunLon(T) {
    var M = 357.52911 + 35999.05029 * T;
    return 280.46646 + 36000.76983 * T + (1.914602 - 0.004817 * T) * sin(M) + 0.019993 * sin(2 * M) + 0.000289 * sin(3 * M) - 0.00569;
  }
  function moonLon(T) {
    var L = 218.3164477 + 481267.88123421 * T, D = 297.8501921 + 445267.1114034 * T, M = 357.5291092 + 35999.0502909 * T,
      m = 134.9633964 + 477198.8675055 * T, F = 93.272095 + 483202.0175233 * T;
    return L + 6.288774 * sin(m) + 1.274027 * sin(2 * D - m) + 0.658314 * sin(2 * D) + 0.213618 * sin(2 * m) - 0.185116 * sin(M)
      - 0.114332 * sin(2 * F) + 0.058793 * sin(2 * D - 2 * m) + 0.057066 * sin(2 * D - M - m) + 0.053322 * sin(2 * D + m)
      + 0.045758 * sin(2 * D - M) - 0.040923 * sin(M - m) - 0.03472 * sin(D) - 0.030383 * sin(M + m) + 0.015327 * sin(2 * D - 2 * F)
      - 0.012528 * sin(m + 2 * F) + 0.01098 * sin(m - 2 * F) + 0.010675 * sin(4 * D - m) + 0.010034 * sin(3 * m)
      + 0.008548 * sin(4 * D - 2 * m) - 0.007888 * sin(2 * D + M - m) - 0.006766 * sin(2 * D + M) - 0.005163 * sin(D - m);
  }
  // serial = days since 1970-01-01 of the civil date, min = minutes after midnight, Nepal time
  function cent(serial, min) { return (serial + (min - OFF) / 1440 + 2440587.5 + 69 / 86400 - 2451545) / 36525; }
  function elong(serial, min) { var T = cent(serial, min); return mod(moonLon(T) - sunLon(T), 360); }

  function solar(serial, id) {
    var p = place(id || 'ktm'), off = id && id !== 'ktm' ? offset(id, serial * 1440 + 720 - offset(id, serial * 1440)) : OFF;
    var T = cent(serial, 720 + OFF - off), l = sunLon(T), e = 23.4373, dec = Math.asin(sin(e) * sin(l)) / R;
    var ra = Math.atan2(cos(e) * sin(l), cos(l)) / R, L0 = 280.46646 + 36000.76983 * T;
    var eot = mod(L0 - 0.0057 - ra + 180, 360) - 180;
    var noon = 720 + off - 4 * p.lon - 4 * eot;
    var H = Math.acos(Math.max(-1, Math.min(1, (sin(-0.833) - sin(p.lat) * sin(dec)) / (cos(p.lat) * cos(dec))))) / R;
    return { lat: p.lat, dec: dec, noon: noon, rise: noon - 4 * H, set: noon + 4 * H };
  }
  function altitude(sol, min) { return Math.asin(sin(sol.lat) * sin(sol.dec) + cos(sol.lat) * cos(sol.dec) * cos((min - sol.noon) / 4)) / R; }

  function tithiAt(serial, min) {
    var e = elong(serial, min), k = Math.floor(e / 12), a = min, b = min + 1700;
    for (var i = 0; i < 24; i++) { var c = (a + b) / 2; if (mod(elong(serial, c) - k * 12, 360) < 12) a = c; else b = c; }
    var s = min - 1700, t = min;
    for (i = 0; i < 24; i++) { c = (s + t) / 2; if (mod(elong(serial, c) - k * 12 + 180, 360) >= 180) t = c; else s = c; }
    return { k: k, elong: e, start: t, end: a };
  }
  function tithiName(k, lang) {
    if (k === 14) return lang === 'ne' ? 'पूर्णिमा' : 'Purnima';
    if (k === 29) return lang === 'ne' ? 'औंसी' : 'Aunsi';
    return TITHI[lang][k % 15];
  }
  function paksha(k, lang) { return lang === 'ne' ? (k < 15 ? 'शुक्ल पक्ष' : 'कृष्ण पक्ष') : (k < 15 ? 'Shukla, waxing' : 'Krishna, waning'); }

  var memo = {};
  function day(serial) {
    if (memo[serial]) return memo[serial];
    if (serial < MS[0] || serial >= MS[TAB.length]) return null;
    var a = 0, b = TAB.length;
    while (b - a > 1) { var c = (a + b) >> 1; if (MS[c] <= serial) a = c; else b = c; }
    var y = Y0 + Math.floor(a / 12), m = a % 12, d = serial - MS[a] + 1, g = new Date(serial * 864e5), wd = g.getUTCDay();
    var h = y === 2083 && HOL[(m + 1) + '-' + d] || null, o = { serial: serial, M: a, y: y, m: m, d: d, wd: wd, gy: g.getUTCFullYear(), gm: g.getUTCMonth(), gd: g.getUTCDate(), holiday: h, off: wd === 6 || !!h }, sol, ti;
    Object.defineProperty(o, 'sol', { get: function () { return sol || (sol = solar(serial)); } });
    // The day's tithi is the one running at sunrise in Kathmandu.
    Object.defineProperty(o, 'tithi', { get: function () { return ti || (ti = tithiAt(serial, o.sol.rise)); } });
    return (memo[serial] = o);
  }
  function monthStart(M) { return MS[M]; }
  // Same day of the month n months away, held inside the month and the table
  function addBS(serial, n) { var d = day(serial), M = d.M + n; return M < 0 || M >= TAB.length ? serial : MS[M] + Math.min(d.d, len(M)) - 1; }
  function addAD(serial, n) {
    var d = day(serial), t = d.gy * 12 + d.gm + n, y = Math.floor(t / 12), m = t - y * 12;
    var s = Date.UTC(y, m, Math.min(d.gd, new Date(Date.UTC(y, m + 1, 0)).getUTCDate())) / 864e5;
    return day(s) ? s : serial;
  }
  function inst() { return Date.now() / 6e4; }
  function clock(min, lang) {
    min = mod(Math.floor(min + 0.5), 1440);
    var h = Math.floor(min / 60), mm = ('0' + min % 60).slice(-2), h12 = h % 12 || 12;
    if (lang !== 'ne') return h12 + ':' + mm + (h < 12 ? ' AM' : ' PM');
    var p = h < 4 ? 'राति' : h < 12 ? 'बिहान' : h < 16 ? 'दिउँसो' : h < 19 ? 'साँझ' : 'राति';
    return p + ' ' + digits(h12 + ':' + mm);
  }
  // Path of the lit part of the moon in a circle of radius r at 0,0
  function moon(e, r) {
    var c = Math.cos(e * R), wax = e < 180, rx = Math.max(0.01, Math.abs(c) * r).toFixed(2);
    return 'M0 ' + -r + 'A' + r + ' ' + r + ' 0 0 ' + (wax ? 1 : 0) + ' 0 ' + r + 'A' + rx + ' ' + r + ' 0 0 ' + ((c > 0) === wax ? 0 : 1) + ' 0 ' + -r + 'Z';
  }

  // Where the moon stands for a place at a local time: height, hour angle, share lit, and how it tilts to a person looking up
  function moonAt(serial, min, id) {
    var p = place(id || 'ktm'), off = offset(id || 'ktm', serial * 1440 + min - offset(id || 'ktm', serial * 1440)), T = cent(serial, min + OFF - off);
    var D = 297.8501921 + 445267.1114034 * T, M = 134.9633964 + 477198.8675055 * T, F = 93.272095 + 483202.0175233 * T, l = moonLon(T), e = 23.4393 - 0.013 * T;
    var b = 5.128122 * sin(F) + 0.280602 * sin(M + F) + 0.277693 * sin(M - F) + 0.173237 * sin(2 * D - F) + 0.055413 * sin(2 * D - M + F) + 0.046271 * sin(2 * D - M - F) + 0.032573 * sin(2 * D + F);
    var dec = Math.asin(sin(b) * cos(e) + cos(b) * sin(e) * sin(l)) / R, ra = Math.atan2(sin(l) * cos(e) - Math.tan(b * R) * sin(e), cos(l)) / R;
    var sl = sunLon(T), sd = Math.asin(sin(e) * sin(sl)) / R, sr = Math.atan2(cos(e) * sin(sl), cos(sl)) / R;
    var ha = mod(280.46061837 + 360.98564736629 * (serial + (min - off) / 1440 + 2440587.5 - 2451545) + p.lon - ra + 180, 360) - 180;
    var alt = Math.asin(sin(p.lat) * sin(dec) + cos(p.lat) * cos(dec) * cos(ha)) / R, el = mod(l - sl, 360);
    var tilt = Math.atan2(sin(ha), Math.tan(p.lat * R) * cos(dec) - sin(dec) * cos(ha)) / R;
    var limb = Math.atan2(cos(sd) * sin(sr - ra), sin(sd) * cos(dec) - cos(sd) * sin(dec) * cos(sr - ra)) / R;
    return { alt: alt - 0.95 * cos(alt), ha: ha, e: el, lit: (1 - cos(el)) / 2, tilt: tilt, face: tilt - limb - 90 };
  }
  // Moonrise and moonset on a local day, or null when it does not happen that day
  function moonTimes(serial, id) {
    var o = { rise: null, set: null }, f = function (m) { return moonAt(serial, m, id).alt + 0.83; }, a = f(0);
    for (var m = 10; m <= 1440; m += 10) {
      var b = f(m);
      if (a < 0 !== b < 0) { var x = m - 10, y = m; for (var i = 0; i < 8; i++) { var c = (x + y) / 2; if (f(c) < 0 === a < 0) x = c; else y = c; } o[a < 0 ? 'rise' : 'set'] = (x + y) / 2; }
      a = b;
    }
    return o;
  }
  // The best minute of the day to see the moon in a dark sky: evening first, then before dawn. Null around the new moon.
  function moonNight(serial, id) {
    var s = solar(serial, id), best = null, h = 12, m, k;
    if (moonAt(serial, s.set, id).lit < 0.015) return null;
    for (m = Math.ceil(s.set + 45); m < 1440; m += 10) { k = moonAt(serial, m, id).alt; if (k > h) { h = k; best = m; if (k > 40) break; } }
    if (best == null) for (m = Math.floor(s.rise - 45); m > 0; m -= 10) { k = moonAt(serial, m, id).alt; if (k > h) { h = k; best = m; if (k > 40) break; } }
    if (best == null) for (h = 3, m = Math.ceil(s.set + 25); m < s.set + 60; m += 5) { k = moonAt(serial, m, id).alt; if (k > h) { h = k; best = m; } }
    return best;
  }

  // Sky keyframes: minutes from sunrise (first half of the day) or to sunset (second half)
  var SKY = [[-95, '#0A1436', '#1C2C5E', '#101B40'], [-35, '#1B2C66', '#8E6A8C', '#1A2450'], [4, '#22559A', '#FFC08A', '#1F3562'],
    [70, '#1A65AE', '#BFE0F0', '#1F4A72'], [200, '#1762B0', '#A9D8F2', '#1D4F78']];
  var DUSK = [[-95, '#0A1436', '#1C2C5E', '#101B40'], [-35, '#1D2558', '#A05C7C', '#191F48'], [4, '#2A4488', '#FF9C66', '#22305E'],
    [70, '#1D5CA4', '#FFDDA6', '#24476C'], [200, '#1762B0', '#A9D8F2', '#1D4F78']];
  function mix(a, b, t) {
    var o = '#';
    for (var i = 1; i < 7; i += 2) { var x = parseInt(a.substr(i, 2), 16), y = parseInt(b.substr(i, 2), 16); o += ('0' + Math.round(x + (y - x) * t).toString(16)).slice(-2); }
    return o;
  }
  function sky(sol, min) {
    var am = min < sol.noon, K = am ? SKY : DUSK, x = am ? min - sol.rise : sol.set - min, i = 0;
    x = Math.max(K[0][0], Math.min(K[4][0], x));
    while (i < 3 && x > K[i + 1][0]) i++;
    var t = (x - K[i][0]) / (K[i + 1][0] - K[i][0]);
    return { top: mix(K[i][1], K[i + 1][1], t), low: mix(K[i][2], K[i + 1][2], t), land: mix(K[i][3], K[i + 1][3], t),
      stars: Math.max(0, Math.min(1, (-20 - x) / 60)) };
  }

  window.Patro = { len: len, month: month, addBS: addBS, addAD: addAD, inst: inst, PLACES: PLACES, place: place, local: local, home: home, solar: solar, OFF: OFF, MONTHS: TAB.length, MONTH: MONTH, WEEK: WEEK, GM: GM, START: START, day: day, monthStart: monthStart, clock: clock, digits: digits,
    altitude: altitude, tithiAt: tithiAt, tithiName: tithiName, paksha: paksha, moon: moon, moonAt: moonAt, moonTimes: moonTimes, moonNight: moonNight, sky: sky, mix: mix };
})();
