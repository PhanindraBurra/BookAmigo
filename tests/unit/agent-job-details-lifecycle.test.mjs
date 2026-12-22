import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { assertValidBookingTransition } from '../../src/lib/services/booking.service.ts';

test('Booking service validates full Agent lifecycle progression and rejects skipped or reverse steps', () => {
  assertValidBookingTransition('AWAITING_AGENT', 'ACCEPTED');
  assertValidBookingTransition('ACCEPTED', 'ON_THE_WAY');
  assertValidBookingTransition('ON_THE_WAY', 'ARRIVED');
  assertValidBookingTransition('ARRIVED', 'IN_PROGRESS');
  assertValidBookingTransition('IN_PROGRESS', 'COMPLETED');

  assert.throws(() => assertValidBookingTransition('ACCEPTED', 'ARRIVED'));
  assert.throws(() => assertValidBookingTransition('ACCEPTED', 'COMPLETED'));
  assert.throws(() => assertValidBookingTransition('ON_THE_WAY', 'IN_PROGRESS'));
  assert.throws(() => assertValidBookingTransition('ARRIVED', 'COMPLETED'));
  assert.throws(() => assertValidBookingTransition('COMPLETED', 'IN_PROGRESS'));
  assert.throws(() => assertValidBookingTransition('CANCELLED', 'ACCEPTED'));
});

test('SQL migration 20261223 adds ON_THE_WAY, ARRIVED, strict bookamigo_agent_transition, and Customer notifications', () => {
  const sql = fs.readFileSync('supabase/migrations/20261223_job_details_and_active_lifecycle.sql', 'utf8');
  assert.match(sql, /ADD VALUE IF NOT EXISTS 'ON_THE_WAY'/);
  assert.match(sql, /ADD VALUE IF NOT EXISTS 'ARRIVED'/);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_agent_transition/);
  assert.match(sql, /'ON_THE_WAY'/);
  assert.match(sql, /'ARRIVED'/);
  assert.match(sql, /INVALID_TRANSITION/);
  assert.match(sql, /BOOKING_CANCELLED/);
  assert.match(sql, /INSERT INTO public\."BookingStatusEvent"/);
  assert.match(sql, /INSERT INTO public\."Notification"/);
});

test('Marketplace Edge Function implements authorized Agent job detail, privacy gating, and Customer lifecycle sync', () => {
  const dispatch = fs.readFileSync('supabase/functions/_shared/agentDispatch.ts', 'utf8');
  const marketplace = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');

  assert.match(dispatch, /export async function agentJobDetailHandler/);
  assert.match(dispatch, /includeExactAddress = assignedToMe/);
  assert.match(dispatch, /export async function customerLifecycleNotify/);
  assert.match(dispatch, /booking\.status_changed/);
  assert.match(dispatch, /customer:\$\{customerId\}/);

  assert.match(marketplace, /agentJobDetailHandler/);
  assert.match(marketplace, /customerLifecycleNotify/);
  assert.match(marketplace, /\^agent\\\/jobs\\\/\(\[\^\/\]\+\)\$/);
});

test('Mobile Screen 12, Screen 13, navigation wiring, and Customer status timeline integration exist cleanly', () => {
  const screen12 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentJobDetailsScreen.kt', 'utf8');
  const screen13 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentActiveJobScreen.kt', 'utf8');
  const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  const cust = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt', 'utf8');

  assert.match(screen12, /fun AgentJobDetailsScreen/);
  assert.match(screen12, /getAgentJobDetail/);
  assert.match(screen12, /acceptJob/);
  assert.match(screen12, /rejectJob/);
  assert.match(screen12, /Confirm Acceptance/);

  assert.match(screen13, /fun AgentActiveJobScreen/);
  assert.match(screen13, /transitionAgentJob/);
  assert.match(screen13, /Start Travel \(On the Way\)/);
  assert.match(screen13, /Mark Arrived/);
  assert.match(screen13, /Start Service/);
  assert.match(screen13, /Complete Job/);
  assert.match(screen13, /Job Completed Successfully/);

  assert.match(app, /data class AgentJobDetails/);
  assert.match(app, /data class AgentActiveJob/);
  assert.match(cust, /"ON_THE_WAY", "ARRIVED", "IN_PROGRESS", "COMPLETED"/);
});
