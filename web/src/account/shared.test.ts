import { describe, expect, test } from "vitest";
import type { Chosen } from "../settings.ts";
import type { OwnTheme } from "../theme/themes.ts";
import { changesBetween, isNothing, join, leave, NOTHING, receive, release, type Shared, sharedOf } from "./shared.ts";

const ME = "me";
const art = { picture: "picture-1", x: 195, y: 260, width: 200, front: true, soft: false };
const theme = (id: string, more: Partial<OwnTheme> = {}): OwnTheme => ({
  id,
  name: id,
  hue: 200,
  skyline: true,
  art: null,
  ...more,
});
const shared = (more: Partial<Shared>): Shared => ({ ...NOTHING, ...more });

describe("what is sent", () => {
  test("is only what the person chose, never a default or this device's own place", () => {
    const chosen: Chosen = { look: "dark", places: ["here", "ktm"], welcomed: true };
    expect(sharedOf(chosen, ME)).toEqual({ fields: { look: "dark" }, places: ["ktm"], themes: [] });
  });

  test("leaves out the themes of another account", () => {
    const chosen: Chosen = { ownThemes: [theme("a"), theme("b", { account: ME }), theme("c", { account: "other" })] };
    expect(sharedOf(chosen, ME).themes.map((it) => it.id)).toEqual(["a", "b"]);
  });

  test("is only the fields that changed", () => {
    const before = shared({ fields: { look: "dark", font: "mukta", showTithi: false } });
    const after = shared({ fields: { look: "light", showTithi: false } });
    expect([...changesBetween(before, after).fields]).toEqual([
      ["look", "light"],
      ["font", undefined],
    ]);
    expect(isNothing(changesBetween(after, after))).toBe(true);
  });

  test.each([
    [null, ["ktm", "syd"], { kind: "whole", ids: ["ktm", "syd"] }],
    [["ktm"], ["ktm", "syd"], { kind: "added", ids: ["syd"] }],
    [["ktm", "syd", "doh"], ["ktm", "doh"], { kind: "removed", ids: ["syd"] }],
    [["ktm", "syd"], ["syd", "ktm"], { kind: "whole", ids: ["syd", "ktm"] }],
    [["ktm", "syd"], ["ktm", "doh"], { kind: "whole", ids: ["ktm", "doh"] }],
    [["ktm"], ["ktm"], { kind: "none" }],
  ])("sends places %j to %j the smallest way", (before, after, change) => {
    expect(changesBetween(shared({ places: before }), shared({ places: after })).places).toEqual(change);
  });

  test("tells new, edited and deleted themes apart", () => {
    const before = shared({ themes: [theme("a"), theme("b", { art }), theme("c")] });
    const moved = theme("b", { art: { ...art, x: 100 } });
    const { added, edited, removed } = changesBetween(before, shared({ themes: [theme("d"), theme("a"), moved] }));
    expect(added.map((it) => it.id)).toEqual(["d"]);
    expect(edited).toEqual([{ before: before.themes[1], after: moved }]);
    expect(removed.map((it) => it.id)).toEqual(["c"]);
  });
});

describe("signing in for the first time on a device", () => {
  const device: Chosen = {
    look: "dark",
    font: "baloo",
    places: ["here", "ktm", "doh"],
    ownThemes: [theme("mine"), theme("theirs", { account: "other" })],
    welcomed: true,
  };
  const remote = shared({ fields: { look: "light", theme: "lali" }, places: ["syd", "ktm"], themes: [theme("old")] });
  const joined = join(device, remote, ME);

  test("the account wins, and the device adds what the account lacks", () => {
    expect(joined).toMatchObject({ look: "light", theme: "lali", font: "baloo", welcomed: true });
    expect(joined.places).toEqual(["here", "syd", "ktm", "doh"]);
    expect(joined.ownThemes?.map((it) => [it.id, it.account])).toEqual([
      ["old", ME],
      ["mine", ME],
      ["theirs", "other"],
    ]);
  });

  test("only the additions are sent afterwards", () => {
    const changes = changesBetween(remote, sharedOf(joined, ME));
    expect([...changes.fields]).toEqual([["font", "baloo"]]);
    expect(changes.places).toEqual({ kind: "added", ids: ["doh"] });
    expect(changes.added.map((it) => it.id)).toEqual(["mine"]);
    expect(changes.edited.length + changes.removed.length).toBe(0);
  });
});

describe("a change from another device", () => {
  const before = shared({ fields: { look: "dark", font: "mukta" }, places: ["ktm"], themes: [theme("a"), theme("b")] });
  const chosen: Chosen = {
    look: "dark",
    font: "mukta",
    places: ["ktm"],
    ownThemes: [theme("a", { account: ME }), theme("b", { account: ME })],
  };

  test("is taken in as it is", () => {
    const remote = shared({ fields: { look: "light" }, places: ["ktm", "syd"], themes: [theme("b", { hue: 9 })] });
    const next = receive(chosen, before, remote, ME);
    expect(sharedOf(next, ME)).toEqual({ ...remote, themes: [theme("b", { hue: 9, account: ME })] });
    expect(next.font).toBeUndefined();
  });

  test("does not undo what is still waiting to be sent", () => {
    const edited = { ...chosen, look: "auto" as const, ownThemes: [theme("new"), theme("b", { hue: 1, account: ME })] };
    const remote = shared({ ...before, fields: { look: "light", font: "noto" } });
    const next = receive(edited, before, remote, ME);
    expect(next).toMatchObject({ look: "auto", font: "noto" });
    expect(next.ownThemes?.map((it) => [it.id, it.hue])).toEqual([
      ["new", 200],
      ["b", 1],
    ]);
  });
});

test("signing out takes the themes of the account along", () => {
  const chosen: Chosen = { theme: "a", look: "dark", ownThemes: [theme("a", { account: ME }), theme("b")] };
  expect(leave(chosen, ME)).toEqual({ theme: "himal", look: "dark", ownThemes: [theme("b")] });
  expect(leave({ ...chosen, theme: "b" }, ME).theme).toBe("b");
});

test("deleting the account leaves them here, for nobody's account", () => {
  const chosen: Chosen = { theme: "a", ownThemes: [theme("a", { account: ME })] };
  expect(release(chosen, ME)).toEqual({ theme: "a", ownThemes: [theme("a")] });
});
