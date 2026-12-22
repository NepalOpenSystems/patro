import { number } from "../calendar/names.ts";
import { language, openOverlay, places, text, theme } from "../state.ts";
import { CROSS, Icon } from "../ui/parts.tsx";
import { answerAsk } from "./ask.ts";
import "./account.css";

const DEVICES =
  "M4 7a2.5 2.5 0 0 1 2.5-2.5h5A2.5 2.5 0 0 1 14 7M4 7v10a2.5 2.5 0 0 0 2.5 2.5H10M14 11h4.5a1.5 1.5 0 0 1 1.5 1.5V18a1.5 1.5 0 0 1-1.5 1.5H14a1.5 1.5 0 0 1-1.5-1.5v-5.5A1.5 1.5 0 0 1 14 11z";

/** Offers an account in the place of the coming tithis, without covering anything. */
export function KeepChoices() {
  const { ne, en } = theme.value;
  const { length } = places.value;
  const answer = (then?: () => void) => () => {
    answerAsk();
    then?.();
  };
  return (
    <section class="keep-choices rise">
      <Icon path={DEVICES} size={28} box={24} />
      <p>
        <b>{text("यो रोजाइ जोगाउने?", "Keep these choices?")}</b>
        {text(
          `${ne} थिम, ${number(length, language.value)} ठाउँ`,
          `${en} theme, ${length} ${length === 1 ? "place" : "places"}`,
        )}
      </p>
      <button type="button" class="pill press" onClick={answer(() => openOverlay("account"))}>
        {text("खाता खोल्ने", "Sign up")}
      </button>
      <button type="button" class="icon-button press" aria-label={text("अहिले होइन", "Not now")} onClick={answer()}>
        <Icon path={CROSS} size={18} />
      </button>
    </section>
  );
}
