/**
 * Compatibility contract for existing frontend phone-auth imports.
 * Per BookAmigo architecture: Firebase is reserved exclusively for FCM push notifications;
 * Firebase Authentication is NOT enabled without separate owner approval.
 */
export async function verifyFirebasePhoneToken(): Promise<never> {
  throw new Error(
    'Firebase Phone Authentication is disabled. Use BookAmigo server-managed authentication or obtain owner approval.'
  );
}
