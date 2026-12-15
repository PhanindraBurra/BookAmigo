import { NextRequest } from 'next/server';
import { apiError, apiOk } from '@/lib/api/v1';
import { db } from '@/lib/db';
import { verifyRazorpayWebhookSignature } from '@/lib/razorpay';
import { assignNearestEligibleAgent } from '@/lib/bookingDispatch';

export async function POST(req: NextRequest) {
  const signature = req.headers.get('x-razorpay-signature');
  if (!signature) {
    return apiError('UNAUTHORIZED', 'Missing Razorpay webhook signature.', 401);
  }

  const rawBody = await req.text();
  if (!rawBody) {
    return apiError('VALIDATION_ERROR', 'Empty webhook payload.', 400);
  }

  let isValid = false;
  try {
    isValid = verifyRazorpayWebhookSignature({ rawBody, signature });
  } catch {
    return apiError(
      'PROVIDER_UNAVAILABLE',
      'Razorpay webhook secret is not configured.',
      503
    );
  }

  if (!isValid) {
    return apiError('UNAUTHORIZED', 'Invalid Razorpay webhook signature.', 401);
  }

  const event = JSON.parse(rawBody) as {
    event?: string;
    payload?: {
      payment?: {
        entity?: {
          id?: string;
          order_id?: string;
          status?: string;
        };
      };
    };
  };

  const paymentEntity = event.payload?.payment?.entity;
  const orderId = paymentEntity?.order_id;
  const paymentId = paymentEntity?.id;

  if (!orderId || !paymentId) {
    return apiOk({ ignored: true });
  }

  const existing = await db.payment.findFirst({
    where: { providerOrderId: orderId },
  });

  if (!existing) {
    return apiOk({ ignored: true });
  }

  // Idempotent update: do not re-process already paid payments.
  if (existing.status === 'PAID' && event.event === 'payment.captured') {
    return apiOk({ idempotent: true, paymentId: existing.id });
  }

  if (event.event === 'payment.captured') {
    await db.payment.update({
      where: { id: existing.id },
      data: {
        status: 'PAID',
        providerPaymentId: paymentId,
      },
    });
    await db.booking.updateMany({ where: { id: existing.bookingId, status: 'PENDING_PAYMENT' }, data: { status: 'AWAITING_AGENT' } });
    try {
      await assignNearestEligibleAgent(existing.bookingId);
    } catch (error) {
      // Payment remains authoritative; the scheduled expiry/dispatch worker retries assignment.
      console.error('BOOKING_DISPATCH_PENDING', { bookingId: existing.bookingId, error: String(error) });
    }
  } else if (event.event === 'payment.failed') {
    await db.payment.update({
      where: { id: existing.id },
      data: {
        status: 'FAILED',
        providerPaymentId: paymentId,
      },
    });
  }

  return apiOk({ processed: true, event: event.event });
}
