import test from 'node:test';
import assert from 'node:assert/strict';
import {
  FirebaseProviderUnavailableError,
  isFirebaseAdminConfigured,
  sendFcmNotification,
  verifyFirebaseIdToken,
} from '../../src/lib/firebaseAdmin.ts';

test('Firebase Admin reports unconfigured and fails closed when env vars are absent', async () => {
  const prevProjectId = process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID;
  const prevEmail = process.env.FIREBASE_ADMIN_CLIENT_EMAIL;
  const prevKey = process.env.FIREBASE_ADMIN_PRIVATE_KEY;

  delete process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID;
  delete process.env.FIREBASE_ADMIN_CLIENT_EMAIL;
  delete process.env.FIREBASE_ADMIN_PRIVATE_KEY;

  try {
    assert.equal(isFirebaseAdminConfigured(), false);

    await assert.rejects(
      () => verifyFirebaseIdToken('dummy.jwt.token'),
      (err) => err instanceof FirebaseProviderUnavailableError
    );

    const fcmResult = await sendFcmNotification({
      token: 'fcm-device-token-123456',
      title: 'Booking Confirmed',
      body: 'Your booking is confirmed.',
    });
    assert.deepEqual(fcmResult, { ok: false, reason: 'PROVIDER_UNAVAILABLE' });
  } finally {
    if (prevProjectId !== undefined) process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID = prevProjectId;
    if (prevEmail !== undefined) process.env.FIREBASE_ADMIN_CLIENT_EMAIL = prevEmail;
    if (prevKey !== undefined) process.env.FIREBASE_ADMIN_PRIVATE_KEY = prevKey;
  }
});
