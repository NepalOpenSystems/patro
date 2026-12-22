import type { ComponentChildren } from "preact";
import { useRef, useState } from "preact/hooks";
import { giveFeedback } from "../feedback/feedback.ts";
import { REPOSITORY } from "../links.ts";
import { closeOverlay, text } from "../state.ts";
import { copyLink } from "../ui/copy.ts";
import { ARROW_RIGHT, BackButton, Icon } from "../ui/parts.tsx";
import { GROUND, PATTERN, ROWS, rowPath, THREADS, threadAt } from "./cloth.ts";
import "./source.css";

const EYE = "M9 22s5-8.5 13-8.5S35 22 35 22s-5 8.5-13 8.5S9 22 9 22zM22 18a4 4 0 1 0 0 8 4 4 0 0 0 0-8z";
const CALENDAR = "M12 14h20v18H12zM12 19.5h20M17 11v5M27 11v5M17.5 25.5l3 3 6-5.5";
const ARROW_OUT = "M7 6h7v7M14 6l-8 8";

const WARP = Array.from({ length: 80 }, (_, i) => `M${i * 6 + 3} 0V300`).join("");
const ROW_PATHS = Array.from({ length: ROWS }, (_, y) =>
  PATTERN.map((_color, thread) => rowPath((x) => threadAt(x, y) === thread)),
);
const OWN_ROW = rowPath((x) => x % 6 === 2);
/** So many of one's own rows fit under the warp. */
const MOST_OWN = 5;

function Row({ y, color, children, isNew }: RowProps) {
  return (
    <svg
      class={`cloth-row ${isNew ? "cloth-new" : ""}`}
      viewBox="0 0 390 7.5"
      preserveAspectRatio="none"
      aria-hidden="true"
      style={{ "--row": String(y), "--from": y % 2 ? "0 0 0 100%" : "0 100% 0 0" }}
    >
      <rect width="390" height="9" fill={color} />
      {children}
      <rect y="6.8" width="390" height="0.7" opacity="0.16" />
    </svg>
  );
}

interface RowProps {
  y: number;
  color: string;
  isNew?: boolean;
  children: ComponentChildren;
}

/** The cloth weaves itself when the page opens. Each way to help adds a thread in its own colour. */
function Cloth({ own }: { own: readonly number[] }) {
  return (
    <div class="loom" aria-hidden="true">
      <svg class="warp" aria-hidden="true" viewBox="0 0 480 300" preserveAspectRatio="none">
        <path d={WARP} />
      </svg>
      <div class="cloth">
        {ROW_PATHS.map((paths, y) => (
          <Row key={y} y={y} color={GROUND}>
            {paths.map((path, i) => (
              <path key={PATTERN[i]} d={path} fill={PATTERN[i]} />
            ))}
          </Row>
        ))}
        {own.slice(-MOST_OWN).map((thread, i) => {
          const at = Math.max(0, own.length - MOST_OWN) + i;
          return (
            <Row key={`own${at}`} y={ROWS + i} color={THREADS[thread] ?? GROUND} isNew>
              <path d={OWN_ROW} fill="#fff" />
            </Row>
          );
        })}
      </div>
      <div class="fringe" />
    </div>
  );
}

function Reason({ icon, title, children }: { icon: string; title: string; children: string }) {
  return (
    <div class="reason">
      <Icon path={icon} size={44} box={44} stroke={2.2} />
      <div>
        <h3>{title}</h3>
        <p>{children}</p>
      </div>
    </div>
  );
}

interface Way {
  readonly title: string;
  readonly detail: string;
  /** Goes to GitHub when it does nothing here. */
  readonly run?: () => void;
}

