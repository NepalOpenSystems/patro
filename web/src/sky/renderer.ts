import { mix } from "../calendar/sky.ts";
import {
  drawBack,
  drawFront,
  drawHill,
  FRONT_HEIGHT,
  FRONT_TOP,
  isScenery,
  LAND_HEIGHT,
  LAND_TOP,
  middleOf,
} from "./land.ts";
import { BOTTOM, litShare, type SkyDay, type SkyFrame, type SkyLook, SUN_CLIMB, type View, xAt, yAt } from "./model.ts";
import { FRAGMENT, VERTEX } from "./shader.ts";

const RAD = Math.PI / 180;
const PATH_POINTS = 512;

/** The parts of the picture that move by themselves. */
export interface SkyMotion {
  readonly seconds: number;
  /** The look being faded away from, and how far the new one has come in. */
  readonly oldLook: SkyLook;
  readonly fade: number;
  readonly ghost: number;
  readonly moonScale: readonly [x: number, y: number];
  /** 0 to 1 while the sparks fly, otherwise negative. */
  readonly spark: number;
}

export const STILL: Omit<SkyMotion, "oldLook"> = { seconds: 0, fade: 1, ghost: 0, moonScale: [1, 1], spark: -1 };

export interface RenderOptions {
  /** Canvas pixels per design unit. */
  readonly scale: number;
  /** The unit at the left edge, and at the bottom one. The whole sky has 0 and 430. */
  readonly left?: number;
  readonly bottom?: number;
  /** False leaves out the sun and its path. */
  readonly path?: boolean;
  readonly moon?: boolean;
}

/** Where a theme's picture comes from. Undefined while it is on its way. */
export type PictureSource = (id: string) => OffscreenCanvas | undefined;

/** A colour with how strongly it covers. */
type Coat = readonly [color: string, opacity: number];

/** The colours of the three masks that land.ts draws, back to front. */
function coats(frame: SkyFrame, look: SkyLook): readonly Coat[] {
  const { top, low, land, night } = frame;
  const far = mix(land, low, 0.55);
  const near = mix(land, low, 0.28);
  const snow = mix(low, night > 0.5 ? "#8c97c4" : "#ffffff", 0.55);
  switch (look.land) {
    case "lali":
      return [
        [snow, 1],
        [mix(far, "#5e9a7a", 0.3), 1],
        [mix(near, "#2f7a5a", 0.4), 1],
      ];
    case "phewa":
      return [
        [far, 1],
        [snow, 1],
        [near, 1],
      ];
    case "saya":
      return [
        [far, 1],
        [near, 1],
        ["#ffd96e", 1],
      ];
    case "dhaka":
      return [[mix(land, low, 0.5), 0.75]];
    case "kathmandu": {
      const moonlit = mix("#5f70a6", "#a9b8e4", frame.moonSeen ? litShare(frame.moon.e) : 0);
      return [
        [mix(low, night > 0.5 ? moonlit : "#ffffff", 0.6), 1],
        [mix(low, top, 0.4), 0.7],
        [land, 1],
      ];
    }
    default:
      return [
        [mix(low, top, 0.3), 1],
        [land, 0],
        [land, 1],
      ];
  }
}

// Keep in step with the shader.
const FRONT = { none: 0, painted: 1, picture: 2 };
const LATE = { behind: 0, onGround: 1, last: 2 };

