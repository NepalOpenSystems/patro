import type { RefObject } from "preact";
import { useEffect, useState } from "preact/hooks";
import { DESIGN_WIDTH } from "../sky/model.ts";

/** How much larger a box is than the 390 wide design it holds. */
export function useScale(box: RefObject<HTMLElement | null>): number {
  const [scale, setScale] = useState(1);
  useEffect(() => {
    if (!box.current) return;
    const observer = new ResizeObserver(([entry]) =>
      setScale((entry?.contentRect.width ?? DESIGN_WIDTH) / DESIGN_WIDTH),
    );
    observer.observe(box.current);
    return () => observer.disconnect();
  }, [box]);
  return scale;
}
