import { computed, effect, signal } from "@preact/signals";
import { useEffect, useRef } from "preact/hooks";
import { tithiAt } from "../calendar/astronomy.ts";
import { clock, number, tithiName } from "../calendar/names.ts";
import { KATHMANDU, local } from "../calendar/places.ts";
import { settings } from "../settings.ts";
import {
  covered,
  day,
  dragShift,
  glideShift,
  instant,
  isCalendar,
  isLive,
  language,
  minute,
  now,
  place,
  screen,
  selected,
  shift,
  text,
  theme,
} from "../state.ts";
import { pictureCount, pictureOf } from "../theme/pictures.ts";
import { layout, wide } from "../ui/layout.ts";
import { reduceMotion } from "../ui/motion.ts";
import { BOTTOM, HORIZON, pillAt, type SkyFrame, xAt, yAt } from "./model.ts";
import { createMotion } from "./motion.ts";
import { createRenderer } from "./renderer.ts";
import "./Sky.css";

const LAST_MINUTE = 1439;
/** Twinkling and breathing take seconds, so half the frames look the same and cost half the battery. */
const AMBIENT_FRAME = 30;
/** Finer than this no eye can tell, and a phone's battery can. */
const MAX_DENSITY = 2;

// What the last painted frame says in words. The text changes only when these do.
const sunTime = signal("");
const ghostTime = signal("");
const riseTime = signal("");
const setTime = signal("");
const moonPercent = signal(0);
const moonUp = signal(false);
/** Counts the presses on the moon, so that its note plays again each time. */
const pokes = signal(0);

const moonNote = computed(() => {
  const lang = language.value;
  let name = text("चन्द्रमा", "Moon");
  if (settings.value.showTithi) {
    const at = local(KATHMANDU, instant.value);
    name = tithiName((isLive.value ? tithiAt(at.serial, at.minute) : day.value.tithi).index, lang);
  }
  return `${name}, ${text(`${number(moonPercent.value, "ne")}% उज्यालो`, `${moonPercent.value}% lit`)}`;
});

const shownMinute = computed(() => Math.min(LAST_MINUTE, Math.round(minute.value)));
const shownTime = computed(() => clock(shownMinute.value, language.value));
const showsTime = computed(() => wide.value || screen.value === "today");

/** The shift at which the clock in the place reads a minute of the shown day. */
const shiftFor = (to: number) => shift.value + Math.min(LAST_MINUTE, Math.max(0, to)) - minute.value;

/** Sideways drags move the time with the pointer: the full width is a whole day. A mouse can also just press a place. */
function Scrubber() {
  const drag = useRef<{ x: number; y: number; from: number; moved: boolean } | null>(null);
  return (
    <div class="scrub-area">
      <input
        type="range"
        class="hidden-label"
        min={0}
        max={LAST_MINUTE}
        step={5}
        value={shownMinute}
        aria-label={text("दिनको समय सार्नुहोस्", "Move through the day")}
        aria-valuetext={shownTime}
        onInput={(event) => dragShift(shiftFor(event.currentTarget.valueAsNumber))}
      />
      <div
        class="scrub"
        onPointerDown={(event) => {
          if (event.button !== 0 || !event.isPrimary) return;
          drag.current = { x: event.clientX, y: event.clientY, from: minute.value, moved: false };
          event.currentTarget.setPointerCapture(event.pointerId);
        }}
        onPointerMove={(event) => {
          const it = drag.current;
          if (!it) return;
          const dx = event.clientX - it.x;
          if (!it.moved && Math.abs(dx) < 6) return;
          it.moved = true;
          dragShift(shiftFor(it.from + (dx / event.currentTarget.clientWidth) * 1440));
        }}
        onPointerUp={(event) => {
          if (drag.current && !drag.current.moved && event.pointerType === "mouse") {
            glideShift(shiftFor((event.offsetX / event.currentTarget.clientWidth) * 1440));
          }
          drag.current = null;
        }}
        onPointerCancel={() => {
          drag.current = null;
        }}
      />
    </div>
  );
}

