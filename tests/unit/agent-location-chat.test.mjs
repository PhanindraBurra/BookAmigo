import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('SQL migration 20261224 snapshots booking service address and adds chat clientMessageId deduplication', () => {
  const sql = fs.readFileSync('supabase/migrations/20261224_address_snapshot_and_booking_chat.sql', 'utf8');
  assert.match(sql, /ADD COLUMN IF NOT EXISTS "serviceAddressLine1"/);
  assert.match(sql, /ADD COLUMN IF NOT EXISTS "serviceAddressLat"/);
  assert.match(sql, /ADD COLUMN IF NOT EXISTS "serviceAddressLng"/);
  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.bookamigo_create_booking/);
  assert.match(sql, /ADD COLUMN IF NOT EXISTS "clientMessageId"/);
  assert.match(sql, /ChatMessage_booking_sender_clientMsg_key/);
});

test('Edge dispatch and marketplace enforce address snapshot preference and booking-specific chat access control', () => {
  const dispatch = fs.readFileSync('supabase/functions/_shared/agentDispatch.ts', 'utf8');
  const marketplace = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');

  assert.match(dispatch, /function resolveBookingAddress/);
  assert.match(dispatch, /function isValidCoordPair/);
  assert.match(dispatch, /export async function bookingChatListHandler/);
  assert.match(dispatch, /export async function bookingChatSendHandler/);
  assert.match(dispatch, /duplicatePrevented: true/);
  assert.match(dispatch, /openScreen: "BOOKING_CHAT"/);
  assert.match(marketplace, /bookingChatListHandler/);
  assert.match(marketplace, /bookingChatSendHandler/);
  assert.match(marketplace, /bookamigo_set_default_address/);
});

test('Screen 14, Screen 15, Customer chat entry, and iOS/Android map deep links are wired without background GPS tracking', () => {
  const locScreen = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentCustomerLocationScreen.kt', 'utf8');
  const chatScreen = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CommunicationScreens.kt', 'utf8');
  const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  const cust = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt', 'utf8');
  const mainAct = fs.readFileSync('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt', 'utf8');
  const iosAdapters = fs.readFileSync('mobile/shared/src/iosMain/kotlin/com/bookamigo/shared/platform/PlatformAdapters.ios.kt', 'utf8');
  const manifest = fs.readFileSync('mobile/android/src/main/AndroidManifest.xml', 'utf8');

  assert.match(locScreen, /fun AgentCustomerLocationScreen/);
  assert.match(locScreen, /Get Directions/);
  assert.match(locScreen, /openExternalDirections/);
  assert.doesNotMatch(manifest, /ACCESS_BACKGROUND_LOCATION/);

  assert.match(chatScreen, /fun BookingChatScreen/);
  assert.match(chatScreen, /No messages yet\. Start a conversation about this booking\./);
  assert.match(chatScreen, /Retry Send/);

  assert.match(app, /data class AgentCustomerLocation/);
  assert.match(app, /target\.openScreen == "BOOKING_CHAT"/);
  assert.match(cust, /Chat with Pro/);
  assert.match(mainAct, /launchExternalDirections/);
  assert.match(iosAdapters, /comgooglemaps:\/\/|maps\.apple\.com/);
});
