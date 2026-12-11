import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('customer marketplace screens expose premium states and real retry actions', () => {
  const screens = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt', 'utf8');
  const support = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/SupportScreens.kt', 'utf8');
  const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  const components = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/components/BookAmigoComponents.kt', 'utf8');
  assert.match(screens, /Good day, \$\{userName \?: "there"\}/);
  assert.match(screens, /Search services or categories/);
  assert.match(screens, /onOpenNotifications/);
  assert.match(screens, /Saved professionals unavailable \(\$\{result\.code\}\)/);
  assert.match(screens, /Bookings unavailable \(\$\{res\.code\}\)/);
  assert.match(support, /Support history is temporarily unavailable \(\$\{result\.code\}\)/);
  assert.match(support, /Try again/);
  assert.match(support, /loading = submitting/);
  assert.match(app, /onOpenNotifications = \{ navigateTo\(Screen\.Notifications\) \}/);
  assert.match(app, /CustomerProfessionals\(val service: ServiceDto\)/);
  assert.match(app, /CustomerProfessionalsScreen/);
  assert.match(screens, /Choose a professional/);
  assert.match(screens, /Availability and pricing are confirmed by the server/);
  assert.match(screens, /getProviders\(\)/);
  assert.match(components, /fun BookAmigoSectionHeader/);
  assert.match(components, /fun BookAmigoServiceCard/);
  assert.match(components, /View service details/);
});
