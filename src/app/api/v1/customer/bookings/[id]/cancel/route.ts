import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { CANCELLABLE_STATUSES } from '@/lib/pricing';

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id } });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (booking.customerId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }
  if (!(CANCELLABLE_STATUSES as readonly string[]).includes(booking.status)) {
    return apiError('CONFLICT', `Booking in status ${booking.status} cannot be cancelled.`, 409);
  }

  const updated = await db.booking.update({
    where: { id },
    data: { status: 'CANCELLED' },
  });
  return apiOk({ booking: updated });
}
