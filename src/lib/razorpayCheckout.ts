import { getPublicEnv } from './env';

export interface RazorpayCheckoutOptions {
  key: string;
  orderId: string;
  amountPaise: number;
  currency: 'INR';
  name: string;
  description: string;
}

export function buildRazorpayCheckoutConfig(params: {
  orderId: string;
  amountPaise: number;
  description: string;
}): RazorpayCheckoutOptions {
  const { NEXT_PUBLIC_RAZORPAY_KEY_ID } = getPublicEnv();
  if (!NEXT_PUBLIC_RAZORPAY_KEY_ID) {
    throw new Error('NEXT_PUBLIC_RAZORPAY_KEY_ID is not configured.');
  }
  return {
    key: NEXT_PUBLIC_RAZORPAY_KEY_ID,
    orderId: params.orderId,
    amountPaise: params.amountPaise,
    currency: 'INR',
    name: 'BookAmigo',
    description: params.description,
  };
}

export async function openRazorpayCheckout(
  options: RazorpayCheckoutOptions
): Promise<{ status: 'UNAVAILABLE'; message: string }> {
  void options;
  return {
    status: 'UNAVAILABLE',
    message: 'Razorpay browser checkout SDK is not loaded in this environment.',
  };
}
