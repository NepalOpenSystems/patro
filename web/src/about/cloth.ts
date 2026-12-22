// The Dhaka cloth on the open source page: a pattern of 52 cells a row, woven row by row.

export const CELL = 7.5;
export const COLUMNS = 52;
export const ROWS = 26;

/** The thread colours of the pattern on its dark red ground, in order. */
export const PATTERN = ["#f2a81d", "#fbf3e2", "#2a1458"] as const;
export const GROUND = "#8e1230";
/** One colour for each way to help. */
export const THREADS = ["#d3202f", "#f2a81d", "#2f7fd0", "#1e8f6b", "#7a3fb0"] as const;

/** Which of the three pattern threads shows in a cell, or -1 for the ground. */
export function threadAt(x: number, y: number): number {
  const row = y % 20;
  if (row === 0) return x % 2 ? 0 : 1;
  if (row === 1 || row === 19) return -1;
  // Diamonds within diamonds.
  const ring = Math.abs(((x + 1) % 18) - 9) + Math.abs(row - 11);
  if (ring <= 1 || ring === 8) return 0;
  if (ring === 3) return 1;
  if (ring === 5 || ring === 6) return 2;
  return ring > 13 ? (ring % 2 ? 1 : 2) : -1;
}

/** The cells of a row that a test picks, drawn as one path with as few pieces as possible. */
export function rowPath(isIn: (x: number) => boolean): string {
  let path = "";
  for (let x = 0; x < COLUMNS; x++) {
    if (!isIn(x)) continue;
    const start = x;
    while (x < COLUMNS && isIn(x)) x++;
    path += `M${start * CELL} 0h${(x - start) * CELL}v${CELL}h${(start - x) * CELL}z`;
  }
  return path;
}
