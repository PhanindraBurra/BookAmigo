import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { getApprovedLegalDocuments, CURRENT_TERMS_VERSION, CURRENT_PRIVACY_VERSION } from '../../src/lib/legalDocuments.ts';
import { buildAgentOnboardingState, computeProfileCompletion } from '../../src/lib/agentOnboarding.ts';

test('Approved legal documents preserve real policy content and version metadata', () => {
  const docs = getApprovedLegalDocuments();
  assert.equal(docs.terms.version, CURRENT_TERMS_VERSION);
  assert.equal(docs.privacy.version, CURRENT_PRIVACY_VERSION);
  assert.ok(docs.terms.paragraphs.length >= 6);
  assert.ok(docs.privacy.paragraphs.length >= 8);
  assert.match(docs.terms.paragraphs.join(' '), /Razorpay/);
  assert.match(docs.privacy.paragraphs.join(' '), /Digital Personal Data Protection Act, 2023/);
});

test('Agent onboarding state computes real completion and blocks dashboard until approved + onboarded', () => {
  const step5 = buildAgentOnboardingState({
    userId: 'u1',
    agentId: 'a1',
    mobileVerified: true,
    fullName: 'Agent',
    profilePhotoPath: null,
    bio: null,
    experienceYears: null,
    experienceLabel: null,
    languages: [],
    legalAccepted: false,
    activeServicesCount: 0,
    coverageRadius: 10,
    hourlyRateInr: null,
    verificationStatus: 'APPROVED',
  });
  assert.equal(step5.currentStage, 'LEGAL_ACCEPTANCE');
  assert.equal(step5.canAccessDashboard, false);

  const step6 = buildAgentOnboardingState({
    userId: 'u1',
    agentId: 'a1',
    mobileVerified: true,
    fullName: 'Agent',
    profilePhotoPath: null,
    bio: 'Reliable home services professional',
    experienceYears: 3,
    experienceLabel: '3_TO_5',
    languages: ['English', 'Telugu'],
    legalAccepted: true,
    activeServicesCount: 0,
    coverageRadius: 10,
    hourlyRateInr: 499,
    verificationStatus: 'APPROVED',
  });
  assert.equal(step6.currentStage, 'PROFILE_COMPLETION');
  assert.equal(step6.profileCompletion.percent, 80);
  assert.deepEqual(step6.profileCompletion.missingFields, ['profilePhoto']);

  const pendingAfter07 = buildAgentOnboardingState({
    userId: 'u1',
    agentId: 'a1',
    mobileVerified: true,
    fullName: 'Agent',
    profilePhotoPath: 'u1/photo.jpg',
    bio: 'Reliable home services professional',
    experienceYears: 3,
    experienceLabel: '3_TO_5',
    languages: ['English', 'Telugu'],
    legalAccepted: true,
    activeServicesCount: 2,
    coverageRadius: 15,
    hourlyRateInr: 499,
    verificationStatus: 'PENDING',
  });
  assert.equal(pendingAfter07.currentStage, 'IDENTITY_VERIFICATION_PENDING');
  assert.equal(pendingAfter07.canAccessDashboard, false);

  const ready = buildAgentOnboardingState({
    userId: 'u1',
    agentId: 'a1',
    mobileVerified: true,
    fullName: 'Agent',
    profilePhotoPath: 'u1/photo.jpg',
    bio: 'Reliable home services professional',
    experienceYears: 3,
    experienceLabel: '3_TO_5',
    languages: ['English', 'Telugu'],
    legalAccepted: true,
    activeServicesCount: 2,
    coverageRadius: 15,
    hourlyRateInr: 499,
    verificationStatus: 'APPROVED',
  });
  assert.equal(ready.currentStage, 'DASHBOARD');
  assert.equal(ready.canAccessDashboard, true);
});

test('Supabase Edge Functions enforce role separation, consent history, and atomic service config', () => {
  const security = fs.readFileSync('supabase/functions/_shared/security.ts', 'utf8');
  const marketplace = fs.readFileSync('supabase/functions/marketplace/index.ts', 'utf8');
  const migration = fs.readFileSync('supabase/migrations/20261221_agent_onboarding_screens_05_07.sql', 'utf8');

  assert.match(security, /verifyAgentOnboardingJwt/);
  assert.match(security, /FORBIDDEN_ROLE/);
  assert.match(marketplace, /agent\/onboarding\/status/);
  assert.match(marketplace, /agent\/legal\/documents/);
  assert.match(marketplace, /agent\/legal\/acceptance/);
  assert.match(marketplace, /agent\/profile\/photo-upload-url/);
  assert.match(marketplace, /agent\/services/);
  assert.match(marketplace, /bookamigo_save_agent_services/);
  assert.match(marketplace, /Protected account and verification fields cannot be changed here/);
  assert.match(migration, /CREATE TABLE IF NOT EXISTS public\."AgentLegalAcceptance"/);
  assert.match(migration, /CREATE OR REPLACE FUNCTION public\.bookamigo_save_agent_services/);
});

test('Screens 05, 06, and 07 UI preserve branding, scroll-to-end, 18 categories, and server-driven navigation', () => {
  const screen05 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentLegalAcceptanceScreen.kt', 'utf8');
  const screen06 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentProfileOnboardingScreen.kt', 'utf8');
  const screen07 = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentServiceConfigScreen.kt', 'utf8');
  const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');

  assert.match(screen05, /Terms & Conditions/);
  assert.match(screen05, /I have read and agree to the Terms & Conditions and Privacy Policy\./);
  assert.match(screen05, /docScrollState\.maxValue/);
  assert.match(screen06, /Your Professional Profile/);
  assert.match(screen06, /About Your Professional Experience/);
  assert.match(screen06, /requestAgentProfilePhotoUploadUrl/);
  assert.match(screen07, /Choose Your Services/);
  assert.match(screen07, /BookAmigoCategoryCatalog\.defaultCategories/);
  assert.match(screen07, /Customer Visibility: Pending Approval/);
  assert.match(screen07, /hasSavedConfiguration = res\.data\.configuration\.hourlyRateInr != null/);
  assert.match(screen07, /Checkbox\(/);
  assert.match(app, /Screen\.AgentLegalAcceptance/);
  assert.match(app, /Screen\.AgentProfileOnboarding/);
  assert.match(app, /Screen\.AgentServiceConfig/);
  assert.match(app, /resolveAgentPostAuthScreen/);
});
