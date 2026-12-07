import { requireConfiguredPolicy } from './business';
import { hasScheduleConflict, type TimeInterval } from './agentSchedule';

export interface SlotGenerationInput {
  windowStart: Date;
  windowEnd: Date;
  slotDurationMinutes: number | undefined;
  blockedIntervals: TimeInterval[];
  now?: Date;
}

export interface AvailableSlot {
  start: Date;
  end: Date;
}

/**
 * Generates informational appointment slots within an approved working window.
 * Final booking creation MUST revalidate availability inside a DB transaction.
 */
export function generateAvailableSlots(input: SlotGenerationInput): AvailableSlot[] {
  const duration = requireConfiguredPolicy(input.slotDurationMinutes, 'slotDurationMinutes');
  if (!Number.isInteger(duration) || duration <= 0) {
    throw new Error('slotDurationMinutes must be a positive integer.');
  }
  if (input.windowEnd.getTime() <= input.windowStart.getTime()) {
    throw new Error('windowEnd must be after windowStart.');
  }

  const nowMs = (input.now ?? new Date()).getTime();
  const stepMs = duration * 60_000;
  const slots: AvailableSlot[] = [];

  for (let cursor = input.windowStart.getTime(); cursor + stepMs <= input.windowEnd.getTime(); cursor += stepMs) {
    if (cursor <= nowMs) continue;
    const candidate: TimeInterval = {
      start: new Date(cursor),
      end: new Date(cursor + stepMs),
    };
    if (!hasScheduleConflict(candidate, input.blockedIntervals)) {
      slots.push(candidate);
    }
  }
  return slots;
}

export const availableSlots = generateAvailableSlots;
