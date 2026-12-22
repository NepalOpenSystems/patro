import { useSignal } from "@preact/signals";
import type { TargetedKeyboardEvent, TargetedPointerEvent } from "preact";
import { useEffect, useRef } from "preact/hooks";
import { digits, number } from "../calendar/names.ts";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { home, isNepali, language, text } from "../state.ts";
import { HeroDates } from "../ui/Hero.tsx";
import { BackButton, Icon, Segments } from "../ui/parts.tsx";
import { useScale } from "../ui/size.ts";
import { say } from "../ui/Toast.tsx";
import { CENTRE, LARGEST, SMALLEST, STAGE_HEIGHT, STAGE_WIDTH, snapped } from "./make.ts";
import {
  change,
  type Draft,
  draft as draftSignal,
  frame,
  hues,
  LONGEST_NAME,
  movePicture,
  peek,
  placing,
  putFile,
  putSample,
  SAMPLES,
  type Sample,
  type Step,
  saveTheme,
} from "./maker.ts";
import { SAMPLE_URLS } from "./pictures.ts";
import { Toned } from "./ThemesPage.tsx";
import { type Art, paletteFrom, themeFrom } from "./themes.ts";

const UPLOAD = "M12 16V4.5M7 9l5-5 5 5M4.5 15.5V18a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-2.5";
const SMALL_PICTURE =
  "M8 15l3-3.5 2.5 2.5 2-2 3 3M7 7h10a1.5 1.5 0 0 1 1.5 1.5v7A1.5 1.5 0 0 1 17 17H7a1.5 1.5 0 0 1-1.5-1.5v-7A1.5 1.5 0 0 1 7 7z";
const BIG_PICTURE =
  "M7 16l4-5 3 3.5 2.5-2.5 3 4M5 4.5h14A2.5 2.5 0 0 1 21.5 7v10a2.5 2.5 0 0 1-2.5 2.5H5A2.5 2.5 0 0 1 2.5 17V7A2.5 2.5 0 0 1 5 4.5z";

/** Times of day with an icon each. */
const TIMES: readonly (readonly [minute: number, ne: string, en: string, icon: string])[] = [
  [
    435,
    "बिहान",
    "Morning",
    "M12 5v3M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.8L12 4.6l2.2 2.2",
  ],
  [
    700,
    "दिउँसो",
    "Midday",
    "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21M5.6 5.6l1.1 1.1M17.3 17.3l1.1 1.1M18.4 5.6l-1.1 1.1M6.7 17.3l-1.1 1.1",
  ],
  [
    1018,
    "साँझ",
    "Evening",
    "M12 4.5V8M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.2L12 8.4l2.2-2.2",
  ],
  [1260, "राति", "Night", "M19.5 14.5A8 8 0 1 1 9.5 4.5a6.5 6.5 0 0 0 10 10z"],
];

const READY_HUES = [212, 268, 330, 12, 34, 150, 184];

const take = (file: Blob | undefined) => {
  if (!file) return;
  putFile(file).catch(() => say(text("यो तस्बिर खुलेन। अर्को छान्नुहोस्।", "That picture did not open. Try another.")));
};

/** Lies unseen over what looks like the button, so that a press opens the file picker by itself. */
function FileInput() {
  return (
    <input
      type="file"
      accept="image/*"
      aria-label={text("तस्बिर राख्नुहोस्", "Add a picture")}
      onChange={(event) => {
        take(event.currentTarget.files?.[0]);
        event.currentTarget.value = "";
      }}
    />
  );
}

interface Point {
  readonly x: number;
  readonly y: number;
}

const between = (points: readonly Point[]): Point => {
  const [a = { x: 0, y: 0 }, b = a] = points;
  return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 };
};
const spread = ([a, b]: readonly Point[]): number => (a && b ? Math.hypot(a.x - b.x, a.y - b.y) : 0);

