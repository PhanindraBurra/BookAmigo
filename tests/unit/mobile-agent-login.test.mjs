import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const gateway = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/auth/AgentAuthGateway.kt', 'utf8');
const agentLogin = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentLoginScreen.kt', 'utf8');
const agentRegister = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentRegistrationScreen.kt', 'utf8');
const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');

test('Screen 02 AgentLoginScreen reuses centralized branding, legal footer, and responsive layout', () => {
  assert.match(agentLogin, /BookAmigoBrandLockup/);
  assert.doesNotMatch(agentLogin, /bookamigo_logo/);
  assert.match(agentLogin, /Agent \/ Service Professional/);
  assert.match(agentLogin, /Welcome Back!/);
  assert.match(agentLogin, /Sign in to manage your services, bookings and earnings\./);
  assert.match(agentLogin, /Mobile Number/);
  assert.match(agentLogin, /Email Address/);
  assert.match(agentLogin, /Continue/);
  assert.match(agentLogin, /New to BookAmigo\?/);
  assert.match(agentLogin, /Register as Agent/);
  assert.match(agentLogin, /BookAmigoLegalFooter/);
  assert.match(agentLogin, /Terms & Conditions/);
  assert.match(agentLogin, /Privacy Policy/);
  assert.match(agentLogin, /WindowInsets\.safeDrawing/);
  assert.match(agentLogin, /imePadding\(\)/);
  assert.match(agentLogin, /verticalScroll\(/);
  assert.match(agentLogin, /rememberSaveable/);
});

test('AgentAuthGateway separates validation and integration boundary without claiming OTP delivery', () => {
  assert.match(gateway, /defaultCountryCode = CountryDialCode\(\s*code = "\+91"/);
  assert.match(gateway, /supportedCountryCodes/);
  assert.match(gateway, /fun sanitizePhoneDigits/);
  assert.match(gateway, /fun validateMobileNumber/);
  assert.match(gateway, /fun validateEmailAddress/);
  assert.match(gateway, /interface AgentAuthGateway/);
  assert.match(gateway, /Firebase SMS OTP verification/);
  assert.doesNotMatch(gateway, /OTP sent|verification code sent|Bearer /i);
});

test('Screen 02 navigates to Screen 03 AgentRegistrationScreen with strong password capture', () => {
  assert.match(app, /data object AgentRegister : Screen\(\)/);
  assert.match(app, /screen != Screen\.AgentRegister/);
  assert.match(app, /onNavigateRegister = \{ navigateTo\(Screen\.AgentRegister\) \}/);
  assert.match(app, /Screen\.AgentRegister -> AgentRegistrationScreen/);
  assert.match(agentRegister, /Agent Registration/);
  assert.match(agentRegister, /password = formState\.password/);
  assert.doesNotMatch(agentRegister, /sendOtp|verifyOtp/i);
});

test('Screen 02 verifies Agent registration before advancing to mobile OTP', () => {
  assert.match(agentLogin, /checkAgentMobileRegistered/);
  assert.match(agentLogin, /No Agent account is registered for this mobile number/);
  assert.match(app, /Screen\.AgentLogin -> AgentLoginScreen[\s\S]*apiClient = apiClient/);
});
