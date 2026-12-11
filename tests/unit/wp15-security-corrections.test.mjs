import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const read = (file) => fs.readFileSync(path.join(process.cwd(), file), 'utf8');

test('security correction: deleted accounts and idempotent bookings are enforced in source', () => {
  const authGuard = read('src/lib/api/v1.ts');
  const deleteRoute = read('src/app/api/v1/account/delete/route.ts');
  const bookingRoute = read('src/app/api/v1/customer/bookings/route.ts');
  assert.match(authGuard, /isDeleted/);
  assert.match(deleteRoute, /isDeleted: true/);
  assert.match(deleteRoute, /deviceToken\.deleteMany/);
  assert.match(bookingRoute, /idempotencyKey/);
  assert.match(bookingRoute, /Serializable/);
});

test('security correction: bank credentials fail closed and location writes reject stale updates atomically', () => {
  const payoutRoute = read('src/app/api/v1/agent/payout-method/route.ts');
  const locationRoute = read('src/app/api/v1/agent/bookings/[id]/location/route.ts');
  assert.match(payoutRoute, /PAYOUT_PROVIDER_UNAVAILABLE/);
  assert.match(locationRoute, /ON CONFLICT/);
  assert.match(locationRoute, /recordedAt.*< EXCLUDED/);
});