/** One finger moves the picture, two pinch it, and a corner resizes it around its middle. */
function usePictureGrab() {
  const fingers = useRef(new Map<number, Point>());
  const from = useRef<{ art: Art; points: Point[]; corner: boolean } | null>(null);
  const inMiddle = useSignal(false);

  const pointOf = (event: PointerEvent, stage: Element): Point => {
    const box = stage.getBoundingClientRect();
    const scale = STAGE_WIDTH / box.width;
    return { x: (event.clientX - box.left) * scale, y: (event.clientY - box.top) * scale };
  };
  const restart = (corner: boolean) => {
    const art = draftSignal.peek()?.art;
    from.current = art && fingers.current.size > 0 ? { art, points: [...fingers.current.values()], corner } : null;
  };

  return {
    inMiddle,
    onPointerDown(event: TargetedPointerEvent<HTMLElement>) {
      const stage = event.currentTarget;
      stage.setPointerCapture(event.pointerId);
      fingers.current.set(event.pointerId, pointOf(event, stage));
      restart((event.target as Element).closest("[data-corner]") !== null);
    },
    onPointerMove(event: TargetedPointerEvent<HTMLElement>) {
      if (!from.current || !fingers.current.has(event.pointerId)) return;
      fingers.current.set(event.pointerId, pointOf(event, event.currentTarget));
      const { art, points, corner } = from.current;
      const current = [...fingers.current.values()];
      const [start, end] = [between(points), between(current)];
      if (current.length > 1) {
        const zoom = spread(current) / Math.max(20, spread(points));
        movePicture({ width: art.width * zoom, x: art.x + end.x - start.x, y: art.y + end.y - start.y });
      } else if (corner) {
        const middle = { x: art.x, y: art.y };
        movePicture({ width: (art.width * spread([end, middle])) / Math.max(12, spread([start, middle])) });
      } else {
        const x = snapped(art.x + end.x - start.x);
        inMiddle.value = x === CENTRE;
        movePicture({ x, y: art.y + end.y - start.y });
      }
    },
    onLostPointerCapture(event: TargetedPointerEvent<HTMLElement>) {
      fingers.current.delete(event.pointerId);
      inMiddle.value = false;
      restart(false);
    },
  };
}

const STEPS: Record<string, Point> = {
  ArrowLeft: { x: -4, y: 0 },
  ArrowRight: { x: 4, y: 0 },
  ArrowUp: { x: 0, y: -4 },
  ArrowDown: { x: 0, y: 4 },
};

function PictureHandles({ art, touched }: { art: Art; touched: boolean }) {
  const { inMiddle, ...grab } = usePictureGrab();
  const stage = useRef<HTMLDivElement>(null);

  // Preact listens to the wheel passively, and then the page would scroll with it.
  useEffect(() => {
    const { current: it } = stage;
    if (!it) return;
    const onWheel = (event: WheelEvent) => {
      event.preventDefault();
      const width = draftSignal.peek()?.art?.width ?? 0;
      movePicture({ width: width * (1 - event.deltaY / 600) });
    };
    it.addEventListener("wheel", onWheel, { passive: false });
    return () => it.removeEventListener("wheel", onWheel);
  }, []);

  function onKeyDown(event: TargetedKeyboardEvent<HTMLElement>) {
    const step = STEPS[event.key];
    const zoom = event.key === "+" || event.key === "=" ? 1.06 : event.key === "-" ? 0.94 : 0;
    if (step) movePicture({ x: art.x + step.x, y: art.y + step.y });
    else if (zoom) movePicture({ width: art.width * zoom });
    else return;
    event.preventDefault();
  }

  const at = frame.value;
  if (!at) return null;
  const px = (value = 0) => `${value}px`;
  const clamp = (value: number, low: number, high: number) => Math.min(high, Math.max(low, value));
  // The corners stay on the stage, also when the picture is larger.
  const left = clamp(14 - at.left, 0, at.width);
  const right = clamp(STAGE_WIDTH - 14 - at.left, 0, at.width);
  const top = clamp(70 - at.top, 0, at.height);
  const bottom = clamp(STAGE_HEIGHT - 14 - at.top, 0, at.height);
  return (
    <div
      ref={stage}
      class="stage-grab"
      role="application"
      // biome-ignore lint/a11y/noNoninteractiveTabindex: the arrow keys move the picture.
      tabIndex={0}
      aria-label={text("तस्बिर सार्न एरो थिच्नुहोस्", "Move the picture with the arrow keys")}
      onKeyDown={onKeyDown}
      {...grab}
    >
      {inMiddle.value && <span class="stage-middle" />}
      <div
        class={touched ? "stage-frame" : "stage-frame stage-nudge"}
        style={{ left: px(at.left), top: px(at.top), width: px(at.width), height: px(at.height) }}
      >
        <svg aria-hidden="true" width="100%" height="100%">
          <rect width="100%" height="100%" rx="6" />
        </svg>
        {[
          [left, top],
          [right, top],
          [left, bottom],
          [right, bottom],
        ].map(([x, y], i) => (
          <span key={i} class="stage-corner" data-corner style={{ left: px(x), top: px(y) }} />
        ))}
      </div>
    </div>
  );
}

