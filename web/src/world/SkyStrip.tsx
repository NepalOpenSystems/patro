import { effect, type ReadonlySignal, useComputed } from "@preact/signals";
import type { ComponentChildren } from "preact";
import { useId, useLayoutEffect, useMemo, useRef } from "preact/hooks";
import { clockParts } from "../calendar/names.ts";
import { type LocalMoment, local, type Place } from "../calendar/places.ts";
import { mix } from "../calendar/sky.ts";
import { isNepali, now, shift } from "../state.ts";
import { CLOUD, FAR_HILLS, HILLS, HIMALAYA, MARKS, RAYS, SMALL_CLOUD } from "./scenery.ts";
import { ghost, HEIGHT, MIDDLE, type SkyDay, skyDays, tileX, WIDTH } from "./skyDay.ts";

const BOX = `0 0 ${WIDTH} ${HEIGHT}`;
/** The sliding layers are two days wide, with half a day to spare on each side of the strip. */
const WIDE_BOX = `${-MIDDLE} 0 ${2 * WIDTH} ${HEIGHT}`;
const COPIES = [-WIDTH, 0, WIDTH];

/**
 * A small drawing of its own around a point of a layer, so that its loop moves on the compositor instead of
 * painting the sky again. `span` is the layer's width and `left` where it starts, in strip units.
 */
function Sprite({
  x,
  y,
  w,
  h,
  span = 2 * WIDTH,
  left = -MIDDLE,
  name,
  children,
}: {
  x: number;
  y: number;
  w: number;
  h: number;
  span?: number;
  left?: number;
  name: string;
  children: ComponentChildren;
}) {
  const style = {
    left: `${((x - w / 2 - left) / span) * 100}%`,
    top: `${((y - h / 2) / HEIGHT) * 100}%`,
    width: `${(w / span) * 100}%`,
    height: `${(h / HEIGHT) * 100}%`,
  };
  return (
    <svg aria-hidden="true" class={name} style={style} viewBox={`${-w / 2} ${-h / 2} ${w} ${h}`}>
      {children}
    </svg>
  );
}

/** The points of a sliding layer where a thing of one day shows. */
const copies = (x: number) => COPIES.map((by) => x + by).filter((at) => at > -MIDDLE - 20 && at < WIDTH + MIDDLE + 20);

/** Stars, sunrise and sunset, the sun's path and clouds. */
function DayArt({ day }: { day: SkyDay }) {
  const warm = useId();
  const [rise, set] = [tileX(day.rise), tileX(day.set)];
  return (
    <>
      {day.stars.map((stars, group) => (
        <svg aria-hidden="true" key={group} class={`stars stars-${group}`} viewBox={WIDE_BOX}>
          {COPIES.map((by) => (
            <path key={by} d={stars} transform={`translate(${by})`} />
          ))}
        </svg>
      ))}
      <svg aria-hidden="true" class="full" viewBox={WIDE_BOX}>
        <radialGradient id={warm}>
          <stop offset="0" stop-color="#FFC27A" stop-opacity="0.75" />
          <stop offset="1" stop-color="#FFC27A" stop-opacity="0" />
        </radialGradient>
        {COPIES.map((by) => (
          <g key={by} transform={`translate(${by})`}>
            <ellipse cx={rise} cy="41" rx="34" ry="24" fill={`url(#${warm})`} />
            <ellipse cx={set} cy="41" rx="34" ry="24" fill={`url(#${warm})`} />
            <path class="arc" d={day.arc} />
            <circle cx={rise} cy="41" r="6.5" fill="#FFD25E" />
            <circle cx={set} cy="41" r="6.5" fill="#FFB05C" />
          </g>
        ))}
      </svg>
      {copies(tileX(day.noon - 150)).map((x) => (
        <Sprite key={x} name="cloud" x={x} y={24} w={30} h={20}>
          <path d={CLOUD} fill="#fff" fill-opacity="0.7" />
        </Sprite>
      ))}
      {copies(tileX(day.noon + 130)).map((x) => (
        <Sprite key={x} name="cloud cloud-small" x={x} y={17} w={24} h={16}>
          <path d={SMALL_CLOUD} fill="#fff" fill-opacity="0.5" />
        </Sprite>
      ))}
      {copies(rise).map((x) => (
        <Sprite key={x} name="arrow arrow-rise" x={x} y={27.75} w={10} h={12}>
          <path d="M-3.5 1.75 0-1.75l3.5 3.5" />
        </Sprite>
      ))}
      {copies(set).map((x) => (
        <Sprite key={x} name="arrow arrow-set" x={x} y={27.75} w={10} h={12}>
          <path d="M-3.5-1.75 0 1.75l3.5-3.5" />
        </Sprite>
      ))}
    </>
  );
}

function MoonArt({ moon }: { moon: NonNullable<SkyDay["moon"]> }) {
  const clip = useId();
  return (
    <>
      <svg aria-hidden="true" width="0" height="0">
        <clipPath id={clip}>
          <path d={moon.shape} transform={`rotate(${moon.face.toFixed(1)})`} />
        </clipPath>
      </svg>
      {copies(moon.x).map((x) => (
        <Sprite key={x} name="moon" x={x} y={moon.y} w={28} h={28}>
          <circle r="13" fill="#FFF1C9" fill-opacity={moon.halo} />
          <g clip-path={`url(#${clip})`}>
            <circle r="8" fill="#FFF1C9" />
            <g fill="#E6CF96">
              <circle cx="-2.2" cy="-2.4" r="1.7" />
              <circle cx="2.4" cy="1" r="1.9" />
              <circle cx="-1.8" cy="3.2" r="1.2" />
            </g>
          </g>
        </Sprite>
      ))}
    </>
  );
}

