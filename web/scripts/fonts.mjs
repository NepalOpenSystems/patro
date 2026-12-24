// Cuts the shared fonts in fonts/ down to the characters the app uses, as WOFF2 files in .fonts/.
// Runs before `npm run dev` and `npm run build`, and does nothing when nothing changed.
import { createHash } from "node:crypto";
import { existsSync, globSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import subsetFont from "subset-font";

const web = new URL("../", import.meta.url);
const source = new URL("../fonts/res/font/", web);
const out = new URL(".fonts/", web);

// Every string is in the source or in the list of places, so their letters are all that is ever shown.
const places = readFileSync(new URL("../core/places/places.json", web), "utf8");
const code = globSync("src/**/*.{ts,tsx}", { cwd: web })
  .sort()
  .map((file) => readFileSync(new URL(file, web), "utf8"))
  .join("");
const letters = (text, wanted) => [...new Set(text.match(wanted))].sort().join("");
const devanagari = letters(code + places, /[\u0900-\u097f]/g);
// Names such as São Paulo and Zürich. fonts.css gives the same block to the Latin files.
const accented = letters(places, /[\u00c0-\u017f]/g);
const latin = String.fromCharCode(...Array.from({ length: 95 }, (_, i) => i + 32)) + "–’…·" + accented;

const weights = { min: 400, max: 700 };
const FONTS = [
  ["anek", "anek_devanagari.ttf", { wght: weights, wdth: 100 }],
  ["mukta-400", "mukta_regular.ttf"],
  ["mukta-500", "mukta_medium.ttf"],
  ["mukta-600", "mukta_semibold.ttf"],
  ["mukta-700", "mukta_bold.ttf"],
  ["noto", "noto_sans_devanagari.ttf", { wght: weights, wdth: 100 }],
  ["baloo", "baloo_2.ttf", { wght: weights }],
];
const jobs = FONTS.flatMap(([name, file, variationAxes]) => [
  { name: `${name}-latin`, file, variationAxes, text: latin },
  { name: `${name}-devanagari`, file, variationAxes, text: `${devanagari} \u200c\u200d` },
]);
jobs.push({
  name: "anek-narrow",
  file: "anek_devanagari.ttf",
  variationAxes: { wght: weights, wdth: 75 },
  text: latin,
});

/**
 * Gives every font the same line: a line's digits sit in its middle, and changing the font moves nothing. CSS has
 * ascent-override for this, but Safari does not know it yet.
 */
function evenLines(file) {
  const font = readFileSync(new URL(file, source));
  const tables = {};
  for (let at = 12; at < 12 + font.readUInt16BE(4) * 16; at += 16) {
    tables[font.toString("latin1", at, at + 4)] = font.readUInt32BE(at + 8);
  }
  const unit = font.readUInt16BE(tables.head + 18);
  const [up, down] = [1.03 * unit, 0.37 * unit].map(Math.round);
  for (const at of [tables.hhea + 4, tables["OS/2"] + 68]) {
    font.writeInt16BE(up, at);
    font.writeInt16BE(-down, at + 2);
    font.writeInt16BE(0, at + 4);
  }
  font.writeUInt16BE(up, tables["OS/2"] + 74);
  font.writeUInt16BE(down, tables["OS/2"] + 76);
  return font;
}

const hash = createHash("sha256")
  .update(readFileSync(new URL(import.meta.url)))
  .update(devanagari)
  .update(latin);
for (const [, file] of FONTS) hash.update(readFileSync(new URL(file, source)));
const key = hash.digest("hex");
const stamp = new URL("stamp", out);

if (!existsSync(stamp) || readFileSync(stamp, "utf8") !== key) {
  mkdirSync(out, { recursive: true });
  for (const { name, file, variationAxes, text } of jobs) {
    const font = await subsetFont(evenLines(file), text, {
      targetFormat: "woff2",
      ...(variationAxes && { variationAxes }),
    });
    writeFileSync(new URL(`${name}.woff2`, out), font);
  }
  writeFileSync(stamp, key);
}
