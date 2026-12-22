import { closeOverlay, text } from "../state.ts";
import { CROSS, Icon } from "../ui/parts.tsx";
import { draft, issueUrl, type Kind } from "./feedback.ts";
import "./feedback.css";

const CALENDAR =
  "M6.5 5h11A2.5 2.5 0 0 1 20 7.5v10a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17.5v-10A2.5 2.5 0 0 1 6.5 5z" +
  "M4 10h16M8 3v4M16 3v4M10 13l4 4M14 13l-4 4";
const BULB = "M9.5 18h5M10.5 21h3M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2V16h5v-.1c0-.8.4-1.5 1-2A6 6 0 0 0 12 3z";
const WARNING = "M12 4l9 15.5H3zM12 10v4.5M12 17h.01";

export function FeedbackPanel() {
  const { kind, words, about } = draft.value;
  const hint = text("यहाँ लेख्नुहोस्। एक वाक्य भए पुग्छ।", "Write here. One sentence is enough.");
  const kinds: [Kind, icon: string, name: string][] = [
    ["date", CALENDAR, text("मिति, तिथि वा बिदा मिलेन", "A date, tithi or holiday is wrong")],
    ["idea", BULB, text("केही नयाँ चाहियो", "I would like something new")],
    ["bug", WARNING, text("एप राम्ररी चलेन", "Something is not working")],
  ];
  return (
    <div class="feedback">
      <fieldset>
        <legend class="hidden-label">{text("केबारे", "What it is about")}</legend>
        {kinds.map(([id, icon, name]) => (
          <button
            key={id}
            type="button"
            class="feedback-kind"
            aria-pressed={id === kind}
            onClick={() => {
              draft.value = { ...draft.value, kind: id };
            }}
          >
            <Icon path={icon} size={22} box={24} />
            {name}
          </button>
        ))}
      </fieldset>
      <textarea
        aria-label={hint}
        placeholder={hint}
        value={words}
        onInput={(event) => {
          draft.value = { ...draft.value, words: event.currentTarget.value };
        }}
      />
      {about && (
        <p class="feedback-about">
          {text("साथमा जान्छ", "Sent with it")}
          <button
            type="button"
            aria-label={text(`${about}, नपठाउने`, `${about}, remove`)}
            onClick={() => {
              draft.value = { ...draft.value, about: "" };
            }}
          >
            {about}
            <Icon path={CROSS} size={14} box={20} stroke={3} />
          </button>
        </p>
      )}
      <a
        class="main-button wide-button press"
        href={issueUrl(draft.value)}
        target="_blank"
        rel="noreferrer"
        onClick={() => {
          closeOverlay("feedback");
          // The link must still hold the words when the browser follows it.
          setTimeout(() => {
            draft.value = { kind: "idea", words: "", about: "" };
          });
        }}
      >
        {text("GitHub मा पठाउनुहोस्", "Send on GitHub")}
      </a>
      <p class="feedback-note">
        {text(
          "तपाईंको कुरा भरिएको GitHub खुल्छ। पठाउन त्यहाँको खाता चाहिन्छ, र सबैले पढ्न सक्छन्।",
          "GitHub opens with your words filled in. You need an account there to send them, and anyone can read them.",
        )}
      </p>
    </div>
  );
}
