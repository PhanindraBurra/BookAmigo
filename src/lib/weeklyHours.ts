export const WEEKDAY_SHORT = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'] as const;

export interface WeeklyHourEntry {
  dayOfWeek: number; // 0 = Sunday .. 6 = Saturday
  startTime: string; // HH:mm
  endTime: string;   // HH:mm
  isClosed: boolean;
}

const TIME_RE = /^([01]\d|2[0-3]):([0-5]\d)$/;

export function parseTimeToMinutes(hhmm: string): number {
  const match = TIME_RE.exec(hhmm);
  if (!match) {
    throw new Error(`Invalid time format "${hhmm}". Expected HH:mm.`);
  }
  return Number(match[1]) * 60 + Number(match[2]);
}

export function validateWeeklyHourEntry(entry: WeeklyHourEntry): WeeklyHourEntry {
  if (!Number.isInteger(entry.dayOfWeek) || entry.dayOfWeek < 0 || entry.dayOfWeek > 6) {
    throw new Error('dayOfWeek must be an integer between 0 and 6.');
  }
  if (entry.isClosed) {
    return entry;
  }
  const start = parseTimeToMinutes(entry.startTime);
  const end = parseTimeToMinutes(entry.endTime);
  if (end <= start) {
    throw new Error('endTime must be after startTime.');
  }
  return entry;
}

export function daysFromRows(rows: WeeklyHourEntry[]): number[] {
  return rows.filter((r) => !r.isClosed).map((r) => r.dayOfWeek);
}

export function describeWeek(rows: WeeklyHourEntry[]): string {
  const open = rows.filter((r) => !r.isClosed);
  if (open.length === 0) return 'Closed';
  return `${open.length} days/week`;
}
