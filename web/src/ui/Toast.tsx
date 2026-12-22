import { signal } from "@preact/signals";
import "./Toast.css";

interface Message {
  readonly text: string;
  readonly action?: { readonly name: string; readonly run: () => void };
}

const toast = signal<Message | null>(null);
let timer = 0;

/** Says something short at the bottom. With something to undo it stays longer. */
export function say(text: string, action?: Message["action"]): void {
  toast.value = action ? { text, action } : { text };
  clearTimeout(timer);
  timer = window.setTimeout(
    () => {
      toast.value = null;
    },
    action ? 5000 : 2400,
  );
}

/** Lies in whatever is on top, since a modal dialog makes everything outside it unreachable. */
export function Toast() {
  const message = toast.value;
  return (
    <div class="toast" role="status">
      {message && (
        <p key={message.text}>
          {message.text}
          {message.action && (
            <button
              type="button"
              onClick={() => {
                toast.value = null;
                message.action?.run();
              }}
            >
              {message.action.name}
            </button>
          )}
        </p>
      )}
    </div>
  );
}
