import { assertValidPaise } from '../money';
import { assertActiveSession, assertOwnershipOrAdmin, assertRole, type SessionPayload } from '../auth';

export type BookingLifecycleStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'DISPUTED';

const ALLOWED_TRANSITIONS: Record<BookingLifecycleStatus, BookingLifecycleStatus[]> = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['ASSIGNED', 'CANCELLED'],
  ASSIGNED: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['COMPLETED', 'DISPUTED'],
  COMPLETED: ['DISPUTED'],
  CANCELLED: [],
  DISPUTED: ['COMPLETED', 'CANCELLED'],
};

export function assertValidBookingTransition(
  current: BookingLifecycleStatus,
  next: BookingLifecycleStatus
): void {
  if (!ALLOWED_TRANSITIONS[current].includes(next)) {
    throw new Error(`Invalid booking transition: ${current} -> ${next}`);
  }
}

export function computeAuthoritativeQuotePaise(params: {
  serviceBasePricePaise: number;
  clientSubmittedPaise?: number;
}): number {
  const base = assertValidPaise(params.serviceBasePricePaise, false);
  if (
    params.clientSubmittedPaise !== undefined &&
    params.clientSubmittedPaise !== base
  ) {
    throw new Error('Client-submitted price does not match authoritative service price.');
  }
  return base;
}

export function assertBookingCancelAuthorized(
  session: SessionPayload,
  customerId: string,
  currentStatus: BookingLifecycleStatus
): void {
  assertActiveSession(session);
  if (session.role !== 'ADMIN') {
    assertOwnershipOrAdmin(session, customerId);
  }
  assertValidBookingTransition(currentStatus, 'CANCELLED');
}

export function assertAgentCanStartOrCompleteJob(
  session: SessionPayload,
  assignedAgentUserId: string | null,
  currentStatus: BookingLifecycleStatus,
  nextStatus: 'IN_PROGRESS' | 'COMPLETED'
): void {
  assertRole(session, ['AGENT']);
  if (!assignedAgentUserId || session.sub !== assignedAgentUserId) {
    throw new Error('Forbidden: job is not assigned to this professional.');
  }
  assertValidBookingTransition(currentStatus, nextStatus);
}
