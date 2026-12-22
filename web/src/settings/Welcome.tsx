import { useEffect, useRef, useState } from "preact/hooks";
import type { PatroDay } from "../calendar/calendar.ts";
import { AD_MONTHS, digits, type Language, MONTHS, WEEKDAYS, WEEKDAYS_SHORT } from "../calendar/names.ts";
import { update } from "../settings.ts";
import { home, now, setLanguage } from "../state.ts";
import { reduceMotion } from "../ui/motion.ts";
import { ARROW_RIGHT, Icon } from "../ui/parts.tsx";
import { todayIn } from "./today.ts";
import "./welcome.css";

/** How long the tick shows, then how long the card takes to drop, as in welcome.css. */
const PICK_MS = 420;
const LEAVE_MS = 420;
const TICK = "M4.5 10.5l3.8 3.8 7.2-8";

function Choice({ language, today, chosen, onPick }: ChoiceProps) {
  const nepali = language === "ne";
  const np = digits(today.day);
  const en = String(today.adDay);
  const name = nepali ? "नेपाली" : "English";
  const example = nepali
    ? `${WEEKDAYS.ne[today.weekday]}, ${np} ${MONTHS.ne[today.month]}`
    : `${WEEKDAYS_SHORT.en[today.weekday]}, ${en} ${AD_MONTHS[today.adMonth]}`;
  return (
    <button
      type="button"
      class="welcome-choice press"
      lang={language}
      aria-label={`${name}, ${example}`}
      aria-pressed={chosen}
      onClick={onPick}
    >
      <span class="welcome-date" aria-hidden="true">
        <b>{nepali ? np : en}</b>
        <span>{nepali ? en : np}</span>
      </span>
      <span class="welcome-words">
        <b>{name}</b>
        <span>{example}</span>
      </span>
      <span class="welcome-mark" aria-hidden="true">
        <Icon path={chosen ? TICK : ARROW_RIGHT} size={20} stroke={2.4} />
      </span>
    </button>
  );
}

interface ChoiceProps {
  language: Language;
  today: PatroDay;
  chosen: boolean;
  onPick: () => void;
}

/** Asks for the language on first open, showing today's date the way each choice will write it. */
export function Welcome() {
  const dialog = useRef<HTMLDialogElement>(null);
  const [picked, setPicked] = useState<Language | null>(null);
  const [leaving, setLeaving] = useState(false);
  const today = todayIn(home, now.value);

  useEffect(() => dialog.current?.focus(), []);

  useEffect(() => {
    if (!picked) return;
    const still = reduceMotion.value;
    let done = 0;
    const turn = setTimeout(
      () => {
        setLanguage(picked);
        setLeaving(true);
        done = window.setTimeout(() => update({ welcomed: true }), still ? 0 : LEAVE_MS);
      },
      still ? 0 : PICK_MS,
    );
    return () => {
      clearTimeout(turn);
      clearTimeout(done);
    };
  }, [picked]);

  return (
    <div class="welcome" data-leaving={leaving}>
      {/* Not opened as a modal, which Escape would close: the app behind is inert until a language is picked. */}
      <dialog ref={dialog} open class="welcome-card" tabIndex={-1} aria-modal="true" aria-labelledby="welcome-title">
        <h2 id="welcome-title">
          <span class="welcome-line" lang="ne">
            भाषा छान्नुहोस्
          </span>
          <span class="welcome-line" lang="en">
            Choose your language
          </span>
        </h2>
        {(["ne", "en"] as const).map((language) => (
          <Choice
            key={language}
            language={language}
            today={today}
            chosen={picked === language}
            onPick={() => setPicked((first) => first ?? language)}
          />
        ))}
        <p class="welcome-later">
          <span class="welcome-line" lang="ne">
            पछि सेटिङमा बदल्न सकिन्छ
          </span>
          <span class="welcome-line" lang="en">
            You can change this later in Settings
          </span>
        </p>
      </dialog>
    </div>
  );
}
