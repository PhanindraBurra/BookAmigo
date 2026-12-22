import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('SQL migration 20261225 adds weekly schedule RPC and syncs rates, radius, working hours, breaks, and time-off', () => {
  const sql = fs.readFileSync('supabase/migrations/20261225_service_settings_and_schedule_sync.sql', 'utf8');
  assert.match(sql, /bookamigo_save_weekly_schedule/);
  assert.match(sql, /SCHEDULE_BOOKING_CONFLICT/);
  assert.match(sql, /SERVICE_NOT_ELIGIBLE/);
  assert.match(sql, /OUTSIDE_SERVICE_RADIUS/);
  assert.match(sql, /OUTSIDE_WORKING_HOURS/);
  assert.match(sql, /BREAK_CONFLICT/);
  assert.match(sql, /TIME_OFF_CONFLICT/);
  // Verify exact single AT TIME ZONE conversion (avoid double UTC->IST shift bug)
  assert.doesNotMatch(sql, /AT TIME ZONE 'UTC' AT TIME ZONE 'Asia\/Kolkata'/i);
  assert.match(sql, /AT TIME ZONE 'Asia\/Kolkata'/);
});

test('Edge functions enforce strict Screen 16 service matching and Screen 17 schedule endpoints', () => {
  const dispatchTs = fs.readFileSync('supabase/functions/_shared/agentDispatch.ts', 'utf8');
  assert.match(dispatchTs, /export async function enrichAgentServicesWithBookings/);
  assert.match(dispatchTs, /export async function agentScheduleHandler/);
  assert.match(dispatchTs, /export async function updateAgentWeeklyScheduleHandler/);
  assert.match(dispatchTs, /export async function createAgentBreakValidatedHandler/);
  assert.match(dispatchTs, /export async function createAgentTimeOffHandler/);
  assert.match(dispatchTs, /export async function deleteAgentTimeOffHandler/);

  const marketplaceTs = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');
  assert.match(marketplaceTs, /agent\/schedule\/weekly/);
  assert.match(marketplaceTs, /agent\/schedule\/time-off/);
  assert.match(marketplaceTs, /s\.serviceId === serviceId && s\.isActive === true/);
  assert.match(marketplaceTs, /SERVICE_INACTIVE/);
  assert.match(marketplaceTs, /OUTSIDE_SERVICE_RADIUS/);
});

test('Mobile Screen 16 Service Settings & Screen 17 Availability screens are wired and preserve onboarding boundaries', () => {
  const s16 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentServiceSettingsScreen.kt', 'utf8');
  assert.match(s16, /fun AgentServiceSettingsScreen/);
  assert.match(s16, /Confirm Deactivate/);
  assert.match(s16, /validateAgentServiceConfiguration/);

  const s17 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentAvailabilityScreen.kt', 'utf8');
  assert.match(s17, /fun AgentAvailabilityScreen/);
  assert.match(s17, /Save Weekly Schedule/);
  assert.match(s17, /Add Holiday/);
  assert.match(s17, /Duty vs Planned Schedule/);

  const appKt = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  assert.match(appKt, /Screen\.AgentServiceSettings -> AgentServiceSettingsScreen/);
  assert.match(appKt, /Screen\.AgentAvailability -> AgentAvailabilityScreen/);
  assert.doesNotMatch(appKt, /Full weekly schedule management is scheduled for Screen 17/);
});
