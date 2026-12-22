import type { ComponentChildren } from "preact";
import { useEffect, useRef, useState } from "preact/hooks";
import { closeOverlay, type Overlay, overlays, text } from "../state.ts";
import { PillButton } from "./parts.tsx";
import { Toast } from "./Toast.tsx";
import "./Dialog.css";

interface DialogProps {
  name: Overlay;
  title: string;
  /** The word on the button that closes it. */
  done?: string;
  /** A page of its own fills a phone and draws its own head. */
  page?: boolean;
  children: ComponentChildren;
}

/** A sheet from the bottom on phones, a card in the middle on wide windows. What it holds is made when it opens. */
export function Dialog({ name, title, done, page = false, children }: DialogProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const open = overlays.value.includes(name);
  const [shown, setShown] = useState(open);
  const close = () => dialog.current?.close();

  if (open && !shown) setShown(true);

  useEffect(() => {
    const { current: it } = dialog;
    if (!it) return;
    if (open) {
      if (!it.open) it.showModal();
      return;
    }
    it.close();
    // It stays drawn until it has slid away.
    const gone = setTimeout(() => setShown(false), 450);
    return () => clearTimeout(gone);
  }, [open]);

  return (
    // The keyboard closes it with Escape, which the browser does by itself.
    // biome-ignore lint/a11y/useKeyWithClickEvents: a click on the backdrop is only a shortcut.
    <dialog
      ref={dialog}
      class="dialog"
      data-name={name}
      data-page={page}
      aria-label={title}
      onClose={() => closeOverlay(name)}
      onClick={(event) => {
        if (event.target === event.currentTarget) close();
      }}
    >
      {shown &&
        (page ? (
          children
        ) : (
          <div class="dialog-body">
            <div class="screen-head">
              <h2>{title}</h2>
              <PillButton onClick={close}>{done ?? text("भयो", "Done")}</PillButton>
            </div>
            <div class="dialog-scroll">{children}</div>
          </div>
        ))}
      {overlays.value.at(-1) === name && <Toast />}
    </dialog>
  );
}
