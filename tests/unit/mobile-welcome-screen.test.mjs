import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const branding = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/components/BookAmigoBranding.kt', 'utf8');
const legal = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/components/BookAmigoLegal.kt', 'utf8');
const theme = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/theme/Theme.kt', 'utf8');
const welcome = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/WelcomeScreen.kt', 'utf8');
const phoneOtp = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/PhoneOtpScreen.kt', 'utf8');
const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');

test('centralized temporary logo and branding tokens follow brand architecture', () => {
  assert.ok(fs.existsSync('mobile/shared/src/commonMain/composeResources/drawable/bookamigo_official_logo.png'));
  assert.ok(fs.existsSync('mobile/shared/src/commonMain/composeResources/drawable/bookamigo_official_mark.png'));
  assert.match(branding, /Res\.drawable\.bookamigo_official_mark/);
  assert.match(branding, /Res\.drawable\.bookamigo_official_logo/);
  assert.match(branding, /aspectRatio\(1f\)/);
  assert.match(branding, /ContentScale\.Fit/);

  for (const hex of ['0xFF002248', '0xFFE5A400', '0xFFFFFFFF', '0xFFFAF6EE', '0xFF0B1739', '0xFF5A657D', '0xFF168253', '0xFFD64545']) {
    assert.match(theme, new RegExp(hex));
  }
  assert.match(theme, /val BookAmigoTypography = Typography/);
  assert.match(theme, /typography = BookAmigoTypography/);
});

test('Screen 01 WelcomeScreen implements required copy, adaptive layout, safe areas, and legal links', () => {
  assert.match(welcome, /BookAmigoBrandLockup/);
  assert.match(welcome, /Welcome to BookAmigo/);
  assert.match(welcome, /Your home services, made simple and reliable\./);
  assert.match(welcome, /Continue as Customer/);
  assert.match(welcome, /Book trusted professionals for your home\./);
  assert.match(welcome, /Continue as Agent/);
  assert.match(welcome, /Manage your jobs and grow your business\./);
  assert.match(welcome, /BookAmigoLegalFooter/);
  assert.match(welcome, /Terms and Conditions/);
  assert.match(welcome, /Privacy Policy/);
  assert.match(legal, /BookAmigoLegalDialog/);
  assert.match(welcome, /WindowInsets\.safeDrawing/);
  assert.match(welcome, /BoxWithConstraints/);
  assert.match(welcome, /maxWidth >= 600\.dp/);
  assert.match(welcome, /verticalScroll\(/);
});

test('BookAmigoApp starts on restored unified PhoneOtp login screen and routes Customer and Agent entries safely', () => {
  assert.match(app, /mutableStateListOf<Screen>\(Screen\.PhoneOtp\("AGENT"\)\)/);
  assert.match(app, /data object AgentLogin : Screen\(\)/);
  assert.match(app, /screen != Screen\.AgentLogin/);
  assert.match(phoneOtp, /AuthBrandHeader\(\)/);
  assert.match(phoneOtp, /AuthHeroBanner/);
  assert.match(phoneOtp, /AuthRoleSelector/);
  assert.match(phoneOtp, /agentPasswordLogin/);
  assert.match(phoneOtp, /Forgot Password\?/);
  assert.match(app, /AgentForgotPasswordScreen/);
  assert.match(app, /onAgentContinueMobileOtp = \{ e164Phone ->/);
  assert.match(app, /Screen\.AgentLogin -> AgentLoginScreen/);
});
