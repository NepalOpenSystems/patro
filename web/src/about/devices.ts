// The six screens on the devices page, in the units of its 390 wide stage.

type Spot = readonly [x: number, y: number, scale: number];

export type Stage = "ready" | "tested" | "later";

export interface Device {
  readonly id: string;
  readonly name: string;
  readonly nameNe?: string;
  /** Whether people can use it already, whether it is built and on trial, or only drawn. */
  readonly stage: Stage;
  readonly width: number;
  readonly height: number;
  readonly radius: number;
  /** Where it stands among the others, and where on its own. */
  readonly among: Spot;
  readonly alone: Spot;
  readonly icon: string;
}

const PHONE = { width: 132, height: 264, alone: [129, 124, 1] } as const;
const WIDE = { width: 280, height: 176, radius: 5, alone: [55, 146, 1] } as const;

export const DEVICES: readonly Device[] = [
  {
    ...PHONE,
    id: "iphone",
    name: "iPhone",
    stage: "later",
    radius: 23,
    among: [44, 267, 0.42],
    icon: "M10 3.5h8a3.5 3.5 0 0 1 3.5 3.5v14a3.5 3.5 0 0 1-3.5 3.5h-8A3.5 3.5 0 0 1 6.5 21V7A3.5 3.5 0 0 1 10 3.5zM12 7.5h4",
  },
  {
    ...PHONE,
    id: "android",
    name: "Android",
    stage: "tested",
    radius: 15,
    among: [291, 267, 0.42],
    icon: "M9 3.5h10A2.5 2.5 0 0 1 21.5 6v16a2.5 2.5 0 0 1-2.5 2.5H9A2.5 2.5 0 0 1 6.5 22V6A2.5 2.5 0 0 1 9 3.5zM14 7.3v.1M11.5 21h5",
  },
  {
    ...WIDE,
    id: "mac",
    name: "Mac",
    stage: "tested",
    among: [119, 278, 0.54],
    icon: "M7 6.5h14A1.5 1.5 0 0 1 22.5 8v10h-17V8A1.5 1.5 0 0 1 7 6.5zM2.5 21.5h23",
  },
  {
    ...WIDE,
    id: "web",
    name: "Web",
    nameNe: "वेब",
    stage: "ready",
    among: [142.5, 160, 0.375],
    icon: "M6.5 5h15A2.5 2.5 0 0 1 24 7.5v13a2.5 2.5 0 0 1-2.5 2.5h-15A2.5 2.5 0 0 1 4 20.5v-13A2.5 2.5 0 0 1 6.5 5zM4 10.5h20M7.5 7.8v.1M10.5 7.8v.1",
  },
  {
    ...WIDE,
    id: "windows",
    name: "Windows",
    stage: "later",
    among: [20, 160, 0.375],
    icon: "M5.5 5h17A1.5 1.5 0 0 1 24 6.5v11a1.5 1.5 0 0 1-1.5 1.5h-17A1.5 1.5 0 0 1 4 17.5v-11A1.5 1.5 0 0 1 5.5 5zM14 19v4.5M9.5 23.5h9",
  },
  {
    ...WIDE,
    id: "linux",
    name: "Linux",
    stage: "later",
    among: [265, 160, 0.375],
    icon: "M6.5 5h15A2.5 2.5 0 0 1 24 7.5v13a2.5 2.5 0 0 1-2.5 2.5h-15A2.5 2.5 0 0 1 4 20.5v-13A2.5 2.5 0 0 1 6.5 5zM8.5 10.5l3.5 3.5-3.5 3.5M14.5 17.5H19",
  },
];

/** Where a screen stands. While one is on its own, the others wait beside the stage. */
export function spotOf(device: Device, chosen: Device | null): Spot {
  if (!chosen) return device.among;
  if (device === chosen) return device.alone;
  const [, y, scale] = device.among;
  const isBefore = DEVICES.indexOf(device) < DEVICES.indexOf(chosen);
  return [isBefore ? -40 - device.width * scale : 430, y, scale];
}

/** The outline of all screens, through which the one sky is seen. Its commands never change, so that it can move. */
export function screensPath(chosen: Device | null): string {
  const screens = DEVICES.map((device) => {
    const [x, y, scale] = spotOf(device, chosen);
    const [w, h, r] = [device.width * scale, device.height * scale, device.radius * scale];
    const corner = (dx: number, dy: number) => `a${r} ${r} 0 0 1 ${dx} ${dy}`;
    return (
      `M${x + r} ${y}h${w - 2 * r}${corner(r, r)}v${h - 2 * r}${corner(-r, r)}` +
      `h${2 * r - w}${corner(-r, -r)}v${2 * r - h}${corner(r, -r)}z`
    );
  });
  return `path("${screens.join("")}")`;
}
