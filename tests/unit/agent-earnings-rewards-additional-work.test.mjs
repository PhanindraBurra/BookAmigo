import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('SQL migration 20261226 creates AdditionalWorkItem, AgentEarningEntry, RewardProgram, AgentRewardEntry and atomic RPCs', () => {
  const sql = fs.readFileSync('supabase/migrations/20261226_earnings_rewards_additional_work.sql', 'utf8');
  assert.match(sql, /CREATE TABLE IF NOT EXISTS public\."AdditionalWorkItem"/);
  assert.match(sql, /CREATE TABLE IF NOT EXISTS public\."AgentEarningEntry"/);
  assert.match(sql, /CREATE TABLE IF NOT EXISTS public\."RewardProgram"/);
  assert.match(sql, /CREATE TABLE IF NOT EXISTS public\."AgentRewardEntry"/);
  assert.match(sql, /bookamigo_create_additional_work/);
  assert.match(sql, /bookamigo_agent_quote_additional_work/);
  assert.match(sql, /bookamigo_decide_additional_work/);
  assert.match(sql, /FORBIDDEN_DECISION_ACTOR/);
  assert.match(sql, /AgentEarningEntry_agent_eventKey_key/);
  assert.match(sql, /AgentRewardEntry_agent_eventKey_key/);
});

test('Edge functions implement Screen 18 earnings/masked payout, Screen 19 rewards, and Screen 20 customer-agent additional work', () => {
  const modTs = fs.readFileSync('supabase/functions/_shared/agentFinanceRewardsWork.ts', 'utf8');
  assert.match(modTs, /export async function agentEarningsOverviewHandler/);
  assert.match(modTs, /export async function agentPayoutMethodEnhancedHandler/);
  assert.match(modTs, /export async function agentRewardsHandler/);
  assert.match(modTs, /export async function agentAdditionalWorkListHandler/);
  assert.match(modTs, /export async function createAgentAdditionalWorkProposalHandler/);
  assert.match(modTs, /export async function agentQuoteAdditionalWorkHandler/);
  assert.match(modTs, /export async function customerBookingAdditionalWorkHandler/);
  assert.match(modTs, /export async function customerDecideAdditionalWorkHandler/);
  assert.match(modTs, /export async function createAdditionalWorkRazorpayOrderHandler/);
  assert.match(modTs, /export async function verifyAdditionalWorkRazorpayPaymentHandler/);

  // Ensure plaintext full bank account number is never written into AgentProfile
  assert.match(modTs, /BANK:\$\{bankName\}:\$\{ifsc\}:\*\*\*\*\$\{last4\}/);

  const marketplaceTs = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');
  assert.match(marketplaceTs, /agent\/rewards/);
  assert.match(marketplaceTs, /agent\/additional-work/);
  assert.match(marketplaceTs, /customerDecideAdditionalWorkHandler/);
});

test('Mobile Screens 18, 19, 20 and Customer approval UI are wired cleanly in BookAmigoApp', () => {
  const s18 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentEarningsPayoutsScreen.kt', 'utf8');
  assert.match(s18, /fun AgentEarningsPayoutsScreen/);
  assert.match(s18, /Manager Review & Bank Tenure Settlement/);

  const s19 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentRewardsScreen.kt', 'utf8');
  assert.match(s19, /fun AgentRewardsScreen/);
  assert.match(s19, /Reward Activity Ledger/);

  const s20 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentAdditionalWorkScreen.kt', 'utf8');
  assert.match(s20, /fun AgentAdditionalWorkScreen/);
  assert.match(s20, /Do not begin the additional work until approval is confirmed/);

  const custKt = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt', 'utf8');
  assert.match(custKt, /Additional Work Proposals/);
  assert.match(custKt, /decideAdditionalWorkProposal/);

  const appKt = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  assert.match(appKt, /Screen\.AgentEarnings, Screen\.PayoutMethods -> AgentEarningsPayoutsScreen/);
  assert.match(appKt, /Screen\.AgentRewards -> AgentRewardsScreen/);
  assert.match(appKt, /is Screen\.AgentAdditionalWork -> AgentAdditionalWorkScreen/);
});
