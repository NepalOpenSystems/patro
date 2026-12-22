import { signal } from "@preact/signals";

const query = matchMedia("(prefers-reduced-motion: reduce)");

/** True when the person has asked their system for less motion: glides become jumps. */
export const reduceMotion = signal(query.matches);
query.addEventListener("change", () => {
  reduceMotion.value = query.matches;
});

export const ease = {
  linear: (k: number) => k,
  outCubic: (k: number) => 1 - (1 - k) ** 3,
  inOutQuad: (k: number) => (k < 0.5 ? 2 * k * k : 1 - (2 - 2 * k) ** 2 / 2),
};

/** Runs `step` from 0 to 1 on the display's frames. Returns a function that stops it where it is. */
export function tween(duration: number, easing: (k: number) => number, step: (k: number) => void): () => void {
  const start = performance.now();
  let frame = requestAnimationFrame(function run(time) {
    const k = Math.min(1, Math.max(0, (time - start) / duration));
    if (k < 1) frame = requestAnimationFrame(run);
    step(k < 1 ? easing(k) : 1);
  });
  return () => cancelAnimationFrame(frame);
}
