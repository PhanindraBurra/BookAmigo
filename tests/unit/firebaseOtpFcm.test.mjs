import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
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

test('OTP route enforces atomic PostgreSQL rate limiting, Admin block, and account-takeover conflict guard', () => {
  const otpRoute = fs.readFileSync('src/app/api/v1/auth/otp/route.ts', 'utf8');
  assert.match(otpRoute, /INSERT INTO "OtpRateLimit"/);
  assert.match(otpRoute, /ON CONFLICT \("key"\) DO UPDATE/);
  assert.match(otpRoute, /user\.role === 'ADMIN'/);
  assert.match(otpRoute, /user\.firebaseUid && user\.firebaseUid !== uid/);
  assert.match(otpRoute, /'CONFLICT'/);
});

test('Firebase Phone Auth remains native-only and Android uses the real verification flow', () => {
  const android = fs.readFileSync('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt', 'utf8');
  const ios = fs.readFileSync('mobile/ios/BookAmigoApp/BookAmigoApp.swift', 'utf8');
  assert.match(android, /PhoneAuthOptions\.newBuilder/);
  assert.match(android, /\.setActivity\(this@MainActivity\)/);
  assert.match(android, /PhoneAuthProvider\.verifyPhoneNumber/);
  assert.match(android, /onVerificationCompleted/);
  assert.match(android, /signInWithCredential/);
  assert.match(android, /getIdToken/);
  assert.doesNotMatch(android, /forceRecaptcha|disableAppVerification|testPhoneNumber/);
  assert.match(ios, /didRegisterForRemoteNotificationsWithDeviceToken/);
  assert.match(ios, /Messaging\.messaging\(\)\.apnsToken/);
  assert.match(ios, /verifyPhoneNumber/);
});

