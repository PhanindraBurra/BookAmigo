import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { selectVerifiedOrLatestPayment } from '@/lib/razorpay';

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const booking = await db.booking.findUnique({
    where: { id },
    include: {
      service: true,
      agent: { select: { id: true, name: true } },
      address: true,
      payments: { include: { refunds: true } },
      statusEvents: { orderBy: { createdAt: 'asc' } },
      review: true,
    },
  });

  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (booking.customerId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }

  const activePayment = selectVerifiedOrLatestPayment(booking.payments);
  return apiOk({ booking, activePayment });
}
