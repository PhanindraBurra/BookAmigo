import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('WP9: booking chat authorization and message validation', async () => {
  const { assertCanAccessBookingChat, validateChatMessageBody } = await import('../../src/lib/chatGuards.ts');

  assert.doesNotThrow(() =>
    assertCanAccessBookingChat({ session: { sub: 'c1', role: 'CUSTOMER' }, customerId: 'c1', assignedAgentUserId: 'p1' })
  );
  assert.throws(() =>
    assertCanAccessBookingChat({ session: { sub: 'c2', role: 'CUSTOMER' }, customerId: 'c1', assignedAgentUserId: 'p1' })
  );
  assert.equal(validateChatMessageBody('  Hello  '), 'Hello');
  assert.throws(() => validateChatMessageBody('   '));
});

test('WP9: location tracking privacy and lifecycle', async () => {
  const { assertCanPublishAgentLocation, assertCanViewBookingLocation } = await import('../../src/lib/locationTracking.ts');

  assert.doesNotThrow(() =>
    assertCanPublishAgentLocation({
      session: { sub: 'p1', role: 'AGENT', agentStatus: 'APPROVED' },
      assignedAgentUserId: 'p1',
      bookingStatus: 'IN_PROGRESS',
      lat: 17.0005,
      lng: 81.804,
    })
  );
  assert.throws(() =>
    assertCanPublishAgentLocation({
      session: { sub: 'p1', role: 'AGENT', agentStatus: 'APPROVED' },
      assignedAgentUserId: 'p1',
      bookingStatus: 'COMPLETED',
      lat: 17.0005,
      lng: 81.804,
    })
  );
  assert.throws(() =>
    assertCanViewBookingLocation({
      session: { sub: 'c2', role: 'CUSTOMER' },
      customerId: 'c1',
      bookingStatus: 'IN_PROGRESS',
    })
  );
});

test('WP9: FCM device token ownership and native Firebase Auth boundary', async () => {
  const { assertCanRegisterDeviceToken } = await import('../../src/lib/notifications.ts');
  const { verifyFirebasePhoneToken } = await import('../../src/lib/firebasePhoneAuth.ts');

  assert.throws(() =>
    assertCanRegisterDeviceToken({
      session: { sub: 'u2', role: 'CUSTOMER' },
      targetUserId: 'u1',
      token: 'valid-fcm-token-12345',
      platform: 'ANDROID',
    })
  );
  await assert.rejects(() => verifyFirebasePhoneToken(), /native Firebase ID token/);
});

test('WP9: notification preferences suppress optional categories but never security', async () => {
  const { isNotificationAllowed } = await import('../../src/lib/notificationPolicy.ts');
  assert.equal(isNotificationAllowed('BOOKING', { bookingUpdates: false }), false);
  assert.equal(isNotificationAllowed('CHAT', { chatMessages: false }), false);
  assert.equal(isNotificationAllowed('MARKETING', { marketing: false }), false);
  assert.equal(isNotificationAllowed('SECURITY', { bookingUpdates: false, chatMessages: false, marketing: false }), true);
  assert.equal(isNotificationAllowed('BOOKING', null), true);
});

test('WP9: mobile realtime transport requires authorized server config and uses Supabase WebSocket join', () => {
  const route = fs.readFileSync('src/app/api/v1/realtime/config/route.ts', 'utf8');
  const client = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/network/BookAmigoApiClient.kt', 'utf8');
  assert.match(route, /requireApiAuth/);
  assert.match(route, /NEXT_PUBLIC_SUPABASE_ANON_KEY/);
  assert.match(route, /SUPABASE_JWT_SECRET/);
  assert.match(route, /setSubject\(auth\.session\.userId\)/);
  assert.match(client, /ktor\.client\.plugins\.websocket/);
  assert.match(client, /phx_join/);
  assert.match(client, /access_token/);
  assert.match(client, /phx_reply/);
  assert.match(client, /heartbeat/);
  assert.match(client, /withTimeout\(240_000\)/);
});

test('Security: Realtime RLS isolates booking participants and OTP fixture is debug-only', () => {
  const rls = fs.readFileSync('prisma/migrations/0005_realtime_rls/migration.sql', 'utf8');
  const activity = fs.readFileSync('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt', 'utf8');
  assert.match(rls, /TO authenticated/);
  assert.match(rls, /b\."customerId"/);
  assert.match(rls, /ap\."userId"/);
  assert.match(rls, /realtime\.topic\(\) LIKE 'booking:%'/);
  assert.match(activity, /isDebuggable && intent\.getBooleanExtra\("BOOKAMIGO_OTP_FIXTURE", false\)/);
  assert.match(activity, /Fixture does not authenticate/);
});
