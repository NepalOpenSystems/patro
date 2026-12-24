import type { PatroDay } from "../calendar/calendar.ts";
import { AD_MONTHS, digits, type Language, MONTHS, tithiName, WEEKDAYS } from "../calendar/names.ts";
import type { Place } from "../calendar/places.ts";
import { INVITE, INVITE_CODE } from "../links.ts";
import { paintSky } from "../sky/SkyPicture.tsx";
import type { Theme } from "../theme/themes.ts";

// Today's page of the calendar, as a picture. What is on the screen is exactly what a friend gets, code and all, because
// some apps keep a picture and drop the words sent with it.

export const LEAF = { width: 300, height: 392, sky: 244 } as const;
const INK = "#16213e";
const MUTE = "#56617f";

export interface LeafProps {
  theme: Theme;
  place: Place;
  minute: number;
  day: PatroDay;
  language: Language;
}

/** The words on the page. The language's own calendar leads, and the other one follows on the paper. */
export function leafWords(day: PatroDay, language: Language) {
  const bs = `${MONTHS[language][day.month]} ${language === "ne" ? digits(day.year) : day.year}`;
  const ad = `${AD_MONTHS[day.adMonth]} ${day.adYear}`;
  const tithi = tithiName(day.tithi.index, language);
  const weekday = WEEKDAYS[language][day.weekday] ?? "";
  return language === "ne"
    ? { weekday, day: digits(day.day), month: bs, other: `${day.adDay} ${ad}`, tithi, name: "पात्रो" }
    : { weekday, day: String(day.adDay), month: ad, other: `${day.day} ${bs}`, tithi, name: "Patro" };
}

/** Draws the page over the whole canvas, `density` pixels to a unit. */
export function drawLeaf(canvas: HTMLCanvasElement, density: number, icon: CanvasImageSource | null, of: LeafProps) {
  const paper = canvas.getContext("2d");
  if (!paper) return;
  const { width, height, sky } = LEAF;
  canvas.width = width * density;
  canvas.height = height * density;
  const words = leafWords(of.day, of.language);
  const { fontFamily } = getComputedStyle(canvas);

  paintSky(paper, width * density, sky * density, { ...of, crop: [20, 85, 350, 285] });
  paper.scale(density, density);
  paper.fillStyle = "#fff";
  paper.fillRect(0, sky, width, height - sky);

  const write = (
    words: string,
    x: number,
    y: number,
    size: number,
    weight: number,
    color: string,
    room: number = width,
  ) => {
    paper.font = `${weight} ${size}px ${fontFamily}`;
    const { width: long } = paper.measureText(words);
    if (long > room) paper.font = `${weight} ${(size * room) / long}px ${fontFamily}`;
    paper.fillStyle = color;
    paper.fillText(words, x, y);
  };

  paper.textAlign = "center";
  paper.shadowColor = "rgb(10 16 36 / 45%)";
  paper.shadowBlur = 16 * density;
  paper.shadowOffsetY = 2 * density;
  write(words.weekday, width / 2, 60, 19, 600, "#fff");
  write(words.day, width / 2, 152, 108, 700, "#fff");
  write(words.month, width / 2, 184, 23, 600, "#fff", width - 40);
  paper.shadowColor = "transparent";

  paper.textAlign = "left";
  const room = 154;
  write(words.other, 20, sky + 38, 18, 700, INK, room);
  write(words.tithi, 20, sky + 62, 16, 500, MUTE, room);
  if (icon) paper.drawImage(icon, 20, sky + 91, 32, 32);
  write(words.name, 60, sky + 114, 20, 700, INK, room - 40);

  paper.save();
  const side = 104;
  paper.translate(width - side - 18, sky + 22);
  paper.scale(side / INVITE_CODE.size, side / INVITE_CODE.size);
  paper.fillStyle = INK;
  paper.fill(new Path2D(INVITE_CODE.path));
  paper.restore();
}

export const invitation = (language: Language): string =>
  language === "ne"
    ? "म नेपाली मिति, तिथि र बिदा पात्रोमा हेर्छु। तपाईं पनि हेर्नुहोस्:"
    : "I use Patro for Nepali dates, tithi and holidays. Have a look:";

/** What the system's share sheet gets: the picture too, where the browser can send files. */
export function shareData(language: Language, picture: Blob | null): ShareData {
  const words: ShareData = { text: `${invitation(language)} ${INVITE}` };
  if (!picture) return words;
  const full = { ...words, files: [new File([picture], "patro.png", { type: "image/png" })] };
  return navigator.canShare?.(full) ? full : words;
}
