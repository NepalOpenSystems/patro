import { effect, signal } from "@preact/signals";
import { chosen, isObject } from "../settings.ts";
import { covered, todaySerial } from "../state.ts";
import { account } from "./account.ts";
import { type Asking, isTimeToAsk } from "./askRule.ts";

// Offers an account once, when there is something worth keeping: from the second day on, after the person has changed
// their settings twice. Whatever they answer, it never comes back.

const KEY = "patro-ask";

function read(): Asking {
  const fresh = { since: todaySerial.peek(), changes: 0, answered: false };
  try {
    const value: unknown = JSON.parse(localStorage.getItem(KEY) ?? "null");
    if (!isObject(value) || typeof value.since !== "number" || typeof value.changes !== "number") return fresh;
    return { since: value.since, changes: value.changes, answered: value.answered === true };
  } catch {
    return fresh;
  }
}

const asking = signal<Asking>(read());

function save(change: Partial<Asking>): void {
  asking.value = { ...asking.peek(), ...change };
  try {
    localStorage.setItem(KEY, JSON.stringify(asking.peek()));
  } catch {
    // Storage is blocked. Then the question never comes, since no day is remembered.
  }
}
save({});

let before = chosen.peek();
effect(() => {
  const isOpen = covered.value;
  const now = chosen.peek();
  if (!isOpen && JSON.stringify(now) !== JSON.stringify(before)) save({ changes: asking.peek().changes + 1 });
  before = now;
});

export const isAsking = () => account.value === null && isTimeToAsk(asking.value, todaySerial.value);
export const answerAsk = () => save({ answered: true });
