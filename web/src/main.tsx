import { render } from "preact";
import "./fonts.css";
import "./styles.css";
import "./ui/look.ts";
import { resumeSync } from "./account/account.ts";
import { startClock } from "./state.ts";
import { tidyPictures } from "./theme/maker.ts";
import { App } from "./ui/App.tsx";

startClock();
render(<App />, document.body);

// Later, so that the calendar shows first.
setTimeout(tidyPictures, 1000);
setTimeout(resumeSync, 300);
