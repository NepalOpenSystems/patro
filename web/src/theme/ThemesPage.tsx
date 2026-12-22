import type { ComponentChildren } from "preact";
import { day as dayOf } from "../calendar/calendar.ts";
import { adMonthShort, digits, MONTHS, number } from "../calendar/names.ts";
import { todayIn } from "../settings/today.ts";
import { settings, update } from "../settings.ts";
import { SkyPicture, type SkyPictureProps } from "../sky/SkyPicture.tsx";
import { closeOverlay, home, isNepali, language, now, text } from "../state.ts";
import { BackButton, Icon } from "../ui/parts.tsx";
import { say } from "../ui/Toast.tsx";
import { deleteTheme, draft, MOST_THEMES, opened, startTheme } from "./maker.ts";
import { sampleId } from "./pictures.ts";
import { ThemeEditor } from "./ThemeEditor.tsx";
import { type OwnTheme, themeFrom, themeVariables } from "./themes.ts";
import "./themes.css";

const LOCK =
  "M7 10.5V8a5 5 0 0 1 10 0v2.5M6.5 10.5h11A1.5 1.5 0 0 1 19 12v7a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 19v-7" +
  "a1.5 1.5 0 0 1 1.5-1.5z";

const EXAMPLE = themeFrom({
  id: "example",
  name: "",
  hue: 196,
  skyline: true,
  art: { picture: sampleId("changa"), x: 128, y: 232, width: 104, front: true, soft: false },
});

/** The part of the sky around the picture. */
function cropAround({ art }: OwnTheme): SkyPictureProps["crop"] {
  if (!art) return [110, 170, 170, 128];
  if (art.width > 300) return [100, 196, 220, 166];
  return [Math.max(0, Math.min(180, art.x - 105)), Math.min(196, art.y - 79), 210, 158];
}

function Tile({ of }: { of: OwnTheme }) {
  return (
    <button
      type="button"
      class="theme-tile press"
      onClick={() => {
        opened.value = of.id;
      }}
    >
      <span class="theme-tile-sky">
        <SkyPicture theme={themeFrom(of)} place={home.value} minute={545} crop={cropAround(of)} />
      </span>
      <b>{of.name}</b>
      <small>
        <Icon path={LOCK} size={14} box={24} stroke={2.2} />
        {text("तपाईं मात्र", "Only you")}
      </small>
    </button>
  );
}

function List() {
  const { ownThemes } = settings.value;
  const isFull = ownThemes.length >= MOST_THEMES;
  return (
    <div class="page themes-list">
      <div class="page-head">
        <BackButton onClick={() => closeOverlay("themes")} />
        <h2>{text("आफ्नै थिम", "Your own themes")}</h2>
      </div>
      <div class="page-scroll">
        <div class="themes-hero">
          <SkyPicture theme={EXAMPLE} place={home.value} minute={560} crop={[20, 66, 350, 298]} />
          <div>
            <h3>{text("आफ्नो आकाश, आफ्नै तस्बिर", "Your sky, your picture")}</h3>
            <p>
              {isFull
                ? text(
                    `${digits(MOST_THEMES)} थिम भइसके। नयाँ बनाउन एउटा मेटाउनुहोस्।`,
                    `You have ${MOST_THEMES} themes, which is all that fit. Delete one to make another.`,
                  )
                : text("तस्बिर राख्नुहोस्, सार्नुहोस्, नाम दिनुहोस्।", "Add a picture, place it, give it a name.")}
            </p>
          </div>
          <button type="button" class="press" disabled={isFull} onClick={() => startTheme()}>
            {text("थिम बनाउनुहोस्", "Make a theme")}
          </button>
        </div>
        {ownThemes.length > 0 && (
          <>
            <h3 class="themes-yours">{text("तपाईंका", "Yours")}</h3>
            <div class="theme-tiles">
              {ownThemes.map((it) => (
                <Tile key={it.id} of={it} />
              ))}
            </div>
          </>
        )}
      </div>
    </div>
  );
}

/** The colours of a theme for one part of the page. */
export function Toned({ of, class: name, children }: { of: OwnTheme; class: string; children: ComponentChildren }) {
  return (
    <div class={name} data-tone style={themeVariables(themeFrom(of))}>
      {children}
    </div>
  );
}

/** A small phone with the theme on it. */
function Phone({ of }: { of: OwnTheme }) {
  const today = todayIn(home.value, now.value);
  const lang = language.value;
  const nepali = <b>{digits(today.day)}</b>;
  const english = <b>{today.adDay}</b>;
  const nepaliMonth = `${MONTHS[lang][today.month]} ${number(today.year, lang)}`;
  const englishMonth = `${adMonthShort(today.adMonth)} ${today.adYear}`;
  const first = today.serial - today.weekday - 7;
  return (
    <div class="theme-phone" aria-hidden="true">
      <SkyPicture theme={themeFrom(of)} place={home.value} minute={1000} crop={[0, 0, 390, 436]} />
      <div class="theme-phone-dates">
        <span>
          {isNepali.value ? nepali : english}
          {isNepali.value ? nepaliMonth : englishMonth}
        </span>
        <span>
          {isNepali.value ? english : nepali}
          {isNepali.value ? englishMonth : nepaliMonth}
        </span>
      </div>
      <div class="theme-phone-sheet">
        <strong>{isNepali.value ? nepaliMonth : englishMonth}</strong>
        <div>
          {Array.from({ length: 21 }, (_, i) => dayOf(first + i)).map(
            (day) =>
              day && (
                <span
                  key={day.serial}
                  data-today={day.serial === today.serial}
                  data-off={day.weekday === 6 || day.holiday !== null}
                >
                  {isNepali.value ? digits(day.day) : day.adDay}
                </span>
              ),
          )}
        </div>
      </div>
    </div>
  );
}

function Card({ of }: { of: OwnTheme }) {
  const isUsed = settings.value.theme === of.id;
  return (
    <Toned of={of} class="page theme-page">
      <div class="page-head">
        <BackButton
          onClick={() => {
            opened.value = null;
          }}
        />
      </div>
      <div class="page-scroll">
        <Phone of={of} />
        <h2>{of.name}</h2>
        <p class="theme-by">
          <Icon path={LOCK} size={17} box={24} stroke={2.1} />
          {text("तपाईंले बनाएको, तपाईं मात्रका लागि", "Made by you, only for you")}
        </p>
        <button
          type="button"
          class="main-button wide-button press"
          aria-disabled={isUsed}
          onClick={() => {
            if (isUsed) return;
            update({ theme: of.id });
            say(text("थिम लाग्यो", "Theme is on"));
          }}
        >
          {isUsed ? text("यही चलिरहेको छ", "In use now") : text("यो थिम चलाउनुहोस्", "Use this theme")}
        </button>
        <div class="theme-actions">
          <button type="button" onClick={() => startTheme(of)}>
            {text("सच्याउने", "Edit")}
          </button>
          <button
            type="button"
            class="theme-delete"
            onClick={() => {
              const undo = deleteTheme(of);
              say(text("थिम हट्यो", "Theme deleted"), { name: text("फिर्ता", "Undo"), run: undo });
            }}
          >
            {text("मेटाउने", "Delete")}
          </button>
        </div>
      </div>
    </Toned>
  );
}

/** Themes of one's own: the list, the page of one, and the maker. */
export function ThemesPage() {
  const own = settings.value.ownThemes.find((it) => it.id === opened.value);
  if (draft.value) return <ThemeEditor draft={draft.value} />;
  return own ? <Card of={own} /> : <List />;
}
