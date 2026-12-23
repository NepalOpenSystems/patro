import { expect, test, vi } from "vitest";

vi.mock("../sky/SkyPicture.tsx", () => ({ paintSky: vi.fn() }));
const { day } = await import("../calendar/calendar.ts");
const { leafWords, shareData } = await import("./leaf.ts");
const { INVITE, INVITE_CODE } = await import("../links.ts");

const today = day(Date.UTC(2026, 11, 23) / 86_400_000);

test("the page leads with the calendar of its language", () => {
  if (!today) throw new Error("No such day");
  expect(leafWords(today, "en")).toMatchObject({ day: "23", month: "December 2026", other: "8 Poush 2083" });
  expect(leafWords(today, "ne")).toMatchObject({ day: "८", month: "पुस २०८३", other: "23 December 2026" });
});

test("a friend always gets the link, and the picture only where files can be sent", () => {
  const picture = new Blob(["page"], { type: "image/png" });
  vi.stubGlobal("navigator", { canShare: () => false });
  expect(shareData("en", picture)).toEqual({ text: expect.stringContaining(INVITE) });
  vi.stubGlobal("navigator", { canShare: () => true });
  expect(shareData("ne", picture)).toMatchObject({
    text: expect.stringContaining(INVITE),
    files: [{ name: "patro.png", type: "image/png" }],
  });
  vi.unstubAllGlobals();
});

test("the QR code is the one of the link", async () => {
  const { encode } = await import("uqr");
  const { data, size } = encode(INVITE, { ecc: "M", border: 0 });
  const dark = Array.from({ length: size }, () => Array<boolean>(size).fill(false));
  for (const [, x, y, long] of INVITE_CODE.path.matchAll(/M(\d+) (\d+)h(\d+)/g)) {
    dark[Number(y)]?.fill(true, Number(x), Number(x) + Number(long));
  }
  expect(INVITE_CODE.size).toBe(size);
  expect(dark).toEqual(data);
});
