export type Language = "ne" | "en";

type Names = Readonly<Record<Language, readonly string[]>>;

/** Replaces 0-9 with Devanagari digits. */
export function digits(value: string | number): string {
  return String(value).replace(/[0-9]/g, (c) => String.fromCharCode(0x0966 + Number(c)));
}

export function number(value: number, lang: Language): string {
  return lang === "ne" ? digits(value) : String(value);
}

export const MONTHS: Names = {
  ne: ["वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"],
  en: [
    "Baisakh",
    "Jestha",
    "Asar",
    "Shrawan",
    "Bhadra",
    "Ashwin",
    "Kartik",
    "Mangsir",
    "Poush",
    "Magh",
    "Falgun",
    "Chaitra",
  ],
};

export const WEEKDAYS: Names = {
  ne: ["आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार"],
  en: ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"],
};

export const WEEKDAYS_SHORT: Names = {
  ne: ["आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि"],
  en: ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"],
};

export const AD_MONTHS: readonly string[] = [
  "January",
  "February",
  "March",
  "April",
  "May",
  "June",
  "July",
  "August",
  "September",
  "October",
  "November",
  "December",
];

function pick(list: readonly string[], index: number): string {
  const name = list[index];
  if (name === undefined) throw new RangeError(`no name ${index}`);
  return name;
}

export function adMonthShort(i: number): string {
  return pick(AD_MONTHS, i).slice(0, 3);
}

const TITHIS: Names = {
  ne: [
    "प्रतिपदा",
    "द्वितीया",
    "तृतीया",
    "चतुर्थी",
    "पञ्चमी",
    "षष्ठी",
    "सप्तमी",
    "अष्टमी",
    "नवमी",
    "दशमी",
    "एकादशी",
    "द्वादशी",
    "त्रयोदशी",
    "चतुर्दशी",
  ],
  en: [
    "Pratipada",
    "Dwitiya",
    "Tritiya",
    "Chaturthi",
    "Panchami",
    "Shashthi",
    "Saptami",
    "Ashtami",
    "Navami",
    "Dashami",
    "Ekadashi",
    "Dwadashi",
    "Trayodashi",
    "Chaturdashi",
  ],
};

const PURNIMA = 14;
const AUNSI = 29;

/** `index` is 0 to 29, as in `Tithi`. */
export function tithiName(index: number, lang: Language): string {
  if (index === PURNIMA) return lang === "ne" ? "पूर्णिमा" : "Purnima";
  if (index === AUNSI) return lang === "ne" ? "औंसी" : "Aunsi";
  return pick(TITHIS[lang], index % 15);
}

export function paksha(index: number, lang: Language): string {
  if (lang === "ne") return index < 15 ? "शुक्ल पक्ष" : "कृष्ण पक्ष";
  return index < 15 ? "Shukla, waxing" : "Krishna, waning";
}

/** Ekadashi, Purnima and Aunsi. */
export function isKeyTithi(index: number): boolean {
  return index === 10 || index === 25 || index === PURNIMA || index === AUNSI;
}

function nepaliDayPart(hour: number): string {
  if (hour < 4) return "राति";
  if (hour < 12) return "बिहान";
  if (hour < 16) return "दिउँसो";
  if (hour < 19) return "साँझ";
  return "राति";
}

/** A clock reading in parts: the Nepali time of day goes `before`, English AM or PM `after`. */
export function clockParts(minute: number, lang: Language): { before: string; time: string; after: string } {
  const total = ((Math.floor(minute + 0.5) % 1440) + 1440) % 1440;
  const hour = Math.floor(total / 60);
  const time = `${hour % 12 || 12}:${String(total % 60).padStart(2, "0")}`;
  if (lang === "ne") return { before: nepaliDayPart(hour), time: digits(time), after: "" };
  return { before: "", time, after: hour < 12 ? "AM" : "PM" };
}

export function clock(minute: number, lang: Language): string {
  const { before, time, after } = clockParts(minute, lang);
  return lang === "ne" ? `${before} ${time}` : `${time} ${after}`;
}
