import { beforeAll, describe, expect, it, vi } from "vitest";
import { PLACES } from "./calendar/places.ts";

// The app's own state, on a device in Perth, which was a stand-in before the list had it.
let app: typeof import("./state.ts");
let store: typeof import("./settings.ts");
let shared: typeof import("./account/shared.ts");

beforeAll(async () => {
  vi.stubGlobal("localStorage", { getItem: () => null, setItem: () => {} });
  vi.stubGlobal("addEventListener", () => {});
  vi.stubGlobal("matchMedia", () => ({ matches: false, addEventListener: () => {} }));
  vi.stubGlobal("location", { hash: "" });
  vi.stubGlobal("innerWidth", 390);
  vi.stubGlobal("innerHeight", 844);
  vi.stubGlobal("document", { documentElement: { style: { setProperty: () => {} } } });
  vi.spyOn(Intl.DateTimeFormat.prototype, "resolvedOptions").mockReturnValue({
    timeZone: "Australia/Perth",
  } as Intl.ResolvedDateTimeFormatOptions);
  app = await import("./state.ts");
  store = await import("./settings.ts");
  shared = await import("./account/shared.ts");
});

const listed = () => app.places.value.map((it) => it.id);
const place = (id: string) => PLACES.find((it) => it.id === id) as (typeof PLACES)[number];

describe("a saved here", () => {
  it("is the place of this zone, once", () => {
    store.chosen.value = { welcomed: true, places: ["ktm", "here", "perth"], otherPlace: "here" };
    expect(listed()).toEqual(["perth", "ktm"]);
    expect(app.home.value).toBe(app.here);
  });

  it("is never sent to an account", () => {
    expect(shared.sharedOf(store.chosen.value, "me").places).toEqual(["ktm", "perth"]);
  });

  it("goes with its place when that is removed", () => {
    store.chosen.value = { welcomed: true, places: ["ktm", "doh", "here"], otherPlace: "doh" };
    store.chosen.value = { ...store.chosen.value, places: ["ktm", "here", "doh"] };
    expect(app.togglePlace(place("doh"))).toBe(true);
    expect(store.chosen.value).toEqual({ welcomed: true, places: ["ktm", "here"] });
  });
});

describe("the limit of 30", () => {
  const ids = (count: number) => ["ktm", ...Array.from({ length: count - 1 }, (_, i) => `unknown-${i}`)];

  it("refuses one more, counting ids that are not known", () => {
    store.chosen.value = { welcomed: true, places: ids(30) };
    expect(app.togglePlace(place("doh"))).toBe(false);
    expect(store.chosen.value.places).toEqual(ids(30));
  });

  it("does not count here", () => {
    store.chosen.value = { welcomed: true, places: [...ids(29), "here"] };
    expect(app.togglePlace(place("doh"))).toBe(true);
    expect(listed()).toContain("doh");
  });

  it("always removes, and keeps the ids that are not known", () => {
    store.chosen.value = { welcomed: true, places: [...ids(30), "doh"] };
    expect(app.togglePlace(place("doh"))).toBe(true);
    expect(store.chosen.value.places).toEqual(ids(30));
  });
});
