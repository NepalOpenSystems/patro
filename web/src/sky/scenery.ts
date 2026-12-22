// The land that four of the themes bring with them, from design/Sky.dc.html. Shapes are paths in design units, made once.

export type SceneryName = "lali" | "phewa" | "saya" | "dhaka";

/** A shape in its own colours, which the shader dims towards the land at night. */
export interface Painted {
  readonly path: string;
  readonly color: string;
  readonly opacity?: number;
}

/**
 * `back` are the far shapes, one for each colour channel, which take the colours of the sky. `front` is painted over the
 * ground. `glow` is light that stays bright at night, with a softer shine around it.
 */
export interface Scenery {
  readonly back: readonly string[];
  readonly front: readonly Painted[];
  readonly glow?: { readonly light: string; readonly shine: string };
}

const LEFT = -400;
const RIGHT = 790;
/** The drawn shapes are 390 wide and repeat, so that a wide window has no bare land. */
const TILES = [-390, 0, 390];

const f = (value: number) => String(Math.round(value * 10) / 10);

const dot = (x: number, y: number, r: number) =>
  `M${f(x - r)} ${f(y)}a${f(r)} ${f(r)} 0 1 0 ${f(2 * r)} 0a${f(r)} ${f(r)} 0 1 0 ${f(-2 * r)} 0z`;

const box = (x: number, y: number, width: number, height: number) =>
  `M${f(x)} ${f(y)}h${f(width)}v${f(height)}h${f(-width)}z`;

/** A line of hills. */
function range(base: number, height: number, width: number, phase: number): string {
  let path = `M${LEFT} 324`;
  for (let x = LEFT; x <= RIGHT; x += 10) {
    const wave = Math.sin(x / width + phase) + 0.5 * Math.sin((x / width) * 2.3 + phase * 3);
    path += `L${x} ${f(base - height * wave)}`;
  }
  return `${path}V324z`;
}

/** The same scattered numbers every time. */
function scattered(): () => number {
  let seed = 17;
  return () => {
    seed = (seed * 16807) % 2147483647;
    return seed / 2147483647;
  };
}

function lali(): Scenery {
  const next = scattered();
  const petals = ["", "", ""];
  let leaves = "";
  const add = (i: number, path: string) => {
    petals[i % 3] += path;
  };
  const flower = (x: number, y: number, r: number, n: number) => {
    for (let i = 0; i < 6; i++) {
      const a = i * 1.047 + n;
      add(n, dot(x + Math.cos(a) * r * 0.62, y + Math.sin(a) * r * 0.62, r * 0.5));
    }
    add(n + 1, dot(x, y, r * 0.42));
  };
  for (const tile of TILES) {
    for (const [edge, way] of [
      [-6, 1],
      [396, -1],
    ] as const) {
      for (let i = 0; i < 9; i++) {
        leaves += dot(tile + edge + way * i * 11, 318 - (9 - i) * 5.2 * (0.8 + next() * 0.3), 17 - i);
      }
      leaves += box(way > 0 ? tile - 10 : tile + 300, 312, 100, 14);
      for (let i = 0; i < 17; i++) {
        const u = next() ** 1.25 * 92;
        flower(tile + edge + way * u, 321 - next() * (60 - u * 0.5), 9.5 - u * 0.045, i);
      }
    }
  }
  for (let i = 0; i < 30; i++) leaves += dot(LEFT + i * 41 + next() * 20, 322, 5 + next() * 5);
  const snow = TILES.map(
    (o) => `M${o - 10} 324V292l30-16 22 10 34-30 26 22 18-8 40 26 44-10 38-20 24 10 30-28 34 24 22-10 48 32V324z`,
  ).join("");
  const [first = "", second = "", third = ""] = petals;
  return {
    back: [snow, range(296, 8, 62, 1), range(308, 7, 48, 2.4)],
    front: [
      { path: leaves, color: "#174a38" },
      { path: first, color: "#e0315f" },
      { path: second, color: "#f2688c" },
      { path: third, color: "#ffa9bc" },
    ],
  };
}

function phewa(): Scenery {
  const next = scattered();
  const at = (points: string, tile: number) =>
    points.replace(/(\d+) (\d+)/g, (_, x: string, y: string) => `${Number(x) + tile} ${y}`);
  const peak =
    "M190 324L224 290L238 296L262 262L271 265L289 231L297 246L306 227L318 250L327 253L352 292L368 288L402 324z";
  const shade = "M306 227L318 250L327 253L352 292L368 288L402 324L338 324L322 297L329 282L311 262z";
  let ripples = "";
  for (let i = 0; i < 46; i++) {
    const [x, y, w] = [LEFT + next() * 1190, 330 + next() * 90, 10 + next() * 34];
    ripples += `M${f(x)} ${f(y)}h${f(w)}a1 1 0 0 1 0 2h${f(-w)}a1 1 0 0 1 0-2z`;
  }
  return {
    back: [range(290, 9, 70, 0.6), TILES.map((o) => at(peak, o)).join(""), range(311, 6, 56, 2)],
    front: [
      { path: TILES.map((o) => at(shade, o)).join(""), color: "#3f7f8c", opacity: 0.38 },
      { path: TILES.map((o) => `M${o + 196} 322l109 58 95-58z`).join(""), color: "#dff3ef", opacity: 0.16 },
      { path: ripples, color: "#ffffff", opacity: 0.2 },
      { path: "M62 320l22 26-2 1.500-22-26z", color: "#5b3418" },
      { path: "M46 333c-1-9 2-15 8-15s8 6 8 15z", color: "#f4f1e6" },
      { path: dot(54, 312, 5), color: "#b9794f" },
      { path: "M46 310c2-8 14-8 16 0z", color: "#c4203a" },
      { path: "M14 331c14 6 58 6 74-1-4 12-14 16-22 16H36c-10 0-18-5-22-15z", color: "#c9702b" },
      { path: "M14 331c14 6 58 6 74-1l-1 4c-16 6-58 6-71 1z", color: "#ffc857" },
    ],
  };
}

