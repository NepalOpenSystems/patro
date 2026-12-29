import type { ComponentChildren } from "preact";
import { AccountCard } from "../account/AccountCard.tsx";
import { digits, type Language } from "../calendar/names.ts";
import { giveFeedback } from "../feedback/feedback.ts";
import { REPOSITORY } from "../links.ts";
import { type Look, type Settings, settings, update } from "../settings.ts";
import { SkyPicture, type SkyPictureProps } from "../sky/SkyPicture.tsx";
import {
  home,
  language,
  now,
  openOverlay,
  other,
  placeName,
  setLanguage,
  setOpenWithOther,
  text,
  theme,
} from "../state.ts";
import { sampleId } from "../theme/pictures.ts";
import { type DrawnTheme, THEMES, type Theme, themeFrom } from "../theme/themes.ts";
import { FONTS, setLook } from "../ui/look.ts";
import { ARROW_RIGHT, GitHubMark, Icon, Segments, TICK } from "../ui/parts.tsx";
import { todayIn } from "./today.ts";
import { WeekPreview } from "./WeekPreview.tsx";
import "./settings.css";

const DEVICES =
  "M5 4.5h12A1.5 1.5 0 0 1 18.5 6v2M3.5 13V6A1.5 1.5 0 0 1 5 4.5M1.5 16.5h11M16 11h4.5a1.5 1.5 0 0 1 1.5 1.5V19" +
  "a1.5 1.5 0 0 1-1.5 1.5H16a1.5 1.5 0 0 1-1.5-1.5v-6.5A1.5 1.5 0 0 1 16 11z";
const HEART =
  "M12 20.5S3.5 15.5 3.5 9.3A4.6 4.6 0 0 1 12 6.8a4.6 4.6 0 0 1 8.5 2.5c0 6.2-8.5 11.2-8.5 11.2z" +
  "M9.8 10.2L8 12l1.8 1.8M14.2 10.2L16 12l-1.8 1.8";
const SPEECH =
  "M6.5 4.5h11A2.5 2.5 0 0 1 20 7v7a2.5 2.5 0 0 1-2.5 2.5H12l-4.5 4v-4h-1A2.5 2.5 0 0 1 4 14V7a2.5 2.5 0 0 1 2.5-2.5z" +
  "M8.5 9h7M8.5 12.3h4.5";

const PLANE = "M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z";
const INFO = "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM12 11v5M12 8h.01";

type Toggle = "showTithi" | "showHolidays" | "showSecondDate" | "showSecondClock";

function Group({ title, children }: { title: string; children: ComponentChildren }) {
  return (
    <section class="group">
      <h3>{title}</h3>
      <div class="group-card">{children}</div>
    </section>
  );
}

function Switch({ setting, title, detail }: { setting: Toggle; title: string; detail: string }) {
  return (
    <label class="setting-row">
      <span class="setting-words">
        <span class="setting-title">{title}</span>
        <span class="setting-detail">{detail}</span>
      </span>
      <input
        type="checkbox"
        role="switch"
        aria-checked={settings.value[setting]}
        checked={settings.value[setting]}
        onChange={(event) => update({ [setting]: event.currentTarget.checked } as Partial<Settings>)}
      />
      <span class="switch" aria-hidden="true" />
    </label>
  );
}

/** Mid-morning, when every theme has its brightest sky. */
const CARD_MINUTE = 545;

const CROPS: Record<string, SkyPictureProps["crop"]> = {
  himal: [292, 236, 90, 98],
  lali: [300, 236, 90, 98],
  phewa: [262, 214, 118, 128],
  saya: [303, 252, 84, 92],
  dhaka: [292, 236, 90, 98],
};

function ThemeCard({ of }: { of: DrawnTheme }) {
  const chosen = theme.value.id === of.id;
  return (
    <button
      type="button"
      class="theme-card press"
      aria-label={text(`${of.ne}, ${of.aboutNe}`, `${of.en}, ${of.aboutEn}`)}
      aria-pressed={chosen}
      onClick={() => update({ theme: of.id })}
    >
      <span class="theme-sky">
        <SkyPicture theme={of} place={home.value} minute={CARD_MINUTE} crop={CROPS[of.id]} />
        <span class="theme-tick" style={{ color: of.palette?.light.accent ?? "#c4203a" }}>
          <Icon path={TICK} size={14} box={20} stroke={3.4} />
        </span>
      </span>
      <span class="theme-name">{text(of.ne, of.en)}</span>
    </button>
  );
}

