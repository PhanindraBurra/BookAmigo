import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { buildAgentVerificationState } from '../../src/lib/agentVerification.ts';

const otpScreen = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentMobileOtpScreen.kt', 'utf8');
const edgeAuth = fs.readFileSync('supabase/functions/auth/index.ts', 'utf8');
const nextVerify = fs.readFileSync('src/app/api/v1/agent/auth/mobile/verify-firebase/route.ts', 'utf8');
const apiClient = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/network/BookAmigoApiClient.kt', 'utf8');
const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');

test('Screen 04 uses real Firebase Phone Auth SDK and verifies token on backend before approving access', () => {
  assert.match(otpScreen, /Verify Your Account/);
  assert.match(otpScreen, /Verify Mobile Number/);
  assert.match(otpScreen, /firebaseAuth\.sendOtp\(e164Phone\)/);
  assert.match(otpScreen, /firebaseAuth\.verifyOtp\(currentVerificationId, otpDigits\)/);
  assert.match(otpScreen, /apiClient\.verifyAgentFirebaseMobile/);
  assert.match(otpScreen, /res\.data\.verificationStatus == "APPROVED"/);
  assert.match(otpScreen, /maskPhoneForDisplay/);
  assert.doesNotMatch(otpScreen, /testOtp|hardcodedOtp|123456/);
  assert.match(apiClient, /\/agent\/mobile\/verify-firebase/);
  assert.match(app, /data class AgentMobileOtp/);
  assert.match(app, /Screen\.AgentMobileOtp -> AgentMobileOtpScreen/);
});

test('Backend Firebase verification rejects unapproved Agents from dashboard and links single account', () => {
  assert.match(edgeAuth, /agent\/mobile\/verify-firebase/);
  assert.match(edgeAuth, /verifyFirebaseIdToken/);
  assert.match(edgeAuth, /AGENT_MOBILE_OTP_VERIFIED/);
  assert.match(nextVerify, /verifyFirebaseIdToken/);
  assert.match(nextVerify, /signInProvider !== 'phone'/);
  assert.match(nextVerify, /PHONE_MISMATCH/);

  const unverified = buildAgentVerificationState({
    agentId: 'ag-1',
    hasVerifiedFirebasePhone: false,
    verificationStatus: 'PENDING',
  });
  assert.equal(unverified.mobileVerified, false);
  assert.equal(unverified.nextAllowedAction, 'VERIFY_MOBILE');

  const pendingAdmin = buildAgentVerificationState({
    agentId: 'ag-1',
    hasVerifiedFirebasePhone: true,
    verificationStatus: 'PENDING',
  });
  assert.equal(pendingAdmin.mobileVerified, true);
  assert.equal(pendingAdmin.verificationStatus, 'PENDING');
  assert.equal(pendingAdmin.nextAllowedAction, 'AWAIT_ADMIN_VERIFICATION');

  const approved = buildAgentVerificationState({
    agentId: 'ag-1',
    hasVerifiedFirebasePhone: true,
    verificationStatus: 'APPROVED',
  });
  assert.equal(approved.mobileVerified, true);
  assert.equal(approved.nextAllowedAction, 'ENTER_DASHBOARD');
});