/** The sky over the calendar, after design/Sky.dc.html. The picture is one WebGL canvas and the words lie on it. */
export function Sky() {
  const root = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const [rise, set, pill, ghost, moon, note] = [
    useRef<HTMLDivElement>(null),
    useRef<HTMLDivElement>(null),
    useRef<HTMLDivElement>(null),
    useRef<HTMLDivElement>(null),
    useRef<HTMLButtonElement>(null),
    useRef<HTMLDivElement>(null),
  ];
  const motion = useRef(createMotion());

  useEffect(() => {
    const [box, picture] = [root.current, canvas.current];
    if (!box || !picture) return;
    let render = createRenderer(picture, pictureOf);
    const measure = () => ({ width: box.clientWidth, height: box.clientHeight, canvas: picture.clientWidth });
    let size = measure();
    let wanted = true;
    let request = 0;
    let last = 0;

    const move = (element: HTMLElement | null, x: number, y: number) => {
      if (element) element.style.transform = `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px)`;
    };

    /** Puts the words where the frame has their things. */
    function placeWords(frame: SkyFrame, unit: number) {
      const lang = language.value;
      const { sun } = frame.day;
      const y = (at: number) => size.height - (BOTTOM - at) * unit;
      riseTime.value = clock(sun.rise, lang);
      setTime.value = clock(sun.set, lang);
      sunTime.value = clock(frame.minute, lang);
      moonPercent.value = frame.percent;
      moonUp.value = frame.goal.y < 262 && frame.goal.o > 0.3;
      move(rise.current, (xAt(sun.rise, frame.width) + 6) * unit, y(HORIZON + 18));
      move(set.current, (xAt(sun.set, frame.width) - 6) * unit, y(HORIZON + 18));

      const datesEnd = BOTTOM - size.height / unit + 172;
      const at = pillAt(frame, datesEnd, lang === "ne");
      move(pill.current, at.x * unit, y(at.y));
      ghostTime.value = frame.ghost === null ? "" : `${text("अहिले", "Now")} ${clock(frame.ghost, lang)}`;
      if (frame.ghost !== null) {
        const [gx, gy] = [xAt(frame.ghost, frame.width), yAt(sun, frame.ghost)];
        const under = Math.abs(gx - frame.sunX) < 100 || gy - 30 < datesEnd;
        const x = Math.min(frame.width - 56, Math.max(56, gx));
        move(ghost.current, x * unit, y(gy + (under ? 22 : -22)));
      }
      move(moon.current, frame.goal.x * unit, y(frame.goal.y));
      move(note.current, Math.min(frame.width - 90, Math.max(90, frame.goal.x)) * unit, y(frame.goal.y) + 30);
    }

    function paint(time: number) {
      request = requestAnimationFrame(paint);
      if (!wanted && time - last < AMBIENT_FRAME) return;
      wanted = false;
      last = time;
      const { unit } = layout.peek();
      const density = Math.min(MAX_DENSITY, devicePixelRatio);
      const [w, h] = [Math.round(size.canvas * density), Math.round(size.height * density)];
      if (picture && (picture.width !== w || picture.height !== h)) {
        picture.width = w;
        picture.height = h;
      }
      const still = reduceMotion.peek();
      const {
        frame,
        motion: moving,
        busy,
      } = motion.current.frame(
        {
          theme: theme.peek(),
          place: place.peek(),
          serial: selected.peek(),
          minute: minute.peek(),
          now: isLive.peek() ? local(place.peek(), now.peek()).minute : null,
          width: size.width / unit,
        },
        time,
        still,
      );
      if (render) render(frame, moving, { scale: unit * density });
      else if (box) box.style.background = `linear-gradient(${frame.top} 30%, ${frame.low} 75%, ${frame.land} 75%)`;
      placeWords(frame, unit);

      if (busy) wanted = true;
      else if (still || !isWatched.peek() || !(frame.isDay || frame.stars > 0.01)) stop();
    }

    function stop() {
      cancelAnimationFrame(request);
      request = 0;
    }
    function ask() {
      wanted = true;
      if (!request) request = requestAnimationFrame(paint);
    }

    const stopEffect = effect(() => {
      // Anything the picture shows, and what lets it rest.
      [theme, pictureCount, place, selected, minute, now, language, layout, reduceMotion, isWatched, pokes].map(
        (it) => it.value,
      );
      ask();
    });
    const observer = new ResizeObserver(() => {
      size = measure();
      ask();
    });
    observer.observe(box);
    const lose = (event: Event) => event.preventDefault();
    const restore = () => {
      render = createRenderer(picture, pictureOf);
      ask();
    };
    picture.addEventListener("webglcontextlost", lose);
    picture.addEventListener("webglcontextrestored", restore);
    return () => {
      stop();
      stopEffect();
      observer.disconnect();
      picture.removeEventListener("webglcontextlost", lose);
      picture.removeEventListener("webglcontextrestored", restore);
    };
  }, []);

  return (
    <div ref={root} class="sky">
      <canvas ref={canvas} />
      <div ref={rise} class="sun-label">
        <strong>{riseTime}</strong>
        <span>{text("सूर्योदय", "Sunrise")}</span>
      </div>
      <div ref={set} class="sun-label sun-label-end">
        <div>
          <strong>{setTime}</strong>
          <span>{text("सूर्यास्त", "Sunset")}</span>
        </div>
      </div>
      <div ref={ghost} class="ghost-time" aria-hidden="true">
        <span>{ghostTime}</span>
      </div>
      <div ref={pill} class="sun-time" data-shown={showsTime.value} aria-hidden="true">
        <span>{sunTime}</span>
      </div>
      <Scrubber />
      <button
        ref={moon}
        type="button"
        class="moon-button"
        hidden={!moonUp.value}
        aria-label={moonNote}
        onClick={() => {
          motion.current.poke(performance.now());
          pokes.value++;
        }}
      />
      <div ref={note} class="moon-note" aria-hidden="true">
        {pokes.value > 0 && moonUp.value && (
          <span key={pokes.value} class="moon-note-text">
            {moonNote}
          </span>
        )}
      </div>
    </div>
  );
}

/** Nothing twinkles behind a sheet or a dialog that covers it. */
const isWatched = computed(() => !covered.value && (wide.value || isCalendar.value));
