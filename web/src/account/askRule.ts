export interface Asking {
  /** The day the app was first used, as a day number. */
  readonly since: number;
  /** How often Settings was closed with something changed. */
  readonly changes: number;
  readonly answered: boolean;
}

export const isTimeToAsk = ({ since, changes, answered }: Asking, today: number) =>
  !answered && changes >= 2 && today > since;
