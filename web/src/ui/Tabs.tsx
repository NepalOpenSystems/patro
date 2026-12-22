import { goTo, isCalendar, type Screen, screen, text } from "../state.ts";
import { wide } from "./layout.ts";
import { Icon } from "./parts.tsx";
import "./Tabs.css";

const SUN =
  "M7.8 12A4.2 4.2 0 1 0 16.2 12A4.2 4.2 0 1 0 7.8 12ZM12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21" +
  "M5.6 5.6l1.1 1.1M17.3 17.3l1.1 1.1M18.4 5.6l-1.1 1.1M6.7 17.3l-1.1 1.1";
const CALENDAR =
  "M7 5H17A3.5 3.5 0 0 1 20.5 8.5V17A3.5 3.5 0 0 1 17 20.5H7A3.5 3.5 0 0 1 3.5 17V8.5A3.5 3.5 0 0 1 7 5Z" +
  "M3.5 10h17M8 2.5V6M16 2.5V6";
const CLOCK = "M3.5 12A8.5 8.5 0 1 0 20.5 12A8.5 8.5 0 1 0 3.5 12ZM12 7v5l3.3 2";
const SWAP = "M4 9h15l-4-4M20 15H5l4 4";

interface Tab {
  readonly to: Screen;
  readonly name: string;
  readonly icon: string;
}

/** The bar at the bottom of a phone, or at the top of the panel, where the month always shows and needs one tab. */
export function Tabs() {
  const all: Tab[] = [
    { to: "today", name: text("आज", "Today"), icon: SUN },
    { to: "month", name: text("महिना", "Month"), icon: CALENDAR },
    { to: "world", name: text("विश्व समय", "World"), icon: CLOCK },
    { to: "convert", name: text("रूपान्तरण", "Convert"), icon: SWAP },
  ];
  const tabs = wide.value ? all.slice(1) : all;
  const isHere = ({ to }: Tab) => to === screen.value || (wide.value && to === "month" && isCalendar.value);
  return (
    <nav
      class="tabs"
      aria-label={text("पृष्ठहरू", "Screens")}
      style={{ "--count": tabs.length, "--index": tabs.findIndex(isHere) }}
    >
      <div class="tabs-row">
        <span class="tabs-thumb" />
        {tabs.map((tab) => (
          <button
            key={tab.to}
            type="button"
            class="press"
            aria-current={isHere(tab) ? "page" : undefined}
            onClick={() => goTo(tab.to)}
          >
            <Icon path={tab.icon} />
            {tab.name}
          </button>
        ))}
      </div>
    </nav>
  );
}
