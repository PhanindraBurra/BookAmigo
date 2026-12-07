import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, requireApiAuth } from '@/lib/api/v1';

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

  if (!process.env.RAZORPAY_KEY_ID || !process.env.RAZORPAY_KEY_SECRET) {
    return apiError(
      'PROVIDER_UNAVAILABLE',
      'Online payment provider is not configured in this environment.',
      503
    );
  }

  return apiError(
    'PROVIDER_UNAVAILABLE',
    'Razorpay order creation requires live sandbox credentials.',
    503
  );
}
