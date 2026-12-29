/** The ids of the devices page that a browser can be running on. */
export type Here = "iphone" | "android" | "mac" | "windows" | "linux" | "web";

/** Which device this is, from what the browser says about itself. "web" when it does not say. */
export function deviceOf(agent: string, touchPoints: number): Here {
  if (/iPhone|iPod|iPad/.test(agent)) return "iphone";
  if (/Android/.test(agent)) return "android";
  // An iPad says it is a Mac, but no Mac has a touch screen.
  if (/Macintosh/.test(agent)) return touchPoints > 1 ? "iphone" : "mac";
  if (/Windows/.test(agent)) return "windows";
  return /Linux/.test(agent) ? "linux" : "web";
}
