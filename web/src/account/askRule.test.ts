import { expect, test } from "vitest";
import { isTimeToAsk } from "./askRule.ts";

test("an account is offered on a later day, after two changes, and only once", () => {
  const ready = { since: 10, changes: 2, answered: false };
  expect(isTimeToAsk(ready, 11)).toBe(true);
  expect(isTimeToAsk(ready, 10)).toBe(false);
  expect(isTimeToAsk({ ...ready, changes: 1 }, 20)).toBe(false);
  expect(isTimeToAsk({ ...ready, answered: true }, 20)).toBe(false);
});
