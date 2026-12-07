import { createRemoteJWKSet, importPKCS8, jwtVerify, SignJWT } from 'jose';
import { getPublicEnv, getServerEnv } from './env';

const FIREBASE_JWKS_URL = new URL(
  'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com'
);

const firebaseJwks = createRemoteJWKSet(FIREBASE_JWKS_URL);

export interface VerifiedFirebaseUser {
  uid: string;
  phoneNumber: string;
  signInProvider: string;
}

export class FirebaseProviderUnavailableError extends Error {
  constructor(message = 'Firebase authentication is not configured.') {
    super(message);
    this.name = 'FirebaseProviderUnavailableError';
  }
}

export function getFirebaseProjectId(): string | null {
  const pub = getPublicEnv();
  return pub.NEXT_PUBLIC_FIREBASE_PROJECT_ID || null;
}

export function isFirebaseAdminConfigured(): boolean {
  const pub = getPublicEnv();
  const srv = getServerEnv();
  return Boolean(
    pub.NEXT_PUBLIC_FIREBASE_PROJECT_ID &&
      srv.FIREBASE_ADMIN_CLIENT_EMAIL &&
      srv.FIREBASE_ADMIN_PRIVATE_KEY
  );
}

/**
 * Verifies a Firebase Auth ID token using Google's public JWKS and strict issuer/audience checks.
 */
export async function verifyFirebaseIdToken(idToken: string): Promise<VerifiedFirebaseUser> {
  const projectId = getFirebaseProjectId();
  if (!projectId) {
    throw new FirebaseProviderUnavailableError(
      'NEXT_PUBLIC_FIREBASE_PROJECT_ID is not configured.'
    );
  }

  const { payload } = await jwtVerify(idToken, firebaseJwks, {
    issuer: `https://securetoken.google.com/${projectId}`,
    audience: projectId,
  });

  const uid = typeof payload.sub === 'string' ? payload.sub : '';
  const phoneNumber =
    typeof payload.phone_number === 'string' ? payload.phone_number : '';
  const firebaseClaim =
    payload.firebase && typeof payload.firebase === 'object'
      ? (payload.firebase as Record<string, unknown>)
      : {};
  const signInProvider =
    typeof firebaseClaim.sign_in_provider === 'string'
      ? firebaseClaim.sign_in_provider
      : 'unknown';

  if (!uid || !phoneNumber) {
    throw new Error('Firebase ID token is missing verified uid or phone_number.');
  }

  return { uid, phoneNumber, signInProvider };
}

async function getGoogleAccessToken(): Promise<string> {
  const srv = getServerEnv();
  const clientEmail = srv.FIREBASE_ADMIN_CLIENT_EMAIL;
  const rawPrivateKey = srv.FIREBASE_ADMIN_PRIVATE_KEY;

  if (!clientEmail || !rawPrivateKey) {
    throw new FirebaseProviderUnavailableError(
      'Firebase Admin service account credentials are not configured.'
    );
  }

  const privateKeyPem = rawPrivateKey.replace(/\\n/g, '\n');
  const key = await importPKCS8(privateKeyPem, 'RS256');
  const now = Math.floor(Date.now() / 1000);

  const assertion = await new SignJWT({
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
  })
    .setProtectedHeader({ alg: 'RS256', typ: 'JWT' })
    .setIssuer(clientEmail)
    .setSubject(clientEmail)
    .setAudience('https://oauth2.googleapis.com/token')
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const res = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion,
    }),
  });

  if (!res.ok) {
    throw new Error(`Google OAuth2 token exchange failed with status ${res.status}.`);
  }

  const json = (await res.json()) as { access_token?: string };
  if (!json.access_token) {
    throw new Error('Google OAuth2 response missing access_token.');
  }
  return json.access_token;
}

export interface FcmMessageInput {
  token: string;
  title: string;
  body: string;
  data?: Record<string, string>;
}

export interface FcmSendResult {
  ok: boolean;
  messageId?: string;
  reason?: 'PROVIDER_UNAVAILABLE' | 'SEND_FAILED';
}

/**
 * Sends a push notification via FCM HTTP v1 API.
 */
export async function sendFcmNotification(input: FcmMessageInput): Promise<FcmSendResult> {
  if (!isFirebaseAdminConfigured()) {
    return { ok: false, reason: 'PROVIDER_UNAVAILABLE' };
  }

  const projectId = getFirebaseProjectId()!;
  try {
    const accessToken = await getGoogleAccessToken();
    const res = await fetch(
      `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${accessToken}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          message: {
            token: input.token,
            notification: {
              title: input.title,
              body: input.body,
            },
            data: input.data ?? {},
          },
        }),
      }
    );

    if (!res.ok) {
      return { ok: false, reason: 'SEND_FAILED' };
    }

    const json = (await res.json()) as { name?: string };
    return { ok: true, messageId: json.name };
  } catch {
    return { ok: false, reason: 'SEND_FAILED' };
  }
}
