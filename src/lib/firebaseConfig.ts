import { getPublicEnv } from './env';

export interface FirebasePublicConfig {
  apiKey: string;
  authDomain: string;
  projectId: string;
}

/** Public Firebase configuration. Never includes Firebase Admin private keys. */
export function getFirebasePublicConfig(): FirebasePublicConfig {
  const env = getPublicEnv();
  return {
    apiKey: env.NEXT_PUBLIC_FIREBASE_API_KEY ?? '',
    authDomain: env.NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN ?? '',
    projectId: env.NEXT_PUBLIC_FIREBASE_PROJECT_ID ?? '',
  };
}

export function isFirebasePhoneAuthEnabled(): boolean {
  const config = getFirebasePublicConfig();
  return Boolean(config.apiKey && config.authDomain && config.projectId);
}
