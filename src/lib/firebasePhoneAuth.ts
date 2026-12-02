/**
 * Compatibility contract for existing frontend phone-auth imports.
 * Per BookAmigo architecture: Firebase is reserved exclusively for FCM push notifications;
 * Firebase Authentication is NOT enabled without separate owner approval.
 */
export interface ConfirmationResult {
  verificationId: string;
}

export async function sendPhoneCode(_phone: string): Promise<ConfirmationResult> {
  throw new Error('Firebase Phone Authentication is disabled.');
}

export async function confirmPhoneCode(_result: ConfirmationResult, _code: string): Promise<string> {
  throw new Error('Firebase Phone Authentication is disabled.');
}

export function phoneAuthErrorMessage(err: unknown): string {
  return err instanceof Error ? err.message : 'Phone authentication is unavailable.';
}

export async function verifyFirebasePhoneToken(): Promise<never> {
  throw new Error(
    'Firebase Phone Authentication is disabled. Use BookAmigo server-managed authentication or obtain owner approval.'
  );
}
