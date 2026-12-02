import test from 'node:test';
import assert from 'node:assert/strict';

test('money: formatINR and paise conversions', async () => {
  const { toPaise, toRupees, formatINR } = await import('../../src/lib/money.ts');
  assert.equal(toPaise(499), 49900);
  assert.equal(toRupees(49900), 499);
  assert.match(formatINR(49900), /499/);
  assert.throws(() => toPaise(Number.NaN));
});

test('geo: Rajahmundry coordinates and haversine distance', async () => {
  const { RAJAHMUNDRY_CENTER, isValidCoordinates, haversineDistanceKm } = await import('../../src/lib/geo.ts');
  assert.equal(isValidCoordinates(RAJAHMUNDRY_CENTER.lat, RAJAHMUNDRY_CENTER.lng), true);
  assert.equal(isValidCoordinates(99, 81), false);
  assert.equal(haversineDistanceKm(RAJAHMUNDRY_CENTER, RAJAHMUNDRY_CENTER), 0);
});

test('auth: JWT sign/verify, role guards, and ownership', async () => {
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';
  const {
    signSessionToken,
    verifySessionToken,
    assertRole,
    assertOwnershipOrAdmin,
    hashPassword,
    verifyPassword,
  } = await import('../../src/lib/auth.ts');

  const hash = await hashPassword('StrongPass123!');
  assert.equal(await verifyPassword('StrongPass123!', hash), true);
  assert.equal(await verifyPassword('WrongPass', hash), false);

  const token = await signSessionToken({ sub: 'user-1', role: 'CUSTOMER' });
  const verified = await verifySessionToken(token);
  assert.equal(verified.sub, 'user-1');
  assert.equal(verified.role, 'CUSTOMER');

  assert.throws(() => assertRole(verified, ['ADMIN']), /Forbidden/);
  assert.throws(() => assertRole({ sub: 'pro-1', role: 'AGENT', agentStatus: 'PENDING' }, ['AGENT']), /not approved/);
  assert.throws(() => assertOwnershipOrAdmin(verified, 'user-2'), /ownership/);
  assert.doesNotThrow(() => assertOwnershipOrAdmin({ sub: 'admin-1', role: 'ADMIN' }, 'user-2'));
});