const ways = (): readonly Way[] => [
  {
    title: text("मिति वा बिदा सच्याउनुहोस्", "Correct a date or holiday"),
    detail: text("एक मिनेट लाग्छ", "Takes a minute"),
    run: () => giveFeedback("date"),
  },
  {
    title: text("अनुवाद गर्नुहोस्", "Translate"),
    detail: text("मैथिली, नेपाल भाषा, तामाङ वा तपाईंको भाषा", "Maithili, Tamang or your own language"),
  },
  {
    title: text("थिम बनाउनुहोस्", "Draw a theme"),
    detail: text("तपाईंको ठाउँको आकाश र रङ", "The sky and colours of your place"),
  },
  {
    title: text("कोड लेख्नुहोस्", "Write code"),
    detail: text("फोन, Mac, वेब, Windows र Linux", "Phones, Mac, web, Windows and Linux"),
  },
  {
    title: text("साथीलाई सुनाउनुहोस्", "Tell a friend"),
    detail: text("लिङ्क कपी हुन्छ", "Copies the link"),
    run: () => copyLink(REPOSITORY),
  },
];

function WayRow({ of: { title, detail, run }, color, onPick }: { of: Way; color: string; onPick: () => void }) {
  const words = (
    <>
      <span>
        <b>{title}</b>
        {detail}
      </span>
      <Icon path={run ? ARROW_RIGHT : ARROW_OUT} size={18} box={20} />
    </>
  );
  const style = { "--thread": color };
  function pick() {
    onPick();
    run?.();
  }
  return run ? (
    <button type="button" class="way press" style={style} onClick={pick}>
      {words}
    </button>
  ) : (
    <a class="way press" style={style} href={REPOSITORY} target="_blank" rel="noreferrer" onClick={pick}>
      {words}
    </a>
  );
}

export function SourcePage() {
  const [own, setOwn] = useState<readonly number[]>([]);
  const page = useRef<HTMLDivElement>(null);
  return (
    <div class="page source-page">
      <div class="source-scroll" ref={page}>
        <Cloth own={own} />
        <div class="source-words">
          <h2>{text("यो पात्रो सबैको हो", "This calendar belongs to everyone")}</h2>
          <p>
            {text(
              "पात्रो खुला स्रोत हो। यो कसरी बनेको छ, जोसुकैले हेर्न, सच्याउन र अझ राम्रो बनाउन सक्छ।",
              "Patro is open source. Anyone can see how it is made, fix it and make it better.",
            )}
          </p>
          <Reason icon={EYE} title={text("लुकाइएको केही छैन", "Nothing is hidden")}>
            {text(
              "मिति र तिथि कसरी निकालिन्छ, तपाईंको जानकारी कहाँ जान्छ, जोसुकैले जाँच्न सक्छ।",
              "Anyone can check how dates and tithi are worked out, and where your information goes.",
            )}
          </Reason>
          <Reason icon={CALENDAR} title={text("गल्ती मिलेर सच्याउँछौँ", "Mistakes get fixed together")}>
            {text(
              "एक जनाले बिदा वा तिथि नमिलेको देखे, सबैको पात्रो सच्चिन्छ।",
              "When one person spots a wrong holiday or tithi, everyone’s calendar is put right.",
            )}
          </Reason>
          <h2 class="source-add">{text("तपाईंको धागो थप्नुहोस्", "Add your thread")}</h2>
          <p>{text("कोड लेख्न आउनु पर्दैन।", "You do not have to write code.")}</p>
          <div class="ways">
            {ways().map((it, i) => (
              <WayRow
                key={it.title}
                of={it}
                color={THREADS[i] ?? GROUND}
                onPick={() => {
                  setOwn([...own, i]);
                  page.current?.scrollTo({ top: 0, behavior: "smooth" });
                }}
              />
            ))}
          </div>
          <a class="source-github press" href={REPOSITORY} target="_blank" rel="noreferrer">
            {text("GitHub मा हेर्नुहोस्", "See it on GitHub")}
          </a>
          <p class="source-address">{REPOSITORY.replace("https://", "")}</p>
        </div>
      </div>
      <BackButton onClick={() => closeOverlay("source")} />
    </div>
  );
}
