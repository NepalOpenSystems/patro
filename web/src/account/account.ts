import { signal } from "@preact/signals";
import { isObject } from "../settings.ts";
import { NOTHING, type Shared } from "./shared.ts";

// Who is signed in on this device. It is known without Firebase, which is large and only loads when there is an account
// or somebody opens one.

export interface Account {
  readonly id: string;
  readonly email: string;
  /** False for somebody who only ever used Google. */
  readonly hasPassword: boolean;
  /** What the account and this device agreed on last. The difference to the settings is what must still be sent. */
  readonly agreed: Shared;
  /** The account is being deleted, and that has to be finished. */
  readonly leaving?: boolean;
}

const KEY = "patro-account";

function parse(json: string | null): Account | null {
  try {
    const value: unknown = JSON.parse(json ?? "null");
    if (!isObject(value) || typeof value.id !== "string" || typeof value.email !== "string") return null;
    return {
      ...(value as unknown as Account),
      hasPassword: value.hasPassword !== false,
      agreed: { ...NOTHING, ...(value.agreed as Shared) },
    };
  } catch {
    return null;
  }
}

function read(): Account | null {
  try {
    return parse(localStorage.getItem(KEY));
  } catch {
    return null; // Storage is blocked.
  }
}

export const account = signal<Account | null>(read());

/** Saved at once, so that another tab never sends the same change again. */
export function setAccount(to: Account | null): void {
  try {
    if (to) localStorage.setItem(KEY, JSON.stringify(to));
    else localStorage.removeItem(KEY);
  } catch {
    // Storage is full or blocked: this tab still knows.
  }
  account.value = to;
}

addEventListener("storage", (event) => {
  if (event.key === KEY) account.value = parse(event.newValue);
});

export const loadSync = () => import("./firebase.ts");

/** Goes on with the sync of an account that is signed in, once there is a network. */
export function resumeSync(): void {
  if (!account.value) return;
  loadSync()
    .then((it) => it.resume())
    .catch(() => addEventListener("online", resumeSync, { once: true }));
}
