import { type Language, number, tithiName, WEEKDAYS } from "../calendar/names.ts";
import { giveFeedback } from "../feedback/feedback.ts";
import { bothDates } from "../month/ahead.ts";
import { settings } from "../settings.ts";
import { convertToday, day, goTo, language, text, todaySerial } from "../state.ts";
import { MoonIcon, PillButton } from "../ui/parts.tsx";
import { dropHand, Wheel } from "./Wheel.tsx";
import { distance, type Field } from "./wheels.ts";
import "./convert.css";

function WheelGroup({ title, wheels, lang }: { title: string; wheels: [Field, string][]; lang: Language }) {
  return (
    <fieldset class="wheel-group">
      <legend class="hidden-label">{title}</legend>
      <p aria-hidden="true">{title}</p>
      <div class="wheels">
        {wheels.map(([field, name]) => (
          <Wheel key={field} field={field} name={name} day={day.value} lang={lang} />
        ))}
      </div>
    </fieldset>
  );
}

/** The government publishes the calendar one year ahead. Later years are worked out. */
const LAST_OFFICIAL_YEAR = 2083;

/** The weekday, how far the date is from today, and its tithi. */
function Summary() {
  const shown = day.value;
  const lang = language.value;
  const nepali = WEEKDAYS.ne[shown.weekday];
  const english = WEEKDAYS.en[shown.weekday];
  const week = lang === "en" ? english : settings.value.showSecondDate ? `${nepali}, ${english}` : nepali;
  return (
    <div class="convert-summary" aria-live="polite">
      <div>
        <p class="convert-week">{week}</p>
        <p class="convert-distance">{distance(shown.serial - todaySerial.value, lang)}</p>
      </div>
      {settings.value.showTithi && (
        <p class="convert-tithi">
          <MoonIcon elongation={shown.tithi.elongation} size={34} />
          {tithiName(shown.tithi.index, lang)}
        </p>
      )}
    </div>
  );
}

/** Asks for corrections right where the calendar is least sure. */
function Forecast() {
  const shown = day.value;
  const lang = language.value;
  return (
    <button
      type="button"
      class="convert-forecast"
      onClick={() => giveFeedback("date", `${bothDates(shown, lang, true)} ${number(shown.adYear, lang)}`)}
    >
      {text("आधिकारिक पात्रो नआउँदासम्म यो अनुमान हो।", "A forecast until the official calendar is out.")}{" "}
      <b>{text("मिलेन?", "Looks wrong?")}</b>
    </button>
  );
}

/** Six wheels, three Nepali and three English, all showing the one chosen date. */
export function ConvertSheet() {
  const lang = language.value;
  const nepali = (
    <WheelGroup
      key="bs"
      lang={lang}
      title={text("नेपाली मिति (वि.सं.)", "Nepali date (BS)")}
      wheels={[
        ["bsDay", text("नेपाली गते", "Nepali day")],
        ["bsMonth", text("नेपाली महिना", "Nepali month")],
        ["bsYear", text("नेपाली साल", "Nepali year")],
      ]}
    />
  );
  const english = (
    <WheelGroup
      key="ad"
      lang={lang}
      title={text("अङ्ग्रेजी मिति (ई.सं.)", "English date (AD)")}
      wheels={[
        ["adDay", text("अङ्ग्रेजी मितिको दिन", "English day")],
        ["adMonth", text("अङ्ग्रेजी महिना", "English month")],
        ["adYear", text("अङ्ग्रेजी मितिको साल", "English year")],
      ]}
    />
  );
  return (
    <div class="convert">
      <div class="convert-page">
        <div class="screen-head">
          <h2>{text("मिति रूपान्तरण", "Date converter")}</h2>
          <PillButton
            onClick={() => {
              dropHand();
              convertToday();
            }}
          >
            {text("आज", "Today")}
          </PillButton>
        </div>
        {lang === "ne" ? [nepali, english] : [english, nepali]}
        <Summary />
        <button type="button" class="convert-see press" onClick={() => goTo("month")}>
          {text("पात्रोमा हेर्नुहोस्", "See in calendar")}
        </button>
        {day.value.year > LAST_OFFICIAL_YEAR && <Forecast />}
      </div>
    </div>
  );
}
