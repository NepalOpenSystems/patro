import { signal } from "@preact/signals";
import { useEffect, useRef, useState } from "preact/hooks";
import { SignUpBar } from "../account/AccountCard.tsx";
import { day as dayOf, monthLength, monthStart, type PatroDay } from "../calendar/calendar.ts";
import { adMonthShort, digits, MONTHS, number } from "../calendar/names.ts";
import { askToInstall, canAsk, downloadFor, findDownloads, wanted } from "../install/install.ts";
import { REPOSITORY } from "../links.ts";
import { todayIn } from "../settings/today.ts";
import { update } from "../settings.ts";
import { DESIGN_WIDTH, skyDay, xAt, yAt } from "../sky/model.ts";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { closeOverlay, home, isNepali, language, now, openOverlay, text, theme } from "../state.ts";
import { type DrawnTheme, THEMES, type Theme } from "../theme/themes.ts";
import { copyLink } from "../ui/copy.ts";
import { reduceMotion } from "../ui/motion.ts";
import { BackButton, Icon } from "../ui/parts.tsx";
import { useScale } from "../ui/size.ts";
import { DEVICES, type Device, screensPath, spotOf } from "./devices.ts";
import "./devices.css";

const LINK = "M9.5 13.5l3-3M10 8l1.5-1.5A3.2 3.2 0 0 1 16 11l-1.5 1.5M12 16l-1.5 1.5A3.2 3.2 0 0 1 6 13l1.5-1.5";

const nameOf = (device: Device) => text(device.nameNe ?? device.name, device.name);

/** The minute that the sky over the devices shows. */
const minute = signal(640);
const DAY_SECONDS = 26;

/** One day every 26 seconds: slow daylight and a quick night. */
function useDaylight() {
  const isStill = reduceMotion.value;
  useEffect(() => {
    minute.value = 640;
    if (isStill) return;
    let request = 0;
    let first = 0;
    let last = 0;
    const run = (time: number) => {
      request = requestAnimationFrame(run);
      first ||= time;
      if (time - last < 32) return; // Thirty pictures a second are enough for so slow a sky.
      last = time;
      const share = ((time - first) / (DAY_SECONDS * 1000) + 0.28) % 1;
      minute.value = (share < 0.78 ? 385 + (share / 0.78) * 690 : 1075 + ((share - 0.78) / 0.22) * 750) % 1440;
    };
    request = requestAnimationFrame(run);
    return () => cancelAnimationFrame(request);
  }, [isStill]);
}

// The part of the sky behind the stage, one and a half times as large as it is drawn.
const CROP = [65, 155.3, 260, 220] as const;
const onStage = (x: number, y: number) => [(x - CROP[0]) * 1.5, 90 + (y - CROP[1]) * 1.5] as const;

function SunPath() {
  const { sun } = skyDay(todayIn(home.value, now.value).serial, home.value);
  const at = (time: number) => onStage(xAt(time, DESIGN_WIDTH), yAt(sun, time));
  const points = Array.from({ length: 37 }, (_, i) => at(sun.rise + ((sun.set - sun.rise) * i) / 36));
  const [x, y] = at(minute.value);
  const isUp = minute.value > sun.rise && minute.value < sun.set;
  return (
    <svg class="devices-sun" aria-hidden="true" width="390" height="440">
      <polyline points={points.join(" ")} />
      {isUp && (
        <>
          <circle cx={x} cy={y} r="30" opacity="0.14" />
          <circle cx={x} cy={y} r="17" class="devices-sun-ring" />
        </>
      )}
    </svg>
  );
}

function LiveSky({ of }: { of: Theme }) {
  return <SkyPicture theme={of} place={home.value} minute={minute.value} crop={CROP} />;
}

/** The sky of a new theme opens over the old one from the ground. */
function Skies() {
  const current = theme.value;
  const [old, setOld] = useState<Theme>(current);
  useEffect(() => {
    if (old.id === current.id) return;
    const done = setTimeout(() => setOld(current), 1100);
    return () => clearTimeout(done);
  }, [old, current]);
  return (
    <>
      {old.id !== current.id && <LiveSky key={old.id} of={old} />}
      <div key={current.id} class={old.id === current.id ? "" : "devices-ripple"}>
        <LiveSky of={current} />
      </div>
    </>
  );
}