/** Draws the sky with WebGL. Null when the browser has none. */
export function createRenderer(canvas: HTMLCanvasElement | OffscreenCanvas, pictureOf: PictureSource) {
  const context = canvas.getContext("webgl2", {
    alpha: false,
    antialias: false,
    depth: false,
  }) as WebGL2RenderingContext | null;
  const program = context?.createProgram();
  if (!context || !program) return null;
  const gl = context;
  for (const [type, source] of [
    [gl.VERTEX_SHADER, VERTEX],
    [gl.FRAGMENT_SHADER, FRAGMENT],
  ] as const) {
    const shader = gl.createShader(type);
    if (!shader) return null;
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
    if (!gl.isContextLost()) console.error("The sky did not start:", gl.getProgramInfoLog(program));
    return null;
  }
  gl.useProgram(program);

  const places = new Map<string, WebGLUniformLocation | null>();
  const locate = (name: string) => {
    let at = places.get(name);
    if (at === undefined) {
      at = gl.getUniformLocation(program, name);
      places.set(name, at);
    }
    return at;
  };
  const set = (name: string, ...values: number[]) => {
    const at = locate(name);
    if (values.length === 1) gl.uniform1fv(at, values);
    else if (values.length === 2) gl.uniform2fv(at, values);
    else if (values.length === 3) gl.uniform3fv(at, values);
    else gl.uniform4fv(at, values);
  };
  const setColor = (name: string, hex: string, ...more: number[]) => {
    const value = Number.parseInt(hex.slice(1), 16);
    set(name, (value >> 16) / 255, ((value >> 8) & 255) / 255, (value & 255) / 255, ...more);
  };

  let units = 0;
  const texture = (filter: number) => {
    const unit = units++;
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(4));
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return unit;
  };
  gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
  const upload = (unit: number, picture: OffscreenCanvas, mipmaps = false) => {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, gl.RGBA, gl.UNSIGNED_BYTE, picture);
    if (mipmaps) gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, mipmaps ? gl.LINEAR_MIPMAP_LINEAR : gl.LINEAR);
  };
  const hills = texture(gl.LINEAR);
  const lengths = texture(gl.NEAREST);
  gl.uniform1i(locate("hills"), hills);
  gl.uniform1i(locate("lengths"), lengths);

  /** The land and the picture of two looks, so that one can fade into the other. */
  const newSlot = () => ({
    back: texture(gl.LINEAR),
    front: texture(gl.LINEAR),
    look: "",
    drawn: "",
    painted: null as unknown,
    picture: undefined as OffscreenCanvas | undefined,
  });
  type Slot = ReturnType<typeof newSlot>;
  const slots: readonly [Slot, Slot] = [newSlot(), newSlot()];

  let hillKey = "";
  let pathKey = "";
  let pathDay: SkyDay | null = null;

  function slotFor(look: SkyLook, other: SkyLook | null): Slot {
    const [a, b] = slots;
    if (a.look === look.key) return a;
    if (b.look === look.key) return b;
    const free = other && a.look === other.key ? b : a;
    free.look = look.key;
    return free;
  }

  function prepareLook(slot: Slot, look: SkyLook, view: View, size: string) {
    const drawn = `${size} ${look.land}`;
    if (slot.drawn !== drawn) {
      slot.drawn = drawn;
      upload(slot.back, drawBack(look.land, view));
      if (isScenery(look.land)) upload(slot.front, drawFront(look.land, view));
      slot.painted = null;
    }
    slot.picture = look.art ? pictureOf(look.art.picture) : undefined;
    if (slot.picture && slot.painted !== slot.picture) {
      slot.painted = slot.picture;
      upload(slot.front, slot.picture, true);
    }
  }

  /** Tells the shader how to put a look together. */
  function setLook(name: string, slot: Slot, look: SkyLook, frame: SkyFrame, view: View) {
    gl.uniform1i(locate(`${name}Back`), slot.back);
    gl.uniform1i(locate(`${name}Front`), slot.front);
    const colors = coats(frame, look);
    for (let i = 0; i < 3; i++) setColor(`${name}.coat${i}`, ...(colors[i] ?? (["#000000", 0] as const)));
    const scenery = isScenery(look.land);
    const { art } = look;
    const late = look.land === "saya" ? LATE.last : scenery ? LATE.behind : LATE.onGround;
    if (art && slot.picture) {
      const height = (art.width * slot.picture.height) / slot.picture.width;
      const x = art.x - art.width / 2 + middleOf(frame.width);
      set(`${name}.box`, x, art.y - height / 2, art.width, height);
      set(`${name}.how`, FRONT.picture, scenery ? 0 : 1, late, art.front ? 0 : 1);
      // Photos melt into the sky at the top, and at their sides when they do not reach the edges.
      set(`${name}.soft`, art.soft ? 1 : 0, art.soft && art.width < frame.width - 2 ? 1 : 0);
    } else {
      set(`${name}.box`, view.left, FRONT_TOP, view.pixels / view.scale, FRONT_HEIGHT);
      set(`${name}.how`, scenery ? FRONT.painted : FRONT.none, scenery ? 0 : 1, late, 0);
      set(`${name}.soft`, 0, 0);
    }
  }

  /** The dots on the sun's path are evenly spaced along it, so the shader needs its length up to every point. */
  function preparePath(day: SkyDay, width: number) {
    if (pathDay === day && pathKey === String(width)) return;
    pathDay = day;
    pathKey = String(width);
    const { sun } = day;
    const table = new Float32Array(PATH_POINTS);
    const step = (sun.set - sun.rise) / (PATH_POINTS - 1);
    const dx = xAt(step, width);
    let y = yAt(sun, sun.rise);
    for (let i = 1; i < PATH_POINTS; i++) {
      const next = yAt(sun, sun.rise + i * step);
      table[i] = (table[i - 1] ?? 0) + Math.hypot(dx, next - y);
      y = next;
    }
    gl.activeTexture(gl.TEXTURE0 + lengths);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.R32F, PATH_POINTS, 1, 0, gl.RED, gl.FLOAT, table);

    set("sunDay", xAt(sun.noon, width), xAt(sun.rise, width), xAt(sun.set, width), (2 * Math.PI) / width);
    const [a, b] = [sun.latitude * RAD, sun.declination * RAD];
    set("wave", SUN_CLIMB * Math.sin(a) * Math.sin(b), SUN_CLIMB * Math.cos(a) * Math.cos(b));
  }

  return function render(frame: SkyFrame, motion: SkyMotion, options: RenderOptions) {
    const { day, look, width, moon, night, top, low, land } = frame;
    const { scale, left = 0, bottom = BOTTOM, path = true, moon: showMoon = true } = options;
    const view: View = { pixels: canvas.width, scale, left, width };
    const size = `${canvas.width} ${scale} ${left} ${width}`;
    if (hillKey !== size) {
      hillKey = size;
      upload(hills, drawHill(view));
    }
    const fading = motion.fade < 1 && motion.oldLook.key !== look.key ? motion.oldLook : null;
    const slot = slotFor(look, fading);
    prepareLook(slot, look, view, size);
    setLook("scene", slot, look, frame, view);
    if (fading) {
      const oldSlot = slotFor(fading, look);
      prepareLook(oldSlot, fading, view, size);
      setLook("old", oldSlot, fading, frame, view);
    }
    if (path) preparePath(day, width);
    gl.viewport(0, 0, canvas.width, canvas.height);

    set("canvas", canvas.width, canvas.height);
    set("scale", scale);
    set("origin", left, bottom - canvas.height / scale);
    set("landArea", LAND_TOP, LAND_HEIGHT);
    set("seconds", motion.seconds);
    setColor("top", top);
    setColor("low", low);
    setColor("land", land);
    setColor("hillColor", mix(land, low, 0.32));
    setColor("dotColor", night > 0.3 ? "#a9b7e6" : mix(top, "#ffffff", 0.12));
    set("stars", frame.stars);
    set("night", night);
    set("showPath", path ? 1 : 0);
    set("isDay", frame.isDay ? 1 : 0);
    set("sun", frame.sunX, frame.sunY);
    const ghost = frame.ghost ?? 0;
    set("ghost", xAt(ghost, width), yAt(day.sun, ghost), frame.ghost === null ? 0 : motion.ghost);

    set("moon", moon.x, moon.y, showMoon && moon.y < 345 ? moon.o : 0, litShare(moon.e));
    const [face, tilt] = [moon.face * RAD, moon.tilt * RAD];
    set("moonTurn", Math.cos(face), Math.sin(face), Math.cos(tilt), Math.sin(tilt));
    set("moonPhase", Math.cos(Math.min(179.9, Math.max(0.5, moon.e)) * RAD));
    set("moonScale", ...motion.moonScale);
    setColor("moonLit", mix("#fff3cf", "#ffffff", (1 - night) * 0.8));
    setColor("moonSpot", mix("#ebd49c", mix("#ffffff", mix(top, low, 0.45), 0.32), 1 - night));
    set("spark", motion.spark);
    set("fade", fading ? motion.fade : 1);

    gl.drawArrays(gl.TRIANGLES, 0, 3);
  };
}

export type Renderer = NonNullable<ReturnType<typeof createRenderer>>;
