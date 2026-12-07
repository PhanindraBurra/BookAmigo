import { NextRequest } from 'next/server';
import { apiError, apiOk } from '@/lib/api/v1';
import { db } from '@/lib/db';
import { verifyWebhookSignature } from '@/lib/razorpay';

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
    isValid = verifyWebhookSignature(rawBody, signature);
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
    where: { razorpayOrderId: orderId },
  });

  if (!existing) {
    return apiOk({ ignored: true });
  }

  // Idempotent update: do not re-process already captured payments.
  if (existing.status === 'CAPTURED' && event.event === 'payment.captured') {
    return apiOk({ idempotent: true, paymentId: existing.id });
  }

  if (event.event === 'payment.captured') {
    await db.payment.update({
      where: { id: existing.id },
      data: {
        status: 'CAPTURED',
        razorpayPaymentId: paymentId,
      },
    });
  } else if (event.event === 'payment.failed') {
    await db.payment.update({
      where: { id: existing.id },
      data: {
        status: 'FAILED',
        razorpayPaymentId: paymentId,
      },
    });
  }

  return apiOk({ processed: true, event: event.event });
}
