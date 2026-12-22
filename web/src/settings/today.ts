import { day as dayOf, END_DAY, FIRST_DAY, type PatroDay } from "../calendar/calendar.ts";
import { local, type Place } from "../calendar/places.ts";

/** Today in a place, or the table's nearest day when the clock is outside it. */
export function todayIn(place: Place, instant: number): PatroDay {
  const serial = Math.min(END_DAY - 1, Math.max(FIRST_DAY, local(place, instant).serial));
  const found = dayOf(serial);
  if (!found) throw new Error(`Day ${serial} is outside the calendar`);
  return found;
}
