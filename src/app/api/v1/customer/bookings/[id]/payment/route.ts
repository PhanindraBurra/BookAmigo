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
    select: { customerId: true, payments: true },
  });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (booking.customerId !== auth.session.userId) return apiError('FORBIDDEN', 'Access denied.', 403);

  const payment = selectVerifiedOrLatestPayment(booking.payments);
  const providerConfigured = Boolean(process.env.NEXT_PUBLIC_RAZORPAY_KEY_ID && process.env.RAZORPAY_KEY_SECRET);
  return apiOk({
    payment: payment
      ? { id: payment.id, status: payment.status, amount: payment.amount, createdAt: payment.createdAt }
      : null,
    retryable: payment?.status === 'FAILED' && providerConfigured,
    providerConfigured,
  });
}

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
