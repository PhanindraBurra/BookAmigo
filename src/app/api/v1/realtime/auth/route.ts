import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { db } from '@/lib/db';
import { bookingRealtimeChannel } from '@/lib/supabaseRealtime';

const realtimeAuthSchema = z.object({
  bookingId: z.string().min(1),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, realtimeAuthSchema);
  if (!body.ok) return body.response;

  const booking = await db.booking.findUnique({
    where: { id: body.data.bookingId },
    select: {
      id: true,
      customerId: true,
      agent: { select: { userId: true } },
    },
  });

  if (!booking) {
    return apiError('NOT_FOUND', 'Booking not found.', 404);
  }

  const isParticipant =
    booking.customerId === auth.session.userId ||
    booking.agent?.userId === auth.session.userId ||
    auth.session.role === 'ADMIN';

  if (!isParticipant) {
    return apiError(
      'FORBIDDEN',
      'You are not authorized to subscribe to this booking channel.',
      403
    );
  }

  return apiOk({
    authorized: true,
    channel: bookingRealtimeChannel(booking.id),
  });
}
