import type { ComponentChildren } from "preact";
import { useEffect, useRef } from "preact/hooks";
import { type Overlay, overlay, text } from "../state.ts";
import { PillButton } from "./parts.tsx";
import "./Dialog.css";

/** Settings and Places. A sheet from the bottom on phones, a card in the middle on wide windows. */
export function Dialog({ name, title, children }: { name: Overlay; title: string; children: ComponentChildren }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const open = overlay.value === name;
  const close = () => dialog.current?.close();

  useEffect(() => {
    if (open) dialog.current?.showModal();
    else dialog.current?.close();
  }, [open]);

  return (
    // The keyboard closes it with Escape, which the browser does by itself.
    // biome-ignore lint/a11y/useKeyWithClickEvents: a click on the backdrop is only a shortcut.
    <dialog
      ref={dialog}
      class="dialog"
      aria-label={title}
      onClose={() => {
        if (overlay.value === name) overlay.value = null;
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) close();
      }}
    >
      <div class="dialog-body">
        <div class="screen-head">
          <h2>{title}</h2>
          <PillButton onClick={close}>{text("भयो", "Done")}</PillButton>
        </div>
        <div class="dialog-scroll">{children}</div>
      </div>
    </dialog>
  );
}