/** Five rows of days, as dots. */
function MonthDots({ today }: { today: PatroDay }) {
  const first = dayOf(monthStart(today.monthIndex))?.weekday ?? 0;
  return (
    <svg class="screen-dots" viewBox="0 0 114 78" aria-hidden="true">
      {Array.from({ length: Math.min(monthLength(today.monthIndex), 35 - first) }, (_, i) => {
        const column = (first + i) % 7;
        const isToday = i + 1 === today.day;
        const kind = isToday ? "today" : column === 6 ? "off" : "";
        const row = Math.floor((first + i) / 7);
        return <circle key={i} cx={9 + column * 16} cy={9 + row * 15} r={isToday ? 7.5 : 3.6} data-kind={kind} />;
      })}
    </svg>
  );
}

function Screen({ of, chosen, step, onPick }: ScreenProps) {
  const [x, y, scale] = spotOf(of, chosen);
  const today = todayIn(home.value, now.value);
  const isChosen = of === chosen;
  return (
    <button
      type="button"
      class="screen"
      data-kind={of.width < of.height ? "phone" : "wide"}
      data-id={of.id}
      tabIndex={-1}
      aria-hidden="true"
      style={{
        width: `${of.width}px`,
        height: `${of.height}px`,
        borderRadius: `${of.radius}px`,
        transform: `translate(${x}px, ${y}px) scale(${scale})`,
        opacity: chosen && !isChosen ? 0 : 1,
      }}
      onClick={() => onPick(of)}
    >
      <span class="screen-date">
        <b>{isNepali.value ? digits(today.day) : today.adDay}</b>
        {isNepali.value ? MONTHS.ne[today.month] : adMonthShort(today.adMonth)}
      </span>
      <span class="screen-sheet">
        <MonthDots today={today} />
      </span>
      {of.stage === "later" && (
        <span class="screen-soon">
          <span>{text("बन्दैछ", "Soon")}</span>
        </span>
      )}
      {isChosen && of.stage === "ready" && step === 0 && (
        <span class="screen-loading">
          <img src="icon.svg" alt="" width="56" height="56" />
          <span />
        </span>
      )}
      {isChosen && of.stage === "ready" && step === 2 && (
        <span class="screen-dock">
          <i />
          <i />
          <img src="icon.svg" alt="" width="26" height="26" />
        </span>
      )}
    </button>
  );
}

interface ScreenProps {
  of: Device;
  chosen: Device | null;
  step: number;
  onPick: (device: Device) => void;
}

function Body({ of, chosen }: { of: Device; chosen: Device | null }) {
  const [x, y, scale] = spotOf(of, chosen);
  return (
    <div
      class="device-body"
      data-id={of.id}
      style={{
        width: `${of.width}px`,
        height: `${of.height}px`,
        "--radius": `${of.radius + 6}px`,
        transform: `translate(${x}px, ${y}px) scale(${scale})`,
        opacity: chosen && of !== chosen ? 0 : 1,
      }}
    />
  );
}

const SWATCHES: Record<string, readonly [string, string]> = {
  himal: ["#4e9be0", "#c4203a"],
  lali: ["#f2688c", "#b5245f"],
  phewa: ["#7fd0cc", "#0b6e75"],
  saya: ["#ffc21a", "#d9620f"],
  dhaka: ["#ffc542", "#5b3ca8"],
};

function Swatch({ of }: { of: DrawnTheme }) {
  const [top, low] = SWATCHES[of.id] ?? ["#4e9be0", "#c4203a"];
  return (
    <button
      type="button"
      class="hue press"
      aria-label={text(of.ne, of.en)}
      aria-pressed={theme.value.id === of.id}
      style={{ background: `linear-gradient(${top} 50%, ${low} 50%)` }}
      onClick={() => update({ theme: of.id })}
    />
  );
}

function AllDevices() {
  return (
    <div class="devices-words">
      <h3>{text("एउटै आकाश, हरेक स्क्रिनमा", "One sky, every screen")}</h3>
      <p>
        {text(
          "कुनै एउटा छान्नुहोस्, त्यसमा पात्रो कहिले र कसरी आउँछ हेर्नुहोस्।",
          "Pick a device to see how and when Patro gets there.",
        )}
      </p>
      <fieldset class="devices-swatches">
        <legend>{text("रङ फेर्नुहोस्, सबैतिर फेरिन्छ", "Change the theme, and it changes everywhere")}</legend>
        {THEMES.map((it) => (
          <Swatch key={it.id} of={it} />
        ))}
      </fieldset>
    </div>
  );
}

