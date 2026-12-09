/** Compatibility contract for legacy web imports; native mobile adapters perform Phone Auth. */
export interface ConfirmationResult {
  verificationId: string;
}

export async function sendPhoneCode(_phone: string): Promise<ConfirmationResult> {
  throw new Error('Use the native Firebase Phone Auth adapter.');
}

export async function confirmPhoneCode(_result: ConfirmationResult, _code: string): Promise<string> {
  throw new Error('Use the native Firebase Phone Auth adapter.');
}

export function phoneAuthErrorMessage(err: unknown): string {
  return err instanceof Error ? err.message : 'Phone authentication is unavailable.';
}

export async function verifyFirebasePhoneToken(): Promise<never> {
  throw new Error('Use the authenticated native Firebase ID token with the BookAmigo OTP API.');
}
