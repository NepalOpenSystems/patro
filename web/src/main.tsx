import { render } from "preact";
import "./fonts.css";
import "./styles.css";
import "./ui/look.ts";
import { startClock } from "./state.ts";
import { App } from "./ui/App.tsx";

startClock();
render(<App />, document.body);