function stageNote({ art, step, touched }: Draft): string {
  const at = frame.value;
  if (!art || !at || step !== "picture") return "";
  if (!touched) return text("तान्दा सर्छ, कुनाबाट ठूलो सानो हुन्छ", "Drag to move, pull a corner to resize");
  const behindDate = at.top < 168 && art.x + at.width * 0.4 > 20 && !art.soft;
  return behindDate ? text("तस्बिर मितिको पछाडि पर्‍यो", "The picture is behind the date") : "";
}

/** The top of the calendar with the theme on it. What lies on it is laid out in the units of the 390 wide design. */
function Stage({ draft }: { draft: Draft }) {
  const box = useRef<HTMLDivElement>(null);
  const scale = useScale(box);

  return (
    <section
      ref={box}
      class="stage"
      aria-label={text("थिमको नमुना", "Preview of the theme")}
      onDragOver={(event) => event.preventDefault()}
      onDrop={(event) => {
        event.preventDefault();
        take(event.dataTransfer?.files[0]);
      }}
    >
      <SkyPicture
        theme={themeFrom(draft)}
        place={home.value}
        minute={draft.minute}
        crop={[0, 0, STAGE_WIDTH, STAGE_HEIGHT]}
        moon
      />
      <div class="stage-paper" style={{ transform: `scale(${scale})` }}>
        <div class="stage-dates" aria-hidden="true">
          <HeroDates />
        </div>
        {draft.art && draft.step === "picture" && <PictureHandles art={draft.art} touched={draft.touched} />}
        {!draft.art && (
          <div class="stage-add press">
            <Icon path={UPLOAD} size={34} box={24} />
            {text("तस्बिर राख्नुहोस्", "Add a picture")}
            <FileInput />
          </div>
        )}
        <p class="stage-note">{stageNote(draft)}</p>
      </div>
      <div class="stage-head">
        <BackButton
          onClick={() => {
            draftSignal.value = null;
          }}
        />
        {draft.art && (
          <button type="button" class="press" onClick={peek}>
            {text("पात्रोमा हेर्नुहोस्", "See in the app")}
          </button>
        )}
      </div>
    </section>
  );
}

function SampleButton({ of }: { of: Sample }) {
  return (
    <button type="button" class="press" onClick={() => putSample(of)}>
      <span>
        <img src={SAMPLE_URLS[of.name]} alt="" data-photo={of.place.soft} />
      </span>
      {text(of.ne, of.en)}
    </button>
  );
}

function NoPicture() {
  return (
    <>
      <h3>{text("वा यीमध्ये एउटाबाट सुरु गर्नुहोस्", "Or start with one of these")}</h3>
      <div class="samples">
        {SAMPLES.map((it) => (
          <SampleButton key={it.name} of={it} />
        ))}
      </div>
      <p class="editor-tip">
        {text(
          "पृष्ठभूमि नभएको तस्बिर आकाशमा उभिन्छ। फोटोका किनार आफैँ आकाशमा मिल्छन्।",
          "A cut-out picture stands in the sky. A photo melts into it with soft edges.",
        )}
      </p>
    </>
  );
}

function SmallSwitch({ name, on, onFlip }: { name: string; on: boolean; onFlip: () => void }) {
  return (
    <label class="small-switch">
      {name}
      <input type="checkbox" role="switch" aria-checked={on} checked={on} onChange={onFlip} />
      <span class="switch" aria-hidden="true" />
    </label>
  );
}

function PictureStep({ draft }: { draft: Draft }) {
  const { art, skyline } = draft;
  if (!art) return <NoPicture />;
  return (
    <>
      <div class="size-row">
        <Icon path={SMALL_PICTURE} size={18} box={24} />
        <input
          class="range"
          type="range"
          min={SMALLEST}
          max={LARGEST}
          value={Math.round(art.width)}
          aria-label={text("तस्बिरको आकार", "Picture size")}
          onInput={(event) => movePicture({ width: event.currentTarget.valueAsNumber })}
        />
        <Icon path={BIG_PICTURE} size={28} box={24} />
      </div>
      <Segments<"front" | "behind">
        label={text("कहाँ राख्ने", "Where it stands")}
        value={art.front ? "front" : "behind"}
        options={[
          ["front", text("अगाडि", "In front")],
          ["behind", text("डाँडापछाडि", "Behind the hills")],
        ]}
        onPick={(to) => movePicture({ front: to === "front" })}
      />
      <div class="small-switches">
        <SmallSwitch
          name={text("नरम किनार", "Soft edges")}
          on={art.soft}
          onFlip={() => movePicture({ soft: !art.soft })}
        />
        <SmallSwitch name={text("ठाउँको दृश्य", "Skyline")} on={skyline} onFlip={() => change({ skyline: !skyline })} />
      </div>
      <div class="picture-actions">
        <span>
          {text("अर्को राख्ने", "Replace")}
          <FileInput />
        </span>
        <button type="button" onClick={() => movePicture({ x: CENTRE })}>
          {text("बीचमा", "Centre")}
        </button>
        <button type="button" class="theme-delete" onClick={() => change({ art: null, skyline: true })}>
          {text("हटाउने", "Remove")}
        </button>
      </div>
    </>
  );
}

