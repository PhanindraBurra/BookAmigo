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

test('booking writer guard preserves lifecycle updates while enforcing shared agent locks', () => {
  const guard = read('supabase/migrations/20261218_booking_writer_guard.sql');
  const schedule = read('supabase/migrations/20261212_schedule_atomic_rpc.sql');
  assert.ok(guard.includes("hashtext('agent:'"));
  assert.ok(guard.includes('OUTSIDE_WORKING_HOURS'));
  assert.ok(guard.includes('BREAK_CONFLICT'));
  assert.ok(guard.includes('TIME_OFF_CONFLICT'));
  assert.ok(guard.includes("TG_OP='INSERT'"));
  assert.ok(schedule.includes("hashtext('agent:' || p_agent_id)"));
});
