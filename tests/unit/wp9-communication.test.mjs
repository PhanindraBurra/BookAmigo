import test from 'node:test';
import assert from 'node:assert/strict';

test('WP9: booking chat authorization and message validation', async () => {
  const { assertCanAccessBookingChat, validateChatMessageBody } = await import('../../src/lib/chatActions.ts');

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

test('WP9: FCM device token ownership and Firebase Auth disabled', async () => {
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
  await assert.rejects(() => verifyFirebasePhoneToken(), /disabled/);
});
