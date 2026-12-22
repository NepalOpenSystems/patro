import { signal } from "@preact/signals";
import { REPOSITORY } from "../links.ts";
import { openOverlay } from "../state.ts";

export type Kind = "date" | "idea" | "bug";

export interface Feedback {
  readonly kind: Kind;
  readonly words: string;
  /** What it is about, such as a date. Empty when it is about nothing in particular. */
  readonly about: string;
}

export const draft = signal<Feedback>({ kind: "idea", words: "", about: "" });

export function giveFeedback(kind: Kind, about = ""): void {
  draft.value = { ...draft.peek(), kind, about };
  openOverlay("feedback");
}

/** Titles are in English, so that whoever looks after the issues can sort them. */
const TITLES: Record<Kind, string> = {
  date: "A date, tithi or holiday is wrong",
  idea: "Something new",
  bug: "Something is not working",
};

/** GitHub refuses longer addresses. Nepali letters take nine characters each in one. */
const LONGEST = 6000;

/** A new issue on GitHub with everything filled in. Nothing is sent until the person sends it there. */
export function issueUrl({ kind, words, about }: Feedback): string {
  const url = new URL(`${REPOSITORY}/issues/new`);
  url.searchParams.set("title", about ? `${TITLES[kind]}: ${about}` : TITLES[kind]);
  const letters = [...`${words.trim()}\n\nPatro on the web`];
  do {
    url.searchParams.set("body", letters.join(""));
    letters.splice(-Math.ceil(letters.length / 10));
  } while (url.href.length > LONGEST && letters.length > 0);
  return url.href;
}
