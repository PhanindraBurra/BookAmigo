import { getPublicEnv } from './env';

export interface FirebasePublicConfig {
  apiKey: string;
  authDomain: string;
  projectId: string;
}

/**
 * Public Firebase configuration for FCM push notifications only.
 * Never includes Firebase Admin private keys.
 */
export function getFirebasePublicConfig(): FirebasePublicConfig {
  const env = getPublicEnv();
  return {
    apiKey: env.NEXT_PUBLIC_FIREBASE_API_KEY ?? '',
    authDomain: env.NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN ?? '',
    projectId: env.NEXT_PUBLIC_FIREBASE_PROJECT_ID ?? '',
  };
}

export function isFirebasePhoneAuthEnabled(): boolean {
  return false; // Disabled per architecture decision D16 until separate owner approval
}
