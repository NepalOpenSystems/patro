import { digits, type Language } from "../calendar/names.ts";
import { type Look, type Settings, settings, update } from "../settings.ts";
import { home, language, now, other, overlay, placeName, setLanguage, setOpenWithOther, text } from "../state.ts";
import { FONTS, setLook } from "../ui/look.ts";
import { ARROW_RIGHT, Icon, Segments } from "../ui/parts.tsx";
import { todayIn } from "./today.ts";
import { WeekPreview } from "./WeekPreview.tsx";
import "./settings.css";

type Toggle = "showTithi" | "showHolidays" | "showSecondDate" | "showSecondClock";

function Switches() {
  const rows: [Toggle, title: string, detail: string][] = [
    [
      "showTithi",
      text("तिथि", "Tithi"),
      text("सप्तमी, अष्टमी, एकादशी र चन्द्रमा", "Saptami, Ashtami, Ekadashi and the moon"),
    ],
    [
      "showHolidays",
      text("चाडपर्व र बिदा", "Festivals and holidays"),
      text("रातो रङ र पर्वको नाम", "Red days and festival names"),
    ],
    // Each language offers the other one's date.
    ["showSecondDate", text("अङ्ग्रेजी मिति", "Nepali date"), text("नेपाली मितिको छेउमा", "Beside the English date")],
    [
      "showSecondClock",
      text("दोस्रो घडी", "Second clock"),
      text("अर्को ठाउँको समय माथि देखाउने", "Another place’s time at the top"),
    ],
  ];
  return (
    <div class="setting-switches">
      {rows.map(([key, title, detail]) => (
        <label key={key} class="setting-row">
          <span class="setting-words">
            <span class="setting-title">{title}</span>
            <span class="setting-detail">{detail}</span>
          </span>
          <input
            type="checkbox"
            role="switch"
            aria-checked={settings.value[key]}
            checked={settings.value[key]}
            onChange={(event) => update({ [key]: event.currentTarget.checked } as Partial<Settings>)}
          />
          <span class="switch" aria-hidden="true" />
        </label>
      ))}
    </div>
  );
}

/** Each font shows today's date in its own letters. */
function FontCards() {
  const today = todayIn(home, now.value);
  const nepali = digits(today.day);
  const english = String(today.adDay);
  const [big, small] = language.value === "ne" ? [nepali, english] : [english, nepali];
  return (
    <fieldset class="font-cards">
      <legend class="hidden-label">{text("अक्षर", "Font")}</legend>
      {Object.entries(FONTS).map(([id, font]) => (
        <button
          key={id}
          type="button"
          class="font-card press"
          style={{ fontFamily: `${font.family}, "Anek Devanagari"` }}
          aria-label={font.name}
          aria-pressed={id === settings.value.font}
          onClick={() => update({ font: id as Settings["font"] })}
        >
          <span class="font-sample">
            {big} <small>{small}</small>
          </span>
          <span class="font-name">{font.name}</span>
        </button>
      ))}
    </fieldset>
  );
}

function SegmentRow<T extends string>(props: Parameters<typeof Segments<T>>[0] & { width: number }) {
  return (
    <div class="segment-row" style={{ "--width": `${props.width}px` }}>
      <span class="setting-title" aria-hidden="true">
        {props.label}
      </span>
      <Segments {...props} />
    </div>
  );
}

export function SettingsPanel() {
  const { look, openWithOther } = settings.value;
  return (
    <>
      <WeekPreview />
      <Switches />
      <FontCards />
      <div class="setting-choices">
        <SegmentRow<Look>
          label={text("रूप", "Look")}
          width={232}
          value={look}
          options={[
            ["auto", text("फोनजस्तै", "Auto")],
            ["light", text("उज्यालो", "Light")],
            ["dark", text("अँध्यारो", "Dark")],
          ]}
          onPick={setLook}
        />
        <SegmentRow<Language>
          label={text("भाषा", "Language")}
          width={180}
          value={language.value}
          options={[
            ["ne", "नेपाली"],
            ["en", "English"],
          ]}
          onPick={(to) => {
            if (to !== language.value) setLanguage(to);
          }}
        />
        <SegmentRow<"home" | "other">
          label={text("खोल्दा देखिने ठाउँ", "Open with")}
          width={180}
          value={openWithOther ? "other" : "home"}
          options={[
            ["home", placeName(home)],
            ["other", placeName(other)],
          ]}
          onPick={(to) => {
            if ((to === "other") !== openWithOther) setOpenWithOther(to === "other");
          }}
        />
        <button
          type="button"
          class="setting-row press"
          onClick={() => {
            overlay.value = "places";
          }}
        >
          <span class="setting-words">
            <span class="setting-title">{text("ठाउँहरू", "Places")}</span>
            <span class="setting-detail">{text("विश्व समयमा देखिने ठाउँ", "Places in World time")}</span>
          </span>
          <Icon path={ARROW_RIGHT} size={20} />
        </button>
      </div>
    </>
  );
}
