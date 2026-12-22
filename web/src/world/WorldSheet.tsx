import { type ReadonlySignal, useComputed } from "@preact/signals";
import type { TargetedKeyboardEvent, TargetedMouseEvent, TargetedPointerEvent } from "preact";
import { useMemo, useRef } from "preact/hooks";
import { day } from "../calendar/calendar.ts";
import { adMonthShort, clock, clockParts, digits, MONTHS, WEEKDAYS_SHORT } from "../calendar/names.ts";
import { type LocalMoment, local, type Place } from "../calendar/places.ts";
import { settings } from "../settings.ts";
import {
  dragShift,
  glideShift,
  here,
  home,
  instant,
  isNepali,
  language,
  now,
  openOverlay,
  openPlace,
  placeName,
  places,
  shift,
  text,
} from "../state.ts";
import { ARROW_LEFT, ARROW_RIGHT, Icon, PillButton } from "../ui/parts.tsx";
import { SkyStrip } from "./SkyStrip.tsx";
import { WIDTH } from "./skyDay.ts";
import { dragged, duration, HOUR, hourSteps, quarterStep } from "./time.ts";
import "./world.css";

/** What the home clock reads at a shift: drags and keys settle on its quarter hours. */
const homeMinute = (at: number) => local(home.peek(), now.peek() + at).minute;

type HourSteps = ReturnType<typeof hourSteps>;

function dateLine(serial: number): string {
  const found = day(serial);
  if (!found) return "";
  const nepali = `${digits(found.day)} ${MONTHS.ne[found.month]}`;
  const english = `${found.adDay} ${adMonthShort(found.adMonth)}`;
  const [first, second] = isNepali.value ? [nepali, english] : [english, nepali];
  const both = settings.value.showSecondDate ? `${first}, ${second}` : first;
  return `${WEEKDAYS_SHORT[language.value][found.weekday]}, ${both}`;
}

/** How far a place is from home, in words. */
function difference(place: Place, moment: LocalMoment): string {
  if (place === here) return text("तपाईं यहाँ", "You are here");
  const ahead = moment.offset - local(home.value, instant.value).offset;
  if (!ahead) return text("उही समय", "same time");
  const side = ahead < 0 ? text("पछाडि", "behind") : text("अगाडि", "ahead");
  return `${duration(ahead, language.value)} ${side}`;
}

/** The sky of one place, and a slider over its time for the keyboard. */
function Strip({ place, moment, said }: { place: Place; moment: ReadonlySignal<LocalMoment>; said: () => string }) {
  const minute = useComputed(() => Math.floor(moment.value.minute + 0.5) % 1440);
  const spoken = useComputed(said);

  function onKeyDown(event: TargetedKeyboardEvent<HTMLDivElement>) {
    const at = shift.peek();
    const quarter = (by: -1 | 1) => quarterStep(at, homeMinute(at), by);
    const to: Record<string, () => void> = {
      ArrowLeft: () => dragShift(quarter(-1)),
      ArrowDown: () => dragShift(quarter(-1)),
      ArrowRight: () => dragShift(quarter(1)),
      ArrowUp: () => dragShift(quarter(1)),
      PageDown: () => dragShift(at - HOUR),
      PageUp: () => dragShift(at + HOUR),
      Home: () => glideShift(0),
    };
    const act = to[event.key];
    if (!act || event.altKey || event.ctrlKey || event.metaKey) return;
    event.preventDefault();
    act();
  }

  return (
    <div
      class="world-strip"
      role="slider"
      tabIndex={0}
      aria-label={`${text("समय", "Time in")}${isNepali.value ? ": " : " "}${placeName(place)}`}
      aria-valuemin={0}
      aria-valuemax={1439}
      aria-valuenow={minute}
      aria-valuetext={spoken}
      onKeyDown={onKeyDown}
    >
      <SkyStrip place={place} moment={moment} />
    </div>
  );
}

function PlaceRow({ place }: { place: Place }) {
  const moment = useComputed(() => local(place, instant.value));
  const parts = useComputed(() => clockParts(moment.value.minute, language.value));
  const before = useComputed(() => parts.value.before);
  const time = useComputed(() => parts.value.time);
  const after = useComputed(() => parts.value.after);
  const sub = useComputed(() => difference(place, moment.value));
  const serial = useComputed(() => moment.value.serial);
  const date = useComputed(() => dateLine(serial.value));
  const said = () => `${clock(moment.value.minute, language.value)}, ${date.value}, ${sub.value}`;

  return (
    <li class="world-place">
      <div class="world-line">
        <button type="button" class="world-name press" onClick={() => openPlace(place)}>
          <span>{placeName(place)}</span>
          <small>{sub}</small>
        </button>
        <div class="world-clock">
          <p>
            {isNepali.value && <small>{before}</small>}
            <span>{time}</span>
            {!isNepali.value && <small>{after}</small>}
          </p>
          <small>{date}</small>
        </div>
      </div>
      <Strip place={place} moment={moment} said={said} />
    </li>
  );
}

