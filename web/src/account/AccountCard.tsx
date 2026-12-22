import { day as dayOf } from "../calendar/calendar.ts";
import { adMonthShort, digits, MONTHS } from "../calendar/names.ts";
import { local } from "../calendar/places.ts";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { home, isNepali, now, openOverlay, text, theme } from "../state.ts";
import { ARROW_RIGHT, Icon, TICK } from "../ui/parts.tsx";
import { account } from "./account.ts";
import "./account.css";

/** Today's date on three small screens. */
export function ThreeScreens() {
  const today = dayOf(local(home.value, now.value).serial);
  if (!today) return null;
  const day = isNepali.value ? digits(today.day) : today.adDay;
  const month = isNepali.value ? MONTHS.ne[today.month] : adMonthShort(today.adMonth);
  return (
    <span class="three-screens" aria-hidden="true">
      {["phone", "computer", "tablet"].map((it) => (
        <span key={it} data-kind={it}>
          <b>{day}</b>
          {month}
        </span>
      ))}
    </span>
  );
}

/** The first thing in Settings: an account to have, or the one there is. */
export function AccountCard() {
  const open = () => openOverlay("account");
  if (account.value) {
    return (
      <button type="button" class="account-row press" onClick={open}>
        <InSync />
        <Icon path={ARROW_RIGHT} size={18} box={20} />
      </button>
    );
  }
  return (
    <section class="account-card">
      <div class="account-sky">
        <SkyPicture theme={theme.value} place={home.value} minute={470} crop={[0, 116, 390, 222]} />
        <h3>{text("पात्रो सबैतिर लैजानुहोस्", "Take Patro everywhere")}</h3>
        <p>
          {text(
            "खाता खोल्नुहोस्। थिम, ठाउँ र सेटिङ हरेक फोन, Mac र ब्राउजरमा आफैँ पुग्छ।",
            "Sign up and your theme, places and settings follow you to every phone, Mac and browser.",
          )}
        </p>
        <ThreeScreens />
      </div>
      <button type="button" class="main-button wide-button press" onClick={open}>
        {text("निःशुल्क खाता खोल्नुहोस्", "Sign up free")}
      </button>
    </section>
  );
}

function InSync() {
  return (
    <>
      <span class="account-tick">
        <Icon path={TICK} size={24} box={20} stroke={2.4} />
      </span>
      <span class="account-words">
        <b>{text("तपाईंका उपकरण जोडिएका छन्", "Your devices are in sync")}</b>
        <span>{account.value?.email}</span>
      </span>
    </>
  );
}

/** The foot of the devices page. */
export function SignUpBar() {
  return (
    <div class="sign-up-bar">
      {account.value ? (
        <div class="account-row">
          <InSync />
        </div>
      ) : (
        <>
          <p>{text("एउटा खाता, हरेक उपकरणमा तपाईंकै पात्रो", "One account, and every device is set up your way")}</p>
          <button type="button" class="main-button wide-button press" onClick={() => openOverlay("account")}>
            {text("निःशुल्क खाता खोल्नुहोस्", "Sign up free")}
          </button>
        </>
      )}
    </div>
  );
}
