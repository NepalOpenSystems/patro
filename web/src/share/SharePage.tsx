import { useEffect, useRef, useState } from "preact/hooks";
import { local } from "../calendar/places.ts";
import { INVITE } from "../links.ts";
import { todayIn } from "../settings/today.ts";
import { settings } from "../settings.ts";
import { closeOverlay, home, language, now, text, theme } from "../state.ts";
import { pictureCount } from "../theme/pictures.ts";
import { copyLink } from "../ui/copy.ts";
import { reduceMotion } from "../ui/motion.ts";
import { BackButton, Icon } from "../ui/parts.tsx";
import { drawLeaf, invitation, LEAF, leafWords, shareData } from "./leaf.ts";
import "./share.css";

const PLANE = "M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z";
const LINK = "M9.5 13.5l3-3M10 8l1.5-1.5A3.2 3.2 0 0 1 16 11l-1.5 1.5M12 16l-1.5 1.5A3.2 3.2 0 0 1 6 13l1.5-1.5";

/** Sharp on every screen, and in the picture that is sent. */
const DENSITY = 3;
const TEAR_TIME = 1100;

const icon = new Image();
icon.src = "icon.svg";

/** Draws today's page, and again when the minute, the theme or the fonts change. Gives its picture as a file. */
function useLeaf() {
  const top = useRef<HTMLCanvasElement>(null);
  const next = useRef<HTMLCanvasElement>(null);
  const picture = useRef<Blob | null>(null);
  const today = todayIn(home.value, now.value);
  const { minute } = local(home.value, now.value);
  const look = theme.value;
  const pictures = look.art ? pictureCount.value : 0;
  const { font } = settings.value;

  useEffect(() => {
    let isCurrent = true;
    const draw = () => {
      const { current: canvas } = top;
      if (!isCurrent || !canvas) return;
      const ready = icon.complete && icon.naturalWidth > 0 ? icon : null;
      drawLeaf(canvas, DENSITY, ready, {
        theme: look,
        place: home.peek(),
        minute,
        day: today,
        language: language.peek(),
      });
      const { current: under } = next;
      if (under) {
        under.width = canvas.width;
        under.height = canvas.height;
        under.getContext("2d")?.drawImage(canvas, 0, 0);
      }
      // Made ahead, since browsers only share right after a press.
      canvas.toBlob((it) => {
        if (isCurrent) picture.current = it;
      });
    };
    draw();
    const family = top.current ? getComputedStyle(top.current).fontFamily : "sans-serif";
    const words = Object.values(leafWords(today, language.peek())).join("");
    const fonts = [500, 600, 700].map((it) => document.fonts.load(`${it} 20px ${family}`, words));
    Promise.allSettled([...fonts, icon.decode()]).then(draw);
    return () => {
      isCurrent = false;
    };
  }, [today, minute, look, pictures, font, language.value]);

  return { top, next, picture };
}

export function SharePage() {
  const { top, next, picture } = useLeaf();
  const [torn, setTorn] = useState(false);
  const stage = useRef<HTMLDivElement>(null);
  const canShare = "share" in navigator;

  useEffect(() => {
    if (!torn) return;
    const done = setTimeout(() => setTorn(false), TEAR_TIME);
    return () => clearTimeout(done);
  }, [torn]);

  function tilt(event: PointerEvent) {
    const { current: box } = stage;
    if (!box || reduceMotion.peek()) return;
    const { left, top, width, height } = box.getBoundingClientRect();
    box.style.setProperty("--x", String(((event.clientX - left) / width) * 2 - 1));
    box.style.setProperty("--y", String(((event.clientY - top) / height) * 2 - 1));
  }

  function rest() {
    stage.current?.style.setProperty("--x", "0");
    stage.current?.style.setProperty("--y", "0");
  }

  async function share() {
    try {
      await navigator.share(shareData(language.peek(), picture.current));
      setTorn(true);
    } catch (error) {
      // Closing the share sheet is not a failure. Anything else leaves the link to paste.
      if (!(error instanceof DOMException && error.name === "AbortError")) copyLink(INVITE);
    }
  }

  function copy() {
    copyLink(INVITE);
    setTorn(true);
  }

  const day = leafWords(todayIn(home.value, now.value), language.value);
  return (
    <div class="page share-page">
      <div class="page-head">
        <BackButton onClick={() => closeOverlay("share")} />
        <h2>{text("साथीलाई पठाउनुहोस्", "Share with a friend")}</h2>
      </div>
      <div class="page-scroll">
        <div class="share-stage" ref={stage} onPointerMove={tilt} onPointerLeave={rest} onPointerUp={rest}>
          <div class="leaf-hang" style={{ aspectRatio: `${LEAF.width} / ${LEAF.height}` }}>
            <canvas class="leaf leaf-next" ref={next} />
            <canvas
              class="leaf"
              ref={top}
              data-torn={torn}
              role="img"
              aria-label={text(
                `आजको पाना: ${day.weekday}, ${day.day} ${day.month}, ${day.tithi}, र पात्रोको QR कोड`,
                `Today’s page: ${day.weekday}, ${day.day} ${day.month}, ${day.tithi}, with Patro’s QR code`,
              )}
            />
            <i class="leaf-clip" />
            <i class="leaf-clip" />
          </div>
        </div>
        <div class="share-words">
          <h3>{text("आजको पाना साथीलाई", "Give a friend today’s page")}</h3>
          <p>
            {text(
              "साथी छेउमै छ? उसको फोनको क्यामेराले कोड हेर्न दिनुहोस्।",
              "Right beside you? Let them point their camera at the code.",
            )}
          </p>
          <p class="share-message">
            {invitation(language.value)} <b>{INVITE.replace("https://", "")}</b>
          </p>
          {canShare && (
            <button type="button" class="main-button wide-button share-button press" onClick={share}>
              <Icon path={PLANE} size={22} box={24} />
              {text("पठाउनुहोस्", "Share")}
            </button>
          )}
          <button
            type="button"
            class={`${canShare ? "share-copy" : "main-button"} wide-button share-button press`}
            onClick={copy}
          >
            <Icon path={LINK} size={22} box={22} />
            {text("लिङ्क कपी गर्नुहोस्", "Copy link")}
          </button>
          <p class="share-note">
            {text(
              "अहिले लिङ्कले GitHub मा रहेको पात्रोको पाना खोल्छ। एप स्टोरमा आउन बाँकी छ।",
              "For now the link opens Patro’s page on GitHub. The app is not in any store yet.",
            )}
          </p>
        </div>
      </div>
    </div>
  );
}