type StepWords = readonly (readonly [ne: string, en: string])[];

const STEPS: StepWords = [
  ["जुनसुकै ब्राउजरमा लिङ्क खोल्नुहोस्", "Open the link in any browser"],
  ["भयो, केही राख्नु पर्दैन", "That is it, nothing to install"],
  ["चाहे Dock वा होम स्क्रिनमा राख्नुहोस्", "Add it to your dock or home screen if you like"],
];
/** Safari has no install question that a page could ask. */
const IPHONE_STEPS: StepWords = [
  ["Safari मा Share थिच्नुहोस्, तीन थोप्लाभित्र हुन सक्छ", "In Safari, press Share. It may be under the three dots"],
  ["“Add to Home Screen” छान्नुहोस्", "Choose Add to Home Screen"],
  ["“Add” थिच्नुहोस्, भयो", "Press Add, and that is it"],
];
const STEP_TIME = 3600;

/** The steps play by themselves until one is pressed. */
function Steps({ of, step, onStep }: { of: StepWords; step: number; onStep: (step: number) => void }) {
  const [held, setHeld] = useState(reduceMotion.peek());
  useEffect(() => {
    if (held) return;
    const next = setTimeout(() => onStep((step + 1) % of.length), STEP_TIME);
    return () => clearTimeout(next);
  }, [of, step, held, onStep]);
  return (
    <ol class="steps">
      {of.map(([ne, en], i) => (
        <li key={en}>
          <button
            type="button"
            aria-current={i === step ? "step" : undefined}
            onClick={() => {
              setHeld(true);
              onStep(i);
            }}
          >
            <span class="step-number" data-state={i < step ? "done" : i === step ? (held ? "held" : "now") : ""}>
              <svg aria-hidden="true" width="34" height="34">
                <circle cx="17" cy="17" r="15" />
                <circle cx="17" cy="17" r="15" pathLength="1" />
              </svg>
              {number(i + 1, language.value)}
            </span>
            {text(ne, en)}
          </button>
        </li>
      ))}
    </ol>
  );
}

/** What to expect while it installs, since neither app comes from a store. */
function Download({ of, address }: { of: Device; address: string }) {
  return (
    <div class="devices-words rise" key={of.id}>
      <h3>{nameOf(of)}</h3>
      <p>
        {of.id === "android"
          ? text(
              "Android 8 वा नयाँ चाहिन्छ। फाइल खोल्नुहोस्, सोधे ब्राउजरलाई एप राख्ने अनुमति दिनुहोस्।",
              "Needs Android 8 or newer. Open the file, and let your browser install apps when Android asks.",
            )
          : text(
              "macOS 26 वा नयाँ चाहिन्छ। पहिलो पटक Privacy & Security मा “Open Anyway” थिच्नुहोस्।",
              "Needs macOS 26 or newer. The first time, press Open Anyway under Privacy & Security.",
            )}
      </p>
      <div class="devices-buttons">
        <a class="press" href={address}>
          {text("डाउनलोड गर्नुहोस्", "Download")}
        </a>
        <a
          class="press"
          href={`${REPOSITORY}#install-on-${of.id === "mac" ? "a-mac" : of.id}`}
          target="_blank"
          rel="noreferrer"
        >
          {text("सबै चरण हेर्नुहोस्", "See every step")}
        </a>
      </div>
    </div>
  );
}