function saya(): Scenery {
  const petals = ["", "", ""];
  const add = (i: number, path: string) => {
    petals[i % 3] += path;
  };
  const marigold = (x: number, y: number, r: number, n: number) => {
    for (let ring = 0; ring < 3; ring++) {
      const size = r * (1 - ring * 0.3);
      const count = 11 - ring * 3;
      for (let i = 0; i < count; i++) {
        const a = (i / count) * 6.283 + ring;
        add(ring + n, dot(x + Math.cos(a) * size * 0.72, y + Math.sin(a) * size * 0.72, size * 0.3));
      }
      add(ring + n, dot(x, y, size * 0.72));
    }
  };
  const flowers = [
    [318, 306, 12],
    [343, 292, 15],
    [370, 302, 14],
    [331, 317, 10],
    [356, 316, 11],
    [386, 317, 11],
  ] as const;
  const order = [0, 1, 2, 1, 0, 1];
  let [walls, roofs, beams, windows, leaves, clay, shine, fire] = ["", "", "", "", "", "", "", ""];
  for (const o of TILES) {
    walls += box(o + 14, 288, 62, 36);
    roofs += `M${o + 4} 290l14-20h54l14 20z`;
    beams += box(o + 14, 290, 62, 3);
    for (const x of [22, 41, 60]) windows += box(o + x, 299, 9, 12);
    // Three garlands along the eaves.
    for (let j = 0; j < 3; j++) {
      for (let i = 0; i <= 6; i++) {
        add(i % 2, dot(o + 14 + j * 20.7 + i * 3.45, 293 + Math.sin((i / 6) * Math.PI) * 5, 2.1));
      }
    }
    for (let i = 0; i < 11; i++) leaves += dot(o + 306 + i * 9.5, 320 - Math.sin((i / 10) * 3) * 12, 9);
    flowers.forEach(([x, y, r], i) => {
      marigold(o + x, y, r, order[i] ?? 0);
    });
  }
  for (let x = -386; x < RIGHT; x += 44) {
    const u = ((x % 390) + 390) % 390;
    if (u > 86 && u < 292) continue;
    clay += `M${x - 8} 338h16c-1 6-4 8-8 8s-7-2-8-8z`;
    shine += dot(x, 331, 10);
    fire += `M${x} 324c4 5 4 8 3 10a3.300 3.300 0 0 1-6 0c-1-2-1-5 3-10z`;
  }
  const [orange = "", yellow = "", deep = ""] = petals;
  return {
    back: [range(292, 9, 66, 0.4), range(308, 7, 50, 2)],
    front: [
      { path: walls, color: "#c4532a" },
      { path: roofs, color: "#4a1d12" },
      { path: beams, color: "#7a2e16" },
      { path: leaves, color: "#3e5a24" },
      { path: orange, color: "#f58a07" },
      { path: yellow, color: "#ffc21a" },
      { path: deep, color: "#e2620a" },
      { path: clay, color: "#d9763c" },
    ],
    glow: { light: windows + fire, shine },
  };
}

function dhaka(): Scenery {
  const cell = 6.5;
  const height = (x: number) => {
    const u = ((x % 390) + 390) % 390;
    const hill = (middle: number, width: number, top: number) => top * (1 - Math.abs(u - middle) / width);
    return Math.max(3, hill(38, 74, 10), hill(338, 88, 12), hill(196, 90, 5), hill(428, 74, 10));
  };
  const threads = ["", "", "", "", ""];
  const add = (i: number, path: string) => {
    threads[i] += path;
  };
  let back = "";
  for (let i = -62; i < 122; i++) {
    const x = i * cell;
    const rows = Math.round(height(x));
    const far = Math.round(3 + 3 * Math.sin(x / 47) + 2 * Math.sin(x / 19 + 1)) + 4;
    back += box(x, 322 - far * cell, cell + 0.2, far * cell + 2);
    for (let j = 0; j < rows; j++) {
      // Diamonds inside diamonds, as the cloth has them.
      const ring = Math.abs((((i % 10) + 10) % 10) - 5) + Math.abs((j % 10) - 4);
      const color = j === rows - 1 ? 4 : ([1, 2, 0, 3, 2, 1][ring] ?? 0);
      add(color, box(x, 322 - (j + 1) * cell, cell + 0.2, cell + 0.2));
    }
    add(i % 2 ? 1 : 2, box(x, 324, cell, 3));
  }
  const colors = ["#7a3fb0", "#ffc542", "#e4405a", "#ffffff", "#2a1458"];
  return { back: [back], front: threads.map((path, i) => ({ path, color: colors[i] ?? "" })) };
}

const MAKERS = { lali, phewa, saya, dhaka } satisfies Record<SceneryName, () => Scenery>;
const made = new Map<SceneryName, Scenery>();

export function sceneryOf(name: SceneryName): Scenery {
  let scenery = made.get(name);
  if (!scenery) {
    scenery = MAKERS[name]();
    made.set(name, scenery);
  }
  return scenery;
}
