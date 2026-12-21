import { NextRequest } from 'next/server';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { assertCanViewBookingLocation } from '@/lib/locationTracking';

const activeStatuses = new Set(['ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS']);

export async function GET(req: NextRequest, context: { params: Promise<{ id: string }> }) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;
  const { id } = await context.params;
  const booking = await (await import('@/lib/db')).db.booking.findUnique({
    where: { id },
    select: { customerId: true, status: true, liveLocation: { select: { latitude: true, longitude: true, recordedAt: true } } },
  });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  try {
    assertCanViewBookingLocation({ session: auth.session, customerId: booking.customerId, bookingStatus: booking.status });
  } catch { return apiError('FORBIDDEN', 'Live tracking is not available for this booking.', 403); }
  const location = booking.liveLocation;
  const fresh = location ? Date.now() - location.recordedAt.getTime() <= 2 * 60_000 : false;
  return apiOk({ location: fresh ? location : null, lastUpdated: location?.recordedAt ?? null, available: Boolean(location && fresh), active: activeStatuses.has(booking.status) });
}
