import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const reviewSchema = z.object({
  rating: z.number().int().min(1).max(5),
  comment: z.string().trim().max(1000).optional(),
});

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const booking = await db.booking.findUnique({
    where: { id },
    include: { review: true },
  });

  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (booking.customerId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }
  if (booking.status !== 'COMPLETED') {
    return apiError('CONFLICT', 'Only completed bookings can be reviewed.', 409);
  }
  if (booking.review) {
    return apiError('CONFLICT', 'Booking has already been reviewed.', 409);
  }

  const body = await parseJsonBody(req, reviewSchema);
  if (!body.ok) return body.response;

  const review = await db.review.create({
    data: {
      bookingId: booking.id,
      userId: auth.session.userId,
      rating: body.data.rating,
      comment: body.data.comment ?? null,
    },
  });
  return apiOk({ review }, 201);
}
