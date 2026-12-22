import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('SQL migration 20261227 adds Screen 21-23 SupportTicket, Notification, NotificationPreference, and AgentProfile columns', () => {
  const sql = fs.readFileSync('supabase/migrations/20261227_support_notifications_profile_settings.sql', 'utf8');
  assert.match(sql, /ALTER TABLE public\."SupportTicket"/);
  assert.match(sql, /"caseReference"/);
  assert.match(sql, /"whatsappEscalationStatus"/);
  assert.match(sql, /ALTER TABLE public\."Notification"/);
  assert.match(sql, /"deepLinkScreen"/);
  assert.match(sql, /"eventKey"/);
  assert.match(sql, /"preferredLanguage"/);
  assert.match(sql, /"verificationReason"/);
});

test('Edge functions implement Screen 21 Payment Support, Screen 22 Notifications Centre, and Screen 23 Agent Settings', () => {
  const modTs = fs.readFileSync('supabase/functions/_shared/agentFinalScreens.ts', 'utf8');
  assert.match(modTs, /export async function createSupportEvidenceUploadUrlHandler/);
  assert.match(modTs, /export async function paymentSupportHandler/);
  assert.match(modTs, /export async function notificationsCenterListHandler/);
  assert.match(modTs, /export async function markAllNotificationsReadHandler/);
  assert.match(modTs, /export async function notificationPreferencesExtendedHandler/);
  assert.match(modTs, /export async function agentProfileSettingsHandler/);
  assert.match(modTs, /WHATSAPP_BUSINESS_ACCESS_TOKEN/);
  assert.match(modTs, /Role, verification status, and registered mobile\/email require verified workflows/);

  const marketplaceTs = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');
  assert.match(marketplaceTs, /agent\/payment-support\/evidence-upload-url/);
  assert.match(marketplaceTs, /agent\/payment-support/);
  assert.match(marketplaceTs, /notifications\/read-all/);
  assert.match(marketplaceTs, /agent\/settings/);
});

test('Admin Disputes panel adds SupportTicket management without replacing Disputes workflow', () => {
  const actionsTs = fs.readFileSync('src/app/admin/(app)/disputes/actions.ts', 'utf8');
  assert.match(actionsTs, /export async function updateSupportTicketStatus/);
  assert.match(actionsTs, /db\.supportTicket\.update/);
  assert.match(actionsTs, /db\.notification\.create/);

  const pageTsx = fs.readFileSync('src/app/admin/(app)/disputes/page.tsx', 'utf8');
  assert.match(pageTsx, /Payment &amp; Support Cases/);
  assert.match(pageTsx, /updateSupportTicketStatus/);
});

test('Mobile Screens 21, 22, 23 and deep-link navigation are wired into BookAmigoApp without breaking Customer screens', () => {
  const s21 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentPaymentSupportScreen.kt', 'utf8');
  assert.match(s21, /fun AgentPaymentSupportScreen/);
  assert.match(s21, /How can we help you with payments\?/);

  const s22 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentNotificationsScreen.kt', 'utf8');
  assert.match(s22, /fun AgentNotificationsScreen/);
  assert.match(s22, /openNotificationSettings/);

  const s23 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentProfileSettingsScreen.kt', 'utf8');
  assert.match(s23, /fun AgentProfileSettingsScreen/);
  assert.match(s23, /Account Deletion Policy/);

  const appKt = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  assert.match(appKt, /Screen\.AgentPaymentSupport -> AgentPaymentSupportScreen/);
  assert.match(appKt, /AgentNotificationsScreen\(/);
  assert.match(appKt, /AgentProfileSettingsScreen\(/);
  assert.match(appKt, /CustomerProfileScreen\(/);
  assert.match(appKt, /NotificationsScreen\(apiClient = apiClient\)/);
});
