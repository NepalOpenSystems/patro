import { text } from "../state.ts";
import { say } from "./Toast.tsx";

export async function copyLink(link: string): Promise<void> {
  try {
    await navigator.clipboard.writeText(link);
    say(text("लिङ्क कपी भयो", "Link copied"));
  } catch {
    // The browser keeps the clipboard to itself, so the person copies it from here.
    say(link);
  }
}
