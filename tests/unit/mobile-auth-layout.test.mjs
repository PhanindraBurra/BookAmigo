import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
const auth = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AuthScreens.kt', 'utf8');
const icons = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/components/AuthIcons.kt', 'utf8');

test('mobile auth layout keeps the auth viewport outside the authenticated shell padding', () => {
  assert.match(app, /val contentModifier = if \(isAuthenticated\)/);
  assert.match(app, /else \{\s*Modifier\.fillMaxSize\(\)\s*\}/s);
  assert.doesNotMatch(app, /Box\(modifier = Modifier\.fillMaxSize\(\)\.padding\(innerPadding\)\.padding\(20\.dp\)\)/);
});

test('mobile auth uses one scroll container without an artificial minimum viewport', () => {
  const scaffold = auth.slice(auth.indexOf('internal fun AuthAdaptiveScaffold'), auth.indexOf('private fun AuthInlineError'));
  assert.equal((scaffold.match(/verticalScroll\(/g) ?? []).length, 1);
  assert.doesNotMatch(scaffold, /heightIn\(min =/);
  assert.match(scaffold, /statusBarsPadding\(\)/);
  assert.match(scaffold, /imePadding\(\)/);
});

test('mobile auth keeps the shared HardHat professional icon and friendly inline errors', () => {
  assert.match(icons, /val Professional = outlineIcon/);
  assert.match(icons, /M10 12V6a2 2/);
  assert.match(auth, /AuthInlineError\(error!!\)/);
  assert.match(auth, /authCustomerError\(res\.message\)/);
});