/** The sun at the middle line, drawn at the strip's top edge: its layer carries it up and down. */
function Sun() {
  const at = { x: MIDDLE, y: 0, span: WIDTH, left: 0 };
  return (
    <>
      <Sprite {...at} name="puff" w={28} h={28}>
        <circle r="14" fill="#FFE08A" fill-opacity="0.35" />
      </Sprite>
      <Sprite {...at} name="rays" w={30} h={30}>
        <path d={RAYS} />
      </Sprite>
      <Sprite {...at} name="disc" w={20} h={20}>
        <circle r="8" fill="#FFCB3D" stroke="#FFF3C9" stroke-width="1.5" />
      </Sprite>
      <Sprite {...at} name="set-sun" w={14} h={14}>
        <circle r="4.5" fill="currentColor" stroke="#FFD25E" stroke-width="2" />
      </Sprite>
    </>
  );
}

/** The far mountains or hills stay behind the moon; the near land and the landmarks stand in front of it. */
function Land({ place }: { place: Place }) {
  const marks = MARKS[place.skyline];
  return (
    <svg aria-hidden="true" class="land" viewBox={BOX}>
      <path d={HILLS} fill-opacity="0.55" />
      <svg aria-hidden="true" x="8" y="13" width="42" height="32.8" viewBox="0 244 100 78">
        <path d={marks} />
      </svg>
      <svg aria-hidden="true" x="268" y="13" width="67.2" height="32.8" viewBox="234 244 160 78">
        <path d={marks} />
      </svg>
      <rect y="45" width={WIDTH} height={HEIGHT - 45} />
    </svg>
  );
}

/**
 * The sky over one place, with the shown instant on the middle line. It is drawn once a day; a drag only moves layers,
 * from an effect, so nothing renders again.
 */
export function SkyStrip({ place, moment }: { place: Place; moment: ReadonlySignal<LocalMoment> }) {
  const days = useMemo(() => skyDays(place), [place]);
  const serial = useComputed(() => moment.value.serial);
  const art = useComputed(() => days(serial.value));
  const day = art.value;

  const root = useRef<HTMLDivElement>(null);
  const sky = useRef<HTMLDivElement>(null);
  const moons = useRef<HTMLDivElement>(null);
  const far = useRef<SVGSVGElement>(null);
  const near = useRef<HTMLDivElement>(null);
  const past = useRef<HTMLDivElement>(null);
  const pastSun = useRef<HTMLDivElement>(null);
  const sun = useRef<HTMLDivElement>(null);

  const realNow = useComputed(() => local(place, now.value).minute);
  const nowText = useComputed(() => {
    const { time, after } = clockParts(realNow.value, isNepali.value ? "ne" : "en");
    return isNepali.value ? `अहिले ${time}` : `Now ${time} ${after}`;
  });

  useLayoutEffect(
    () =>
      effect(() => {
        const { minute } = moment.value;
        const today = art.value;
        const slide = `translateX(${((MIDDLE - tileX(minute)) / (2 * WIDTH)) * 100}%)`;
        const light = today.light(minute);
        const mark = ghost(shift.value);
        if (!root.current || !sky.current || !moons.current || !near.current || !past.current) return;
        if (!pastSun.current || !sun.current || !far.current) return;
        sky.current.style.transform = slide;
        moons.current.style.transform = slide;
        // The set sun is filled with the land it has gone behind.
        near.current.style.color = sun.current.style.color = mix("#16234F", "#1F5080", light);
        far.current.style.opacity = String(place.skyline === "kathmandu" ? 0.28 + 0.42 * light : 0.16);
        sun.current.style.transform = `translateY(${(today.height(minute) / HEIGHT) * 100}%)`;
        root.current.toggleAttribute("data-up", minute >= today.rise && minute <= today.set);
        root.current.toggleAttribute("data-slid", Math.abs(shift.value) >= 10);
        past.current.style.transform = `translateX(${(mark.x / WIDTH) * 100}%)`;
        past.current.style.setProperty("--x", `${(mark.x / WIDTH) * 100}cqw`);
        past.current.toggleAttribute("data-before", mark.before);
        pastSun.current.style.transform = `translateY(${(Math.min(45, today.height(realNow.value)) / HEIGHT) * 100}%)`;
      }),
    [place, moment, art, realNow],
  );

  return (
    <div ref={root} class="strip-art" aria-hidden="true">
      <div ref={sky} class="layer slide sky" style={{ "--day": `linear-gradient(90deg,${day.gradient})` }}>
        <DayArt day={day} />
      </div>
      <svg aria-hidden="true" ref={far} class="layer" viewBox={BOX}>
        <path d={place.skyline === "kathmandu" ? HIMALAYA : FAR_HILLS} fill="#fff" />
      </svg>
      <div ref={moons} class="layer slide">
        {day.moon && <MoonArt moon={day.moon} />}
      </div>
      <div ref={near} class="layer">
        <Land place={place} />
      </div>
      <div ref={past} class="layer ghost">
        <svg aria-hidden="true" class="layer" viewBox={BOX}>
          <path d="M0 2V44" />
        </svg>
        <div ref={pastSun} class="layer">
          <span class="ghost-sun" />
        </div>
        <span class="ghost-text">{nowText}</span>
      </div>
      <span class="middle" />
      <div ref={sun} class="layer sun">
        <Sun />
      </div>
    </div>
  );
}