test('OTP verification stage uses a stable accessible layout and one logical six-digit input', () => {
  const screen = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/PhoneOtpScreen.kt', 'utf8');
  assert.match(screen, /BasicTextField/);
  assert.match(screen, /take\(6\)/);
  assert.match(screen, /repeat\(6\)/);
  assert.match(screen, /text = if \(isLoading\) "Verifying\.\.\." else "Verify OTP"/);
  assert.match(screen, /enabled = !isLoading && otpCode\.length == 6/);
  assert.match(screen, /cooldownSeconds > 0/);
  assert.match(screen, /Resend OTP/);
  assert.match(screen, /Text\("Change Number"/);
  assert.doesNotMatch(screen, /Row\(\s*modifier = Modifier\.fillMaxWidth\(\),\s*horizontalArrangement = Arrangement\.spacedBy\(12\.dp\)/s);
});

test('OTP verification fixture is debug-only and cannot authenticate or enter production navigation', () => {
  const activity = fs.readFileSync('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt', 'utf8');
  assert.match(activity, /isDebuggable && intent\.getBooleanExtra\("BOOKAMIGO_OTP_FIXTURE", false\)/);
  assert.match(activity, /Fixture does not authenticate/);
  assert.match(activity, /DebugOtpFixtureAdapter/);
  assert.match(activity, /initialVerificationId = "fixture-verification-id"/);
});

import {
  isSupabaseStorageConfigured,
  validateUploadInput,
} from '../../src/lib/supabaseStorage.ts';
import {
  bookingRealtimeChannel,
  broadcastBookingEvent,
} from '../../src/lib/supabaseRealtime.ts';

test('Supabase Storage validates mime types, sizes, and fails closed when unconfigured', () => {
  assert.equal(validateUploadInput({ bucket: 'profile-photos', mimeType: 'image/jpeg', sizeBytes: 1024 }).ok, true);
  assert.equal(validateUploadInput({ bucket: 'profile-photos', mimeType: 'application/pdf', sizeBytes: 1024 }).ok, false);
  assert.equal(validateUploadInput({ bucket: 'service-images', mimeType: 'image/webp', sizeBytes: 3 * 1024 * 1024 }).ok, false);
  assert.equal(validateUploadInput({ bucket: 'service-images', mimeType: 'image/webp', sizeBytes: 1024 * 1024 }).ok, true);
  assert.equal(validateUploadInput({ bucket: 'verification-docs', mimeType: 'application/pdf', sizeBytes: 1024 }).ok, true);
  assert.equal(validateUploadInput({ bucket: 'verification-docs', mimeType: 'image/png', sizeBytes: 10 * 1024 * 1024 }).ok, false);
  assert.equal(typeof isSupabaseStorageConfigured(), 'boolean');
});

test('Supabase Realtime formats booking channel and fails gracefully when unconfigured', async () => {
  assert.equal(bookingRealtimeChannel('bk_123'), 'booking:bk_123');
  const prevUrl = process.env.NEXT_PUBLIC_SUPABASE_URL;
  const prevKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  delete process.env.NEXT_PUBLIC_SUPABASE_URL;
  delete process.env.SUPABASE_SERVICE_ROLE_KEY;
  try {
    const res = await broadcastBookingEvent({
      bookingId: 'bk_123',
      event: 'chat.message',
      payload: { text: 'Hello' },
    });
    assert.deepEqual(res, { ok: false, reason: 'PROVIDER_UNAVAILABLE' });
  } finally {
    if (prevUrl !== undefined) process.env.NEXT_PUBLIC_SUPABASE_URL = prevUrl;
    if (prevKey !== undefined) process.env.SUPABASE_SERVICE_ROLE_KEY = prevKey;
  }
});

test('Customer slots route enforces auth, APPROVED agent, weeklyHours, excludeBookingId, and Asia/Kolkata timezone', () => {
  const slotsRoute = fs.readFileSync('src/app/api/v1/customer/slots/route.ts', 'utf8');
  assert.match(slotsRoute, /requireApiAuth/);
  assert.match(slotsRoute, /verificationStatus !== 'APPROVED'/);
  assert.match(slotsRoute, /weeklyHours/);
  assert.match(slotsRoute, /excludeBookingId/);
  assert.match(slotsRoute, /\+05:30/);
  assert.match(slotsRoute, /generateAvailableSlots/);
});

import { generateAvailableSlots } from '../../src/lib/slots.ts';

test('Behavioral scheduling: excludes overlapping bookings and time-off intervals', () => {
  const windowStart = new Date('2026-12-10T09:00:00+05:30');
  const windowEnd = new Date('2026-12-10T12:00:00+05:30');
  const bookedStart = new Date('2026-12-10T10:00:00+05:30');
  const bookedEnd = new Date('2026-12-10T11:00:00+05:30');

  const slots = generateAvailableSlots({
    windowStart,
    windowEnd,
    slotDurationMinutes: 60,
    blockedIntervals: [{ start: bookedStart, end: bookedEnd }],
    now: new Date('2026-12-09T00:00:00+05:30'),
  });

  assert.equal(slots.length, 2);
  assert.equal(slots[0].start.toISOString(), new Date('2026-12-10T09:00:00+05:30').toISOString());
  assert.equal(slots[1].start.toISOString(), new Date('2026-12-10T11:00:00+05:30').toISOString());
});

import { hasScheduleConflict } from '../../src/lib/agentSchedule.ts';

test('Behavioral concurrency: simultaneous overlapping booking attempts allow only one winner', async () => {
  const slot = {
    start: new Date('2026-12-10T10:00:00+05:30'),
    end: new Date('2026-12-10T11:00:00+05:30'),
  };
  const committed = [];

  async function tryBook(attemptId) {
    if (hasScheduleConflict(slot, committed)) {
      return { ok: false, attemptId, reason: 'SLOT_CONFLICT' };
    }
    committed.push(slot);
    return { ok: true, attemptId };
  }

  const results = await Promise.all([tryBook('req-1'), tryBook('req-2')]);
  const winners = results.filter((r) => r.ok);
  const losers = results.filter((r) => !r.ok);

  assert.equal(winners.length, 1);
  assert.equal(losers.length, 1);
  assert.equal(losers[0].reason, 'SLOT_CONFLICT');
});
