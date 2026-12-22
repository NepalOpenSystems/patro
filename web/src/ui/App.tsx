import { ConvertSheet } from "../convert/ConvertSheet.tsx";
import { CalendarSheet } from "../month/CalendarSheet.tsx";
import { PlacesPanel } from "../settings/PlacesPanel.tsx";
import { SettingsPanel } from "../settings/SettingsPanel.tsx";
import { Welcome } from "../settings/Welcome.tsx";
import { settings } from "../settings.ts";
import { Sky } from "../sky/Sky.tsx";
import { isCalendar, screen, text } from "../state.ts";
import { WorldSheet } from "../world/WorldSheet.tsx";
import { Dialog } from "./Dialog.tsx";
import { Hero } from "./Hero.tsx";
import { wide } from "./layout.ts";
import { Tabs } from "./Tabs.tsx";
import { OtherClocks, TopBar } from "./TopBar.tsx";
import "./App.css";

function Screen() {
  if (isCalendar.value) return <CalendarSheet />;
  return (
    <div class="rise" key={screen.value}>
      {screen.value === "world" ? <WorldSheet /> : <ConvertSheet />}
    </div>
  );
}

export function App() {
  return (
    <>
      <div class="app" data-screen={screen.value} data-wide={wide.value} inert={!settings.value.welcomed}>
        <header class="scene">
          <Sky />
          <TopBar />
          <Hero />
          <OtherClocks />
        </header>
        <main class="sheet">
          {wide.value && <Tabs />}
          <div class="sheet-content">
            <Screen />
          </div>
        </main>
        {!wide.value && <Tabs />}
        <Dialog name="settings" title={text("सेटिङ", "Settings")}>
          <SettingsPanel />
        </Dialog>
        <Dialog name="places" title={text("ठाउँहरू", "Places")}>
          <PlacesPanel />
        </Dialog>
      </div>
      {!settings.value.welcomed && <Welcome />}
    </>
  );
}