/** What a theme of one's own could look like, for those who have none. */
const EXAMPLE: Theme = themeFrom({
  id: "example",
  name: "",
  hue: 196,
  skyline: true,
  art: { picture: sampleId("changa"), x: 128, y: 232, width: 104, front: true, soft: false },
});

function OwnThemesRow() {
  const { ownThemes } = settings.value;
  const chosen = ownThemes.some((it) => it.id === theme.value.id);
  const [newest] = ownThemes;
  const shown = chosen ? theme.value : newest ? themeFrom(newest) : EXAMPLE;
  return (
    <button type="button" class="own-themes press" data-chosen={chosen} onClick={() => openOverlay("themes")}>
      <span class="own-themes-sky">
        <SkyPicture theme={shown} place={home.value} minute={CARD_MINUTE} crop={[84, 170, 150, 104]} />
      </span>
      <span class="setting-title">
        {newest ? text("आफ्नै थिम", "Your own themes") : text("आफ्नै थिम बनाउनुहोस्", "Make your own theme")}
      </span>
      <Icon path={ARROW_RIGHT} size={18} box={20} />
    </button>
  );
}

function Heading({ name, detail }: { name: string; detail: string }) {
  return (
    <p class="choice-head" aria-hidden="true">
      {name} <span>{detail}</span>
    </p>
  );
}

function ThemeChoice() {
  const name = text("थिम", "Theme");
  const drawn = THEMES.find((it) => it.id === theme.value.id);
  return (
    <>
      <Heading name={name} detail={drawn ? text(drawn.aboutNe, drawn.aboutEn) : theme.value.en} />
      <fieldset class="theme-cards">
        <legend class="hidden-label">{name}</legend>
        {THEMES.map((it) => (
          <ThemeCard key={it.id} of={it} />
        ))}
      </fieldset>
      <OwnThemesRow />
    </>
  );
}

/** Each font shows today's date in its own letters. */
function FontChoiceCards() {
  const today = todayIn(home.value, now.value);
  const nepali = digits(today.day);
  const english = String(today.adDay);
  const [big, small] = language.value === "ne" ? [nepali, english] : [english, nepali];
  const { font: chosen } = settings.value;
  const name = text("अक्षर", "Font");
  return (
    <>
      <Heading name={name} detail={FONTS[chosen].name} />
      <fieldset class="font-cards">
        <legend class="hidden-label">{name}</legend>
        {Object.entries(FONTS).map(([id, font]) => (
          <button
            key={id}
            type="button"
            class="font-card press"
            style={{ fontFamily: `${font.family}, "Anek Devanagari"` }}
            aria-label={font.name}
            aria-pressed={id === chosen}
            onClick={() => update({ font: id as Settings["font"] })}
          >
            <span class="font-sample">
              {big} <small>{small}</small>
            </span>
            <span class="font-name">{font.name}</span>
          </button>
        ))}
      </fieldset>
    </>
  );
}

function LookChoice() {
  return (
    <Segments<Look>
      label={text("उज्यालो वा अँध्यारो", "Light or dark")}
      value={settings.value.look}
      options={[
        ["auto", text("फोनजस्तै", "Auto")],
        ["light", text("उज्यालो", "Light")],
        ["dark", text("अँध्यारो", "Dark")],
      ]}
      onPick={setLook}
    />
  );
}

function SegmentRow<T extends string>(props: Parameters<typeof Segments<T>>[0]) {
  return (
    <div class="segment-row">
      <span class="setting-title" aria-hidden="true">
        {props.label}
      </span>
      <Segments {...props} />
    </div>
  );
}

function LinkRow({ title, detail, icon, onClick }: LinkRowProps) {
  return (
    <button type="button" class="setting-row press" onClick={onClick}>
      {icon && (
        <span class="setting-icon">
          <Icon path={icon} />
        </span>
      )}
      <span class="setting-words">
        <span class="setting-title">{title}</span>
        <span class="setting-detail">{detail}</span>
      </span>
      <Icon path={ARROW_RIGHT} size={18} box={20} />
    </button>
  );
}

function RepositoryRow() {
  return (
    <a class="setting-row press" href={REPOSITORY} target="_blank" rel="noreferrer">
      <span class="setting-icon">
        <GitHubMark />
      </span>
      <span class="setting-words">
        <span class="setting-title">GitHub</span>
        <span class="setting-detail">{text("पात्रोको कोड र डाउनलोड", "Patro’s code and downloads")}</span>
      </span>
      <Icon path={ARROW_RIGHT} size={18} box={20} />
    </a>
  );
}