function OneDevice({ of, step, onStep, onPick }: OneDeviceProps) {
  if (of.stage === "ready") {
    return (
      <div class="rise">
        <div class="devices-one">
          <h3>{text("जुनसुकै ब्राउजर", "Any browser")}</h3>
          <button type="button" class="pill press" onClick={() => copyLink(location.origin + location.pathname)}>
            <Icon path={LINK} size={20} box={22} />
            {text("लिङ्क कपी", "Copy link")}
          </button>
        </div>
        <Steps of={STEPS} step={step} onStep={onStep} />
        {canAsk.value && (
          <button type="button" class="main-button wide-button press" onClick={askToInstall}>
            {text("यहीँ राख्नुहोस्", "Install it here")}
          </button>
        )}
      </div>
    );
  }
  if (of.id === "iphone") {
    return (
      <div class="rise">
        <div class="devices-words">
          <h3>{nameOf(of)}</h3>
          <p>
            {text(
              "एप बन्दैछ। तबसम्म होम स्क्रिनमा राख्नुहोस्, इन्टरनेट नहुँदा पनि खुल्छ।",
              "The app is in progress. Until then, keep Patro on your home screen. It opens even offline.",
            )}
          </p>
        </div>
        <Steps of={IPHONE_STEPS} step={step} onStep={onStep} />
      </div>
    );
  }
  const download = downloadFor(of.id);
  if (download) return <Download of={of} address={download} />;
  const web = DEVICES.find((it) => it.stage === "ready");
  return (
    <div class="devices-words rise" key={of.id}>
      <h3>{nameOf(of)}</h3>
      <p>
        {of.stage === "tested"
          ? text(
              "एप बनिसक्यो, अहिले जाँचिँदैछ। पहिलो संस्करण GitHub मा आउँछ। तबसम्म ब्राउजरमा चलाउनुहोस्।",
              "The app is built and being tested. Its first version will come out on GitHub. Until then, use the browser.",
            )
          : text(
              "डिजाइन तयार छ, बनाउने हात चाहियो। तबसम्म ब्राउजरमा चलाउनुहोस्।",
              "The design is ready and needs hands to build it. Until then, the browser works well.",
            )}
      </p>
      <div class="devices-buttons">
        {of.stage === "tested" ? (
          <a class="press" href={REPOSITORY} target="_blank" rel="noreferrer">
            {text("GitHub मा हेर्नुहोस्", "Follow on GitHub")}
          </a>
        ) : (
          <button type="button" class="press" onClick={() => openOverlay("source")}>
            {text("बनाउन सघाउनुहोस्", "Help build it")}
          </button>
        )}
        <button type="button" class="press" onClick={() => web && onPick(web)}>
          {text("ब्राउजरमा खोल्ने", "Use the browser")}
        </button>
      </div>
    </div>
  );
}

interface OneDeviceProps {
  of: Device;
  step: number;
  onStep: (step: number) => void;
  onPick: (device: Device) => void;
}

export function DevicesPage() {
  const [chosen, setChosen] = useState<Device | null>(() => DEVICES.find((it) => it.id === wanted.peek()) ?? null);
  const [step, setStep] = useState(0);
  const box = useRef<HTMLDivElement>(null);
  const scale = useScale(box);
  useDaylight();
  useEffect(() => {
    wanted.value = null; // Only for this once.
    findDownloads();
  }, []);

  function pick(device: Device) {
    setChosen(device === chosen ? null : device);
    setStep(0);
  }

  return (
    <div class="page devices-page">
      <div class="page-head">
        <BackButton onClick={() => (chosen ? setChosen(null) : closeOverlay("devices"))} />
        <h2>{text("अरू उपकरणमा पात्रो", "On your other devices")}</h2>
      </div>
      <div class="page-scroll">
        <div ref={box} class="devices-stage">
          <div style={{ transform: `scale(${scale})` }}>
            <SunPath />
            {DEVICES.map((it) => (
              <Body key={it.id} of={it} chosen={chosen} />
            ))}
            <div class="devices-sky" aria-hidden="true" style={{ clipPath: screensPath(chosen) }}>
              <Skies />
            </div>
            {DEVICES.map((it) => (
              <Screen key={it.id} of={it} chosen={chosen} step={step} onPick={pick} />
            ))}
          </div>
        </div>
        <fieldset class="devices-tabs">
          <legend class="hidden-label">{text("उपकरण", "Device")}</legend>
          {DEVICES.map((it) => (
            <button key={it.id} type="button" class="press" aria-pressed={it === chosen} onClick={() => pick(it)}>
              <Icon path={it.icon} size={28} box={28} />
              {nameOf(it)}
            </button>
          ))}
        </fieldset>
        <div class="devices-about">
          {chosen ? <OneDevice of={chosen} step={step} onStep={setStep} onPick={pick} /> : <AllDevices />}
        </div>
      </div>
      <SignUpBar />
    </div>
  );
}
