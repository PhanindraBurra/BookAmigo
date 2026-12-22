import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Feature 1 — Agent work types and commission boundary avoid hardcoded percentages', () => {
  const migration = read('supabase/migrations/20261230_four_features_worktype_bestagent_reviews_rewards.sql');
  const contract = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/auth/AgentRegistrationContract.kt');
  const regSections = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentRegistrationSections.kt');
  const workTypesLib = read('src/lib/workTypes.ts');

  for (const wt of ['SERVICE_TO_SERVICE', 'HOURLY', 'WEEKLY', 'MONTHLY']) {
    assert.ok(migration.includes(wt), `Migration includes ${wt}`);
    assert.ok(contract.includes(wt), `Mobile contract includes ${wt}`);
    assert.ok(workTypesLib.includes(wt), `Admin workTypes helper includes ${wt}`);
  }
  assert.ok(regSections.includes('How would you like to work with BookAmigo?'));
  assert.ok(migration.includes('"commissionPercent" numeric(5,2)'));
  assert.ok(migration.includes('NULL, \'Individual job'));
  assert.equal(migration.includes('commissionPercent" numeric(5,2) NOT NULL'), false);
});

test('Feature 2 — Super Admin Work Type approvals are role-gated and transactional', () => {
  const authLib = read('src/lib/auth.ts');
  const wtActions = read('src/app/admin/(app)/work-type-requests/actions.ts');
  const wtPage = read('src/app/admin/(app)/work-type-requests/page.tsx');
  const migration = read('supabase/migrations/20261230_four_features_worktype_bestagent_reviews_rewards.sql');

  assert.ok(authLib.includes('export async function requireSuperAdmin()'));
  assert.ok(authLib.includes('!user.isSuperAdmin'));
  assert.ok(wtActions.includes('await requireSuperAdmin()'));
  assert.ok(wtActions.includes('bookamigo_approve_work_type_request'));
  assert.ok(wtPage.includes('await requireSuperAdmin()'));
  assert.ok(migration.includes("RAISE EXCEPTION 'SUPER_ADMIN_REQUIRED'"));
  assert.ok(migration.includes("RAISE EXCEPTION 'REJECTION_REASON_REQUIRED'"));
});

test('Feature 3 — Customer Choose Best Agent enforces online-only ranking and no-online fallback', () => {
  const migration = read('supabase/migrations/20261230_four_features_worktype_bestagent_reviews_rewards.sql');
  const fourFeatures = read('supabase/functions/_shared/fourFeatures.ts');
  const marketplace = read('supabase/functions/marketplace/index.ts');
  const chooseScreen = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerChooseBestAgentScreen.kt');
  const customerScreens = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt');

  assert.ok(migration.includes('ap."isOnline" = true'));
  assert.ok(migration.includes('ra.avg_rating DESC NULLS LAST'));
  assert.ok(fourFeatures.includes('No agents are online right now.'));
  assert.ok(fourFeatures.includes('place your order'));
  assert.ok(marketplace.includes('AGENT_UNAVAILABLE'));
  assert.ok(customerScreens.includes('Choose Best Agent'));
  assert.ok(chooseScreen.includes('No agents are online right now.'));
  assert.ok(chooseScreen.includes('"Order Now"'));
  assert.equal(chooseScreen.includes('aadhaar'), false);
  assert.equal(chooseScreen.includes('phone'), false);
});

test('Feature 4 — Agent Reviews read-only & Super Admin Top-Rated Manual Rewards', () => {
  const rewardsActions = read('src/app/admin/(app)/rewards/actions.ts');
  const rewardsPage = read('src/app/admin/(app)/rewards/page.tsx');
  const agentReviewsUi = read('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentWorkTypeAndReviewsScreens.kt');
  const fourFeatures = read('supabase/functions/_shared/fourFeatures.ts');

  assert.ok(rewardsActions.includes('await requireSuperAdmin()'));
  assert.ok(rewardsActions.includes('createdByAdminId: superAdmin.userId'));
  assert.ok(rewardsActions.includes("deepLinkScreen: 'AGENT_REWARDS'"));
  assert.ok(rewardsPage.includes('await requireSuperAdmin()'));
  assert.ok(rewardsPage.includes("status: 'COMPLETED'"));
  assert.ok(agentReviewsUi.includes('My Customer Reviews'));
  assert.ok(agentReviewsUi.includes('My Reviews'));
  assert.ok(fourFeatures.includes('getAgentReviewsSummaryHandler'));
  assert.ok(fourFeatures.includes('getAgentBookingReviewHandler'));
});
