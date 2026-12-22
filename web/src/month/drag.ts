import { useRef } from "preact/hooks";
import { monthOpen, step, toggleMonth } from "../state.ts";
import { wide } from "../ui/layout.ts";

const START = 8;
const SIDEWAYS = 44;
const UPRIGHT = 40;

/**
 * Drags on the calendar: sideways to the next week or month, up to open the month, down to fold it.
 * `follow` moves the weeks under the finger, and gets null when the finger lets go without a step.
 */
export function useCalendarDrag(follow: (dx: number | null) => void) {
  const drag = useRef<{ x: number; y: number; way: "" | "x" | "y" } | null>(null);

  const end = (event: PointerEvent) => {
    const it = drag.current;
    drag.current = null;
    if (!it?.way) return;
    const dx = event.clientX - it.x;
    const dy = event.clientY - it.y;
    const finished = event.type === "pointerup";
    if (it.way === "x") {
      if (finished && Math.abs(dx) > SIDEWAYS) step(dx < 0 ? 1 : -1);
      else follow(null);
    } else if (finished && !wide.value && (monthOpen.value ? dy > UPRIGHT : dy < -UPRIGHT)) {
      toggleMonth();
    }
  };

  return {
    onPointerDown(event: PointerEvent) {
      if (event.isPrimary && event.button === 0) drag.current = { x: event.clientX, y: event.clientY, way: "" };
    },
    onPointerMove(event: PointerEvent & { currentTarget: HTMLElement }) {
      const it = drag.current;
      if (!it || !event.isPrimary) return;
      const dx = event.clientX - it.x;
      const dy = event.clientY - it.y;
      if (!it.way && Math.max(Math.abs(dx), Math.abs(dy)) > START) {
        it.way = Math.abs(dx) > Math.abs(dy) ? "x" : "y";
        // From here on the release belongs to the drag, so no day is pressed by accident.
        event.currentTarget.setPointerCapture(event.pointerId);
      }
      if (it.way === "x") follow(dx);
    },
    onPointerUp: end,
    onPointerCancel: end,
  };
}
