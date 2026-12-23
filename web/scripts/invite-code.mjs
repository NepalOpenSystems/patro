// Draws the QR code of the link in core/invite.json, and saves it there as SVG path data. Run it after changing the link.
import { readFileSync, writeFileSync } from "node:fs";
import { encode } from "uqr";

const file = new URL("../../core/invite.json", import.meta.url);
const { link } = JSON.parse(readFileSync(file, "utf8"));
const { data, size } = encode(link, { ecc: "M", border: 0 });

let path = "";
data.forEach((row, y) => {
  for (let x = 0; x < size; x++) {
    const from = x;
    while (row[x]) x++;
    if (x > from) path += `M${from} ${y}h${x - from}v1h-${x - from}z`;
  }
});
writeFileSync(file, `${JSON.stringify({ link, code: { size, path } }, null, 2)}\n`);
