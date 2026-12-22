import { expect, it } from "vitest";
import { PLACES } from "../calendar/places.ts";
import { findPlaces } from "./find.ts";

const ids = (query: string) => findPlaces(PLACES, query).map((place) => place.id);

it("finds by city or country in either language", () => {
  expect(ids(" syd ")).toEqual(["syd"]);
  expect(ids("अस्ट्रेलिया")).toEqual(["syd", "mel"]);
  expect(ids("united")).toEqual(["lon", "nyc", "dfw", "lax"]);
  expect(ids("")).toHaveLength(PLACES.length);
  expect(ids("zzz")).toEqual([]);
});
