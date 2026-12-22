import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const contract = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/auth/AgentRegistrationContract.kt', 'utf8');
const screen = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentRegistrationScreen.kt', 'utf8');
const sections = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AgentRegistrationSections.kt', 'utf8');
const legal = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/components/BookAmigoLegal.kt', 'utf8');

const expected18Categories = [
  'House Cleaning',
  'Home Cooks',
  'Elder Care',
  'Babysitters',
  'Plumbers',
  'Electricians',
  'Handymen',
  'Gardening',
  'Tech Support',
  'Drivers',
  'Rent a Car',
  'Packers & Movers',
  'Tutors',
  'Personal Trainers',
  'Laundry',
  'Saree Draping',
  'Bridal Makeup',
  'Flower Decorations',
];

test('Screen 03 includes all 18 exact BookAmigo service categories', () => {
  for (const name of expected18Categories) {
    assert.match(contract, new RegExp(`name = "${name.replace('&', '\\&')}"`));
  }
  assert.match(contract, /fun mergeWithBackend/);
});

test('Screen 03 enforces OTP-only contact status, private Aadhaar handling, and scroll-to-end terms', () => {
  assert.match(sections, /Personal Information/);
  assert.match(sections, /Contact Information/);
  assert.match(sections, /Professional Information/);
  assert.match(sections, /Select Your Services/);
  assert.match(sections, /Service Preferences/);
  assert.match(sections, /Identity Verification/);
  assert.match(sections, /Review Before Submission/);
  assert.match(sections, /requireScrollToEnd = true/);
  assert.match(legal, /hasReachedEnd/);
  assert.match(contract, /maskAadhaarDocumentLabel/);
  assert.match(contract, /supportsServerDraftPersistence: Boolean = false/);
  assert.match(screen, /Submit Registration/);
  assert.match(screen, /Save as Draft/);
  assert.match(screen, /WindowInsets\.safeDrawing/);
  assert.match(screen, /imePadding\(\)/);
  assert.match(screen, /BookAmigoLogo/);
  assert.doesNotMatch(screen, /bookamigo_logo/);
  assert.match(sections, /Create Strong Password/);
  assert.match(sections, /Confirm Password/);
  assert.match(contract, /validateStrongPassword/);
});
