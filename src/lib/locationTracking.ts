import { assertRole, assertOwnershipOrAdmin, type SessionPayload } from './auth';
import { isValidCoordinates } from './geo';
import type { BookingLifecycleStatus } from './services/booking.service';

const ACTIVE_TRACKING_STATUSES: BookingLifecycleStatus[] = ['ASSIGNED', 'IN_PROGRESS'];

export function assertCanPublishAgentLocation(params: {
  session: SessionPayload;
  assignedAgentUserId: string | null;
  bookingStatus: BookingLifecycleStatus;
  lat: number;
  lng: number;
}): void {
  assertRole(params.session, ['AGENT']);
  if (!params.assignedAgentUserId || params.session.sub !== params.assignedAgentUserId) {
    throw new Error('Forbidden: only the assigned professional can publish location.');
  }
  if (!ACTIVE_TRACKING_STATUSES.includes(params.bookingStatus)) {
    throw new Error('Location tracking is only active during ASSIGNED or IN_PROGRESS jobs.');
  }
  if (!isValidCoordinates(params.lat, params.lng)) {
    throw new Error('Invalid location coordinates.');
  }
}

export function assertCanViewBookingLocation(params: {
  session: SessionPayload;
  customerId: string;
  bookingStatus: BookingLifecycleStatus;
}): void {
  assertOwnershipOrAdmin(params.session, params.customerId);
  if (!ACTIVE_TRACKING_STATUSES.includes(params.bookingStatus)) {
    throw new Error('Live tracking is no longer available for this booking.');
  }
}