interface LinkRowProps {
  title: string;
  detail: string;
  icon?: string;
  onClick: () => void;
}

function TimeAndLanguage() {
  const { openWithOther } = settings.value;
  return (
    <Group title={text("समय र भाषा", "Time and language")}>
      {other.value && (
        <Switch
          setting="showSecondClock"
          title={text("दोस्रो घडी", "Second clock")}
          detail={text("अर्को ठाउँको समय माथि देखाउने", "Another place’s time at the top")}
        />
      )}
      <SegmentRow<Language>
        label={text("भाषा", "Language")}
        value={language.value}
        options={[
          ["ne", "नेपाली"],
          ["en", "English"],
        ]}
        onPick={(to) => {
          if (to !== language.value) setLanguage(to);
        }}
      />
      {other.value && (
        <SegmentRow<"home" | "other">
          label={text("खोल्दा देखिने ठाउँ", "Open with")}
          value={openWithOther ? "other" : "home"}
          options={[
            ["home", placeName(home.value)],
            ["other", placeName(other.value)],
          ]}
          onPick={(to) => {
            if ((to === "other") !== openWithOther) setOpenWithOther(to === "other");
          }}
        />
      )}
      <LinkRow
        title={text("ठाउँहरू", "Places")}
        detail={text("विश्व समयमा देखिने ठाउँ", "Places in World time")}
        onClick={() => openOverlay("places")}
      />
    </Group>
  );
}

export function SettingsPanel() {
  return (
    <>
      <div class="preview-stay">
        <WeekPreview />
      </div>
      <AccountCard />
      <Group title={text("रङ र अक्षर", "Theme and font")}>
        <ThemeChoice />
        <FontChoiceCards />
        <LookChoice />
      </Group>
      <Group title={text("पात्रोमा देखिने", "Shown in the calendar")}>
        <Switch
          setting="showTithi"
          title={text("तिथि", "Tithi")}
          detail={text("सप्तमी, अष्टमी, एकादशी र चन्द्रमा", "Saptami, Ashtami, Ekadashi and the moon")}
        />
        <Switch
          setting="showHolidays"
          title={text("चाडपर्व र बिदा", "Festivals and holidays")}
          detail={text("रातो रङ र पर्वको नाम", "Red days and festival names")}
        />
        {/* Each language offers the other one's date. */}
        <Switch
          setting="showSecondDate"
          title={text("अङ्ग्रेजी मिति", "Nepali date")}
          detail={text("नेपाली मितिको छेउमा", "Beside the English date")}
        />
      </Group>
      <TimeAndLanguage />
      <Group title={text("पात्रोबारे", "About Patro")}>
        <LinkRow
          icon={PLANE}
          title={text("साथीलाई पठाउनुहोस्", "Share with a friend")}
          detail={text("आजको पाना र पात्रोको लिङ्क", "Today’s page, with a link to Patro")}
          onClick={() => openOverlay("share")}
        />
        <LinkRow
          icon={DEVICES}
          title={text("अरू उपकरणमा पात्रो", "Patro on your other devices")}
          detail={text("फोन, Mac, वेब। राख्ने तरिका हेर्नुहोस्", "Phone, Mac or web. See how to add it")}
          onClick={() => openOverlay("devices")}
        />
        <LinkRow
          icon={HEART}
          title={text("यो पात्रो सबैको हो", "Patro is open source")}
          detail={text("खुला स्रोत। तपाईं पनि बनाउन सक्नुहुन्छ", "Why it matters, and how to help")}
          onClick={() => openOverlay("source")}
        />
        <RepositoryRow />
        <LinkRow
          icon={INFO}
          title={text("मिति कत्तिको पक्का छ?", "How sure are the dates?")}
          detail={text("कहाँ फरक पर्न सक्छ, हेर्नुहोस्", "What can differ, and why")}
          onClick={() => openOverlay("dates")}
        />
        <LinkRow
          icon={SPEECH}
          title={text("सुझाव पठाउनुहोस्", "Send feedback")}
          detail={text("गल्ती देख्नुभयो वा केही चाहियो?", "Spotted a mistake, or want something?")}
          onClick={() => giveFeedback("idea")}
        />
      </Group>
    </>
  );
}
