import { expect, test, vi } from "vitest";

vi.mock("../state.ts", () => ({ openOverlay: vi.fn() }));
const { issueUrl } = await import("./feedback.ts");

test("an issue holds what was written and what it is about", () => {
  const { hostname, pathname, searchParams } = new URL(
    issueUrl({ kind: "date", words: " The tithi & date differ ", about: "4 May 2028" }),
  );
  expect(hostname + pathname).toBe("github.com/NepalOpenSystems/patro/issues/new");
  expect(searchParams.get("title")).toBe("A date, tithi or holiday is wrong: 4 May 2028");
  expect(searchParams.get("body")).toMatch(/^The tithi & date differ\n/);
});

test("a very long text still makes an address that GitHub takes, without half letters", () => {
  const url = issueUrl({ kind: "bug", words: "तिथि मिलेन। 🌙 ".repeat(400), about: "" });
  expect(url.length).toBeLessThanOrEqual(6000);
  expect(new URL(url).searchParams.get("body")).not.toContain("\ufffd");
});
