import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('Screen 10 & Screen 11 SQL migration creates BookingOffer, online duty column, and atomic dispatch/accept RPCs', () => {
  const sql = read('supabase/migrations/20261222_agent_dashboard_job_requests.sql');
  assert.match(sql, /ADD COLUMN IF NOT EXISTS "isOnline" boolean/i);
  assert.match(sql, /CREATE TABLE IF NOT EXISTS (?:public\.)?"BookingOffer"/i);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_dispatch_booking_offers/i);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_dispatch_next/i);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_agent_offer_action/i);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_cancel_booking/i);
  assert.match(sql, /"isOnline" = true/i);
  assert.match(sql, /"verificationStatus" = 'APPROVED'/i);
  assert.match(sql, /pg_advisory_xact_lock/i);
});

test('Marketplace Edge Function wires Customer createBooking -> offer dispatch + Agent dashboard/requests/online-status + Realtime/FCM', () => {
  const dispatch = read('supabase/functions/_shared/agentDispatch.ts');
  const marketplace = read('supabase/functions/marketplace/index.ts');

  assert.match(dispatch, /export async function agentDashboardHandler/);
  assert.match(dispatch, /export async function updateAgentOnlineStatusHandler/);
  assert.match(dispatch, /export async function agentRequestsListHandler/);
  assert.match(dispatch, /export async function dispatchOffersForBooking/);
  assert.match(dispatch, /export async function handleAgentOfferActionAndNotify/);
  assert.match(dispatch, /booking\.offer_created/);
  assert.match(dispatch, /booking\.offer_superseded/);
  assert.match(dispatch, /AGENT_JOB_REQUESTS/);

  assert.match(marketplace, /agent\/dashboard/);
  assert.match(marketplace, /agent\/online-status/);
  assert.match(marketplace, /agent\/requests/);
  assert.match(marketplace, /realtime\/config/);
  assert.match(marketplace, /realtime\/auth/);
  assert.match(marketplace, /dispatchOffersForBooking/);
  assert.match(marketplace, /handleAgentOfferActionAndNotify/);
});

test('Mobile Screen 10, Screen 11, Realtime manager, and Android FCM deep-link wiring stay strictly in scope', () => {
  const app = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  const dash = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentDashboardScreen.kt');
  const jobs = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentJobRequestsScreen.kt');
  const manifest = read('mobile/android/src/main/AndroidManifest.xml');
  const mainActivity = read('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt');
  const theme = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/theme/Theme.kt');

  assert.match(theme, /0xFF002248/);
  assert.match(theme, /0xFFE5A400/);
  assert.match(dash, /fun AgentDashboardScreen/);
  assert.match(dash, /observeAgentLiveEvents/);
  assert.match(dash, /updateAgentOnlineStatus/);
  assert.match(jobs, /fun AgentJobRequestsScreen/);
  assert.match(jobs, /acceptJob/);
  assert.match(jobs, /rejectJob/);
  assert.match(app, /NotificationDeepLinkBus/);
  assert.match(app, /registerDeviceToken/);
  assert.match(app, /Screen\.AgentDashboard/);
  assert.match(app, /Screen\.AgentJobs/);
  assert.match(app, /Screen\.AgentAvailability/);
  assert.match(manifest, /BookAmigoMessagingService/);
  assert.match(mainActivity, /onNewIntent/);
  assert.match(mainActivity, /NotificationDeepLinkBus/);
});
