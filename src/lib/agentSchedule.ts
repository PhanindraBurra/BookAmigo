export interface TimeInterval {
  start: Date;
  end: Date;
}

export function intervalsOverlap(a: TimeInterval, b: TimeInterval): boolean {
  return a.start.getTime() < b.end.getTime() && b.start.getTime() < a.end.getTime();
}

export function isWithinInterval(candidate: TimeInterval, container: TimeInterval): boolean {
  return (
    candidate.start.getTime() >= container.start.getTime() &&
    candidate.end.getTime() <= container.end.getTime()
  );
}

export function hasScheduleConflict(
  candidate: TimeInterval,
  blockedIntervals: TimeInterval[]
): boolean {
  return blockedIntervals.some((blocked) => intervalsOverlap(candidate, blocked));
}

export const agentSchedule = {
  intervalsOverlap,
  isWithinInterval,
  hasScheduleConflict,
};
