import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { PLACES, placeById, placeForZone, POPULAR } from "../calendar/places.ts";
import { find, findWith, groups } from "./find.ts";

/** Query, how many places it finds, and the first of them in order. */
type Row = [string, number, string[]];

const { search } = JSON.parse(
  readFileSync(join(import.meta.dirname, "../../../core/test-vectors/search.json"), "utf8"),
) as { search: Row[] };

it("matches every shared search vector", () => {
  expect(search.length).toBeGreaterThan(0);
  const found = search.map(([query]): Row => {
    const places = find(query);
    return [query, places.length, places.slice(0, 8).map((it) => it.id)];
  });
  expect(found).toEqual(search);
});

describe("the picker", () => {
  // A zone that the list has no place for.
  const here = placeForZone("Etc/GMT+3", Date.UTC(2026, 0, 1) / 60_000);
  const yours = ["ktm", "pokhara", "zurich"].map((id) => placeById(id)).filter((it) => it !== undefined);

  it("puts the stand-in on top of what it matches", () => {
    expect(here.id).toBe("here");
    expect(findWith(here, "this place")[0]).toBe(here);
    expect(findWith(here, "pokhara").map((it) => it.id)).toEqual(["pokhara"]);
  });

  it("shows every place once, yours first and then the popular ones", () => {
    const found = groups(yours, here, "en");
    const all = [...found.yours, ...found.popular, ...found.rest];
    expect(new Set(all).size).toBe(all.length);
    expect(all).toHaveLength(PLACES.length + 1);
    expect(found.popular[0]).toBe(here);
    expect(found.popular.slice(1)).toEqual(PLACES.slice(0, POPULAR).filter((it) => !yours.includes(it)));
  });

  it("sorts the rest by name in the language shown", () => {
    for (const language of ["ne", "en"] as const) {
      const names = groups(yours, here, language).rest.map((it) => it[language]);
      expect(names).toEqual([...names].sort(new Intl.Collator(language).compare));
    }
  });
});
