import { useEffect } from "preact/hooks";
import { digits } from "../calendar/names.ts";
import { DOWNLOADS } from "../links.ts";
import { todayIn } from "../settings/today.ts";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { home, isNepali, now, text, theme } from "../state.ts";
import { CROSS, Icon } from "../ui/parts.tsx";
import { dismiss, findDownloads, install, isOffered, thisDevice } from "./install.ts";
import "./install.css";

const isPhone = thisDevice === "iphone" || thisDevice === "android";
/** Mid-morning, when every theme has its brightest sky. */
const MINUTE = 545;

/** A small Patro that rises into the banner, with today's date and the chosen sky. */
function LittleDevice() {
  const today = todayIn(home.value, now.value);
  return (
    <span class="little" data-kind={isPhone ? "phone" : "wide"} aria-hidden="true">
      <span class="little-screen">
        <SkyPicture theme={theme.value} place={home.value} minute={MINUTE} crop={[84, 170, 150, 104]} />
        <b>{isNepali.value ? digits(today.day) : today.adDay}</b>
      </span>
    </span>
  );
}

function Banner() {
  useEffect(() => {
    if (thisDevice in DOWNLOADS) findDownloads();
  }, []);
  return (
    <aside class="install" aria-label={text("पात्रो राख्नुहोस्", "Install Patro")}>
      <LittleDevice />
      <p class="install-words">
        <b>
          {isPhone
            ? text("फोनमै पात्रो राख्नुहोस्", "Patro on your phone")
            : text("कम्प्युटरमै पात्रो राख्नुहोस्", "Patro on your computer")}
        </b>
        <span>{text("इन्टरनेट नहुँदा पनि खुल्छ", "Opens even offline")}</span>
      </p>
      <button type="button" class="install-button press" onClick={install}>
        {text("राख्नुहोस्", "Install")}
      </button>
      <button type="button" class="install-close press" aria-label={text("बन्द", "Close")} onClick={dismiss}>
        <Icon path={CROSS} size={18} box={20} />
      </button>
    </aside>
  );
}

/** Offers to put Patro on this device, between the calendar and the bottom bar. */
export function InstallBanner() {
  return isOffered.value ? <Banner /> : null;
}
