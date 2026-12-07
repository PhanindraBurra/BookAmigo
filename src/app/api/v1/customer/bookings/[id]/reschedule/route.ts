import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const rescheduleSchema = z.object({
  scheduledAt: z.string().datetime(),
});

const RESCHEDULABLE = ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED'];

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
  if (!RESCHEDULABLE.includes(booking.status)) {
    return apiError('CONFLICT', `Booking in status ${booking.status} cannot be rescheduled.`, 409);
  }

  const body = await parseJsonBody(req, rescheduleSchema);
  if (!body.ok) return body.response;

  const nextDate = new Date(body.data.scheduledAt);
  if (nextDate.getTime() <= Date.now()) {
    return apiError('VALIDATION_ERROR', 'Scheduled time must be in the future.', 400);
  }

  const updated = await db.booking.update({
    where: { id },
    data: { scheduledAt: nextDate },
  });
  return apiOk({ booking: updated });
}