/** The places. Dragging sideways anywhere on them moves the time for all; up and down still scrolls. */
function PlaceList({ steps }: { steps: HourSteps }) {
  const drag = useRef<{ id: number; x: number; y: number; from: number; width: number; moved: boolean } | null>(null);
  // A drag that ends on a name must not also open the place.
  const dragEnded = useRef(false);

  function onPointerDown(event: TargetedPointerEvent<HTMLUListElement>) {
    dragEnded.current = false;
    const strip = event.currentTarget.querySelector(".world-strip");
    if (event.button !== 0 || !strip) return;
    const { pointerId: id, clientX: x, clientY: y } = event;
    drag.current = { id, x, y, from: shift.peek(), width: strip.clientWidth, moved: false };
  }

  function onPointerMove(event: TargetedPointerEvent<HTMLUListElement>) {
    const held = drag.current;
    if (!held || held.id !== event.pointerId) return;
    if (!event.buttons) {
      drag.current = null;
      return;
    }
    const dx = event.clientX - held.x;
    if (!held.moved) {
      if (Math.abs(dx) < 6 || Math.abs(dx) < Math.abs(event.clientY - held.y)) return;
      held.moved = true;
      steps.forget();
      event.currentTarget.setPointerCapture(event.pointerId);
    }
    // The sky follows the finger: one strip width is one day. Dragging right goes back in time.
    const to = held.from - (dx / held.width) * 1440;
    dragShift(dragged(to, homeMinute(to)));
  }

  function onPointerEnd(event: TargetedPointerEvent<HTMLUListElement>) {
    if (drag.current?.id !== event.pointerId) return;
    dragEnded.current = drag.current.moved;
    drag.current = null;
  }

  function onClickCapture(event: TargetedMouseEvent<HTMLUListElement>) {
    // `detail` is 0 for a click made with the keyboard.
    if (dragEnded.current && event.detail) event.stopPropagation();
    dragEnded.current = false;
  }

  return (
    <ul
      class="world-places"
      style={{ "--strip": WIDTH }}
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={onPointerEnd}
      onPointerCancel={onPointerEnd}
      onClickCapture={onClickCapture}
    >
      {places.value.map((place) => (
        <PlaceRow key={place.id} place={place} />
      ))}
    </ul>
  );
}

/** One hour back, back to now, one hour on, and a line that says how far the time has moved. */
function TimeButtons({ steps }: { steps: HourSteps }) {
  const shifted = useComputed(() => Math.abs(shift.value) >= 0.5);
  const nowClass = useComputed(() => `world-now press${shifted.value ? " shifted" : ""}`);
  const nowLabel = useComputed(() => (shifted.value ? text("अहिलेमा फर्कनुहोस्", "Back to now") : text("अहिले", "Now")));
  const hint = useComputed(() => {
    if (!shifted.value) return text("समय सार्न दायाँ बायाँ तान्नुहोस्", "Drag sideways to move through time");
    const side = shift.value > 0 ? text("पछि", "later") : text("अघि", "earlier");
    return `${duration(shift.value, language.value)} ${side}`;
  });
  const hour = (by: number) => glideShift(steps.next(shift.peek(), by));

  return (
    <div class="world-foot">
      <div class="world-buttons">
        <button
          type="button"
          class="press"
          aria-label={text("एक घण्टा अघि", "One hour back")}
          onClick={() => hour(-HOUR)}
        >
          <Icon path={ARROW_LEFT} size={20} stroke={2.2} />
        </button>
        <button
          type="button"
          class={nowClass}
          onClick={() => {
            steps.forget();
            glideShift(0);
          }}
        >
          {nowLabel}
        </button>
        <button
          type="button"
          class="press"
          aria-label={text("एक घण्टा पछि", "One hour forward")}
          onClick={() => hour(HOUR)}
        >
          <Icon path={ARROW_RIGHT} size={20} stroke={2.2} />
        </button>
      </div>
      <p>{hint}</p>
    </div>
  );
}

export function WorldSheet() {
  const steps = useMemo(() => hourSteps(), []);
  return (
    <section class="world">
      <div class="screen-head world-head">
        <h2>{text("विश्व समय", "World time")}</h2>
        <PillButton onClick={() => openOverlay("places")}>{text("ठाउँ थप्नुहोस्", "Add place")}</PillButton>
      </div>
      <PlaceList steps={steps} />
      <TimeButtons steps={steps} />
    </section>
  );
}
