import crypto from 'node:crypto';
import { requireServerSecret } from './env';
import { assertValidPaise } from './money';

export type PaymentLifecycleStatus = 'PENDING' | 'PAID' | 'FAILED' | 'REFUNDED';

const ALLOWED_PAYMENT_TRANSITIONS: Record<PaymentLifecycleStatus, PaymentLifecycleStatus[]> = {
  PENDING: ['PAID', 'FAILED'],
  PAID: ['REFUNDED'],
  FAILED: [],
  REFUNDED: [],
};

export function assertValidPaymentTransition(
  current: PaymentLifecycleStatus,
  next: PaymentLifecycleStatus
): void {
  if (!ALLOWED_PAYMENT_TRANSITIONS[current].includes(next)) {
    throw new Error(`Invalid payment transition: ${current} -> ${next}`);
  }
}

export function verifyRazorpayPaymentSignature(params: {
  orderId: string;
  paymentId: string;
  signature: string;
  secretOverride?: string;
}): boolean {
  if (!params.orderId || !params.paymentId || !params.signature) return false;
  const secret = params.secretOverride ?? requireServerSecret('RAZORPAY_KEY_SECRET');
  const expected = crypto
    .createHmac('sha256', secret)
    .update(`${params.orderId}|${params.paymentId}`)
    .digest('hex');

  const a = Buffer.from(expected, 'utf8');
  const b = Buffer.from(params.signature, 'utf8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

export function verifyRazorpayWebhookSignature(params: {
  rawBody: string;
  signature: string;
  webhookSecretOverride?: string;
}): boolean {
  if (!params.rawBody || !params.signature) return false;
  const secret = params.webhookSecretOverride ?? requireServerSecret('RAZORPAY_WEBHOOK_SECRET');
  const expected = crypto
    .createHmac('sha256', secret)
    .update(params.rawBody)
    .digest('hex');

  const a = Buffer.from(expected, 'utf8');
  const b = Buffer.from(params.signature, 'utf8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

export function validatePaymentOrderAmount(paise: number, currency = 'INR'): number {
  if (currency !== 'INR') {
    throw new Error(`Unsupported currency: ${currency}`);
  }
  const valid = assertValidPaise(paise, false);
  if (valid <= 0) {
    throw new Error('Payment amount must be greater than zero.');
  }
  return valid;
}

export function onlinePaymentAvailable(): boolean {
  return Boolean(process.env.NEXT_PUBLIC_RAZORPAY_KEY_ID && process.env.RAZORPAY_KEY_SECRET);
}

export interface PaymentSummaryRecord {
  id: string;
  status: string;
  amount: number;
  createdAt?: Date;
}

export function selectVerifiedOrLatestPayment<T extends PaymentSummaryRecord>(
  payments: T[] | null | undefined
): T | null {
  if (!payments || payments.length === 0) return null;
  const paid = payments.find((p) => p.status === 'PAID');
  if (paid) return paid;
  return [...payments].sort(
    (a, b) => (b.createdAt?.getTime() ?? 0) - (a.createdAt?.getTime() ?? 0)
  )[0];
}
