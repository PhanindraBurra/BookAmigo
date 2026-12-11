import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { Prisma } from '@/generated/prisma';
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

  try {
    const updated = await db.$transaction(async (tx) => {
      const current = await tx.booking.findUnique({ where: { id } });
      if (!current || current.customerId !== auth.session.userId) throw new Error('BOOKING_NOT_OWNED');
      if (!RESCHEDULABLE.includes(current.status)) throw new Error('INVALID_TRANSITION');
      const duration = current.durationMins ?? 60;
      const conflict = await tx.$queryRaw<Array<{ id: string }>>(Prisma.sql`
        SELECT "id" FROM "Booking"
        WHERE "agentId" = ${current.agentId}
          AND "id" <> ${id}
          AND "status" IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','IN_PROGRESS')
          AND "scheduledAt" < ${nextDate} + make_interval(mins => ${duration})
          AND "scheduledAt" + make_interval(mins => coalesce("durationMins", 60)) > ${nextDate}
        LIMIT 1 FOR UPDATE`);
      if (conflict.length) throw new Error('SLOT_UNAVAILABLE');
      const booking = await tx.booking.update({ where: { id }, data: { scheduledAt: nextDate } });
      await tx.bookingStatusEvent.create({ data: { bookingId: id, actorId: auth.session.userId, status: current.status, note: 'Rescheduled by customer' } });
      return booking;
    }, { isolationLevel: 'Serializable' });
    return apiOk({ booking: updated });
  } catch (error) {
    const code = String(error);
    if (code.includes('SLOT_UNAVAILABLE')) return apiError('CONFLICT', 'The selected time is no longer available.', 409);
    if (code.includes('BOOKING_NOT_OWNED')) return apiError('FORBIDDEN', 'Access denied.', 403);
    if (code.includes('INVALID_TRANSITION')) return apiError('CONFLICT', 'This booking cannot be rescheduled.', 409);
    throw error;
  }
}
