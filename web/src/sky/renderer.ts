import type { Skyline } from "../calendar/places.ts";
import { mix } from "../calendar/sky.ts";
import { drawHill, drawSkyline } from "./land.ts";
import { behindColor, litShare, type SkyDay, type SkyFrame, SUN_CLIMB, xAt, yAt } from "./model.ts";
import { FRAGMENT, VERTEX } from "./shader.ts";

const RAD = Math.PI / 180;
const PATH_POINTS = 512;

/** The parts of the picture that move by themselves. */
export interface SkyMotion {
  readonly seconds: number;
  /** The skyline being faded away from, and how far the new one has come in. */
  readonly oldSkyline: Skyline;
  readonly fade: number;
  readonly ghost: number;
  readonly moonScale: readonly [x: number, y: number];
  /** 0 to 1 while the sparks fly, otherwise negative. */
  readonly spark: number;
}

/** Draws the sky with WebGL. Null when the browser has none. */
export function createRenderer(canvas: HTMLCanvasElement) {
  const context = canvas.getContext("webgl2", { alpha: false, antialias: false, depth: false });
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
  const set = (name: string, ...values: number[]) => {
    let at = places.get(name);
    if (at === undefined) {
      at = gl.getUniformLocation(program, name);
      places.set(name, at);
    }
    if (values.length === 1) gl.uniform1fv(at, values);
    else if (values.length === 2) gl.uniform2fv(at, values);
    else if (values.length === 3) gl.uniform3fv(at, values);
    else gl.uniform4fv(at, values);
  };
  const setColor = (name: string, hex: string) => {
    const value = Number.parseInt(hex.slice(1), 16);
    set(name, (value >> 16) / 255, ((value >> 8) & 255) / 255, (value & 255) / 255);
  };

  const texture = (unit: number, name: string, filter: number) => {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.uniform1i(gl.getUniformLocation(program, name), unit);
    return unit;
  };
  const upload = (unit: number, picture: OffscreenCanvas) => {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB8, gl.RGB, gl.UNSIGNED_BYTE, picture);
  };
  const skylines = texture(0, "skyline", gl.LINEAR);
  const oldSkylines = texture(1, "oldSkyline", gl.LINEAR);
  const hills = texture(2, "hills", gl.LINEAR);
  const lengths = texture(3, "lengths", gl.NEAREST);

  let landKey = "";
  let oldKey = "";
  let hillKey = "";
  let pathKey = "";
  let pathDay: SkyDay | null = null;

  function prepareLand(skyline: Skyline, motion: SkyMotion, width: number, scale: number) {
    const size = `${canvas.width} ${width}`;
    if (hillKey !== size) {
      hillKey = size;
      upload(hills, drawHill(canvas.width, width, scale));
    }
    if (landKey !== size + skyline) {
      landKey = size + skyline;
      upload(skylines, drawSkyline(skyline, canvas.width, width, scale));
    }
    if (motion.fade < 1 && oldKey !== size + motion.oldSkyline) {
      oldKey = size + motion.oldSkyline;
      upload(oldSkylines, drawSkyline(motion.oldSkyline, canvas.width, width, scale));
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

  /** `scale` is canvas pixels per design unit. */
  return function render(frame: SkyFrame, motion: SkyMotion, scale: number) {
    const { day, width, moon, night, top, low, land } = frame;
    const { skyline } = day.place;
    prepareLand(skyline, motion, width, scale);
    preparePath(day, width);
    gl.viewport(0, 0, canvas.width, canvas.height);

    set("canvas", canvas.width, canvas.height);
    set("scale", scale);
    set("seconds", motion.seconds);
    setColor("top", top);
    setColor("low", low);
    setColor("land", land);
    setColor("hillColor", mix(land, low, 0.32));
    setColor("behind", behindColor(frame, skyline));
    setColor("oldBehind", behindColor(frame, motion.oldSkyline));
    setColor("shade", mix(low, top, 0.4));
    setColor("dotColor", night > 0.3 ? "#a9b7e6" : mix(top, "#ffffff", 0.12));
    set("stars", frame.stars);
    set("night", night);
    set("isDay", frame.isDay ? 1 : 0);
    set("sun", frame.sunX, frame.sunY);
    const ghost = frame.ghost ?? 0;
    set("ghost", xAt(ghost, width), yAt(day.sun, ghost), frame.ghost === null ? 0 : motion.ghost);

    set("moon", moon.x, moon.y, moon.y < 345 ? moon.o : 0, litShare(moon.e));
    const [face, tilt] = [moon.face * RAD, moon.tilt * RAD];
    set("moonTurn", Math.cos(face), Math.sin(face), Math.cos(tilt), Math.sin(tilt));
    set("moonPhase", Math.cos(Math.min(179.9, Math.max(0.5, moon.e)) * RAD));
    set("moonScale", ...motion.moonScale);
    setColor("moonLit", mix("#fff3cf", "#ffffff", (1 - night) * 0.8));
    setColor("moonSpot", mix("#ebd49c", mix("#ffffff", mix(top, low, 0.45), 0.32), 1 - night));
    set("spark", motion.spark);
    set("fade", motion.fade);

    gl.drawArrays(gl.TRIANGLES, 0, 3);
  };
}

export type Renderer = NonNullable<ReturnType<typeof createRenderer>>;
