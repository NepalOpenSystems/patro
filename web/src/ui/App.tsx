import { DatesPanel } from "../about/DatesPanel.tsx";
import { DevicesPage } from "../about/DevicesPage.tsx";
import { SourcePage } from "../about/SourcePage.tsx";
import { AccountPanel } from "../account/AccountPanel.tsx";
import { account } from "../account/account.ts";
import { ConvertSheet } from "../convert/ConvertSheet.tsx";
import { FeedbackPanel } from "../feedback/FeedbackPanel.tsx";
import { InstallBanner } from "../install/InstallBanner.tsx";
import { CalendarSheet } from "../month/CalendarSheet.tsx";
import { PlacesPanel } from "../settings/PlacesPanel.tsx";
import { SettingsPanel } from "../settings/SettingsPanel.tsx";
import { Welcome } from "../settings/Welcome.tsx";
import { settings } from "../settings.ts";
import { SharePage } from "../share/SharePage.tsx";
import { Sky } from "../sky/Sky.tsx";
import { covered, isCalendar, screen, text, tryout } from "../state.ts";
import { endPeek } from "../theme/maker.ts";
import { ThemesPage } from "../theme/ThemesPage.tsx";
import { WorldSheet } from "../world/WorldSheet.tsx";
import { Dialog } from "./Dialog.tsx";
import { Hero } from "./Hero.tsx";
import { wide } from "./layout.ts";
import { Tabs } from "./Tabs.tsx";
import { Toast } from "./Toast.tsx";
import { OtherClocks, TopBar } from "./TopBar.tsx";
import "./App.css";

const accountTitle = () =>
  account.value ? text("तपाईंको खाता", "Your account") : text("पात्रो सबैतिर", "Patro everywhere");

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
          {wide.value && <InstallBanner />}
        </main>
        {!wide.value && <InstallBanner />}
        {!wide.value && <Tabs />}
        {/* The first-open questions have their own. */}
        {!covered.value && settings.value.welcomed && <Toast />}
        {tryout.value && !covered.value && (
          <button type="button" class="main-button peek-back press" onClick={endPeek}>
            {text("थिममा फर्कनुहोस्", "Back to the theme")}
          </button>
        )}
        <Dialog name="settings" title={text("सेटिङ", "Settings")}>
          <SettingsPanel />
        </Dialog>
        <Dialog name="themes" title={text("आफ्नै थिम", "Your own themes")} page>
          <ThemesPage />
        </Dialog>
        <Dialog name="devices" title={text("अरू उपकरणमा पात्रो", "On your other devices")} page>
          <DevicesPage />
        </Dialog>
        <Dialog name="source" title={text("यो पात्रो सबैको हो", "Patro is open source")} page>
          <SourcePage />
        </Dialog>
        <Dialog name="share" title={text("साथीलाई पठाउनुहोस्", "Share with a friend")} page>
          <SharePage />
        </Dialog>
        <Dialog name="places" title={text("ठाउँहरू", "Places")}>
          <PlacesPanel />
        </Dialog>
        <Dialog name="account" title={accountTitle()} done={text("बन्द", "Close")}>
          <AccountPanel />
        </Dialog>
        <Dialog name="dates" title={text("मिति कत्तिको पक्का छ?", "How sure are the dates?")} done={text("बन्द", "Close")}>
          <DatesPanel />
        </Dialog>
        <Dialog name="feedback" title={text("सुझाव पठाउनुहोस्", "Send feedback")} done={text("बन्द", "Close")}>
          <FeedbackPanel />
        </Dialog>
      </div>
      {!settings.value.welcomed && <Welcome />}
    </>
  );
}