function Hue({ hue, chosen }: { hue: number; chosen: boolean }) {
  const [top, low] = paletteFrom(hue).sky[4];
  return (
    <button
      type="button"
      class="hue press"
      aria-label={text(`रङ ${digits(hue)}`, `Colour ${hue}`)}
      aria-pressed={chosen}
      style={{ background: `linear-gradient(${top} 28%, ${low})` }}
      onClick={() => change({ hue })}
    />
  );
}

function ColorStep({ draft }: { draft: Draft }) {
  const anyColor = text("वा आफ्नै रङ", "Or any colour");
  return (
    <>
      {hues.value.length > 0 && (
        <div class="hues-from">
          <h3>{text("तस्बिरकै रङ", "From your picture")}</h3>
          {hues.value.map((it) => (
            <Hue key={it} hue={it} chosen={it === draft.hue} />
          ))}
        </div>
      )}
      <h3>{text("तयार रङ", "Ready colours")}</h3>
      <div class="hues">
        {READY_HUES.map((it) => (
          <Hue key={it} hue={it} chosen={it === draft.hue} />
        ))}
      </div>
      <h3>{anyColor}</h3>
      <input
        class="range range-hue"
        type="range"
        min={0}
        max={359}
        value={draft.hue}
        aria-label={anyColor}
        aria-valuetext={number(draft.hue, language.value)}
        onInput={(event) => change({ hue: event.currentTarget.valueAsNumber })}
      />
    </>
  );
}

function NameStep({ draft, onSave }: { draft: Draft; onSave: () => void }) {
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onSave();
      }}
    >
      <input
        class="theme-name-input"
        maxLength={LONGEST_NAME}
        value={draft.name}
        placeholder={text("नाम, जस्तै मेरो गाउँ", "Name, such as My village")}
        aria-label={text("थिमको नाम", "Theme name")}
        lang={isNepali.value ? "ne" : "en"}
        autocomplete="off"
        onInput={(event) => change({ name: event.currentTarget.value })}
      />
      <p class="editor-tip">{text("यो थिम तपाईं मात्र देख्नुहुन्छ।", "Only you can see this theme.")}</p>
    </form>
  );
}

const nearestTime = (minute: number) =>
  TIMES.reduce((best, it) => (Math.abs(it[0] - minute) < Math.abs(best[0] - minute) ? it : best));

export function ThemeEditor({ draft }: { draft: Draft }) {
  const { step } = draft;
  const isLast = step === "name";
  const isReady = placing.value === 0 && (!isLast || draft.name.trim() !== "");

  function next() {
    if (!isReady) return;
    if (!isLast) {
      change({ step: step === "picture" ? "colors" : "name" });
      return;
    }
    saveTheme().catch(() => say(text("ब्राउजरमा तस्बिर राख्ने ठाउँ पुगेन", "The browser has no room for the picture")));
  }

  return (
    <Toned of={draft} class="page editor">
      <Stage draft={draft} />
      <div class="editor-panel">
        <Segments<Step>
          label={text("चरण", "Steps")}
          value={step}
          options={[
            ["picture", text("तस्बिर", "Picture")],
            ["colors", text("रङ", "Colours")],
            ["name", text("नाम", "Name")],
          ]}
          onPick={(to) => change({ step: to })}
        />
        <div class="editor-step rise" key={step}>
          {step === "picture" && <PictureStep draft={draft} />}
          {step === "colors" && <ColorStep draft={draft} />}
          {step === "name" && <NameStep draft={draft} onSave={next} />}
        </div>
        <div class="editor-foot">
          <Segments
            label={text("दिनको समय", "Time of day")}
            value={String(nearestTime(draft.minute)[0])}
            options={TIMES.map(([minute, ne, en, icon]) => [String(minute), text(ne, en), icon] as const)}
            onPick={(to) => change({ minute: Number(to) })}
          />
          <button type="button" class="main-button wide-button press" disabled={!isReady} onClick={next}>
            {isLast
              ? text("थिम राख्नुहोस्", "Save theme")
              : step === "picture"
                ? text("अब रङ", "Next: colours")
                : text("अब नाम", "Next: name")}
          </button>
        </div>
      </div>
    </Toned>
  );
}
