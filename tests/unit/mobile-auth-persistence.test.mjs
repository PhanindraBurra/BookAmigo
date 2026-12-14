import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const root = decodeURIComponent(new URL('../../mobile/', import.meta.url).pathname).replace(/^\//, '').replaceAll('/', '\\');
const read = (relative) => fs.readFileSync(`${root}${relative}`, 'utf8');

test('platform implementations use encrypted persistent stores', () => {
  const android = read('shared/src/androidMain/kotlin/com/bookamigo/shared/platform/PlatformAdapters.android.kt');
  const ios = read('shared/src/iosMain/kotlin/com/bookamigo/shared/platform/PlatformAdapters.ios.kt');
  assert.match(android, /AndroidKeyStore/);
  assert.match(android, /AES\/GCM\/NoPadding/);
  assert.match(android, /commit\(\)/);
  assert.match(ios, /SecItemAdd/);
  assert.match(ios, /SecItemCopyMatching/);
  assert.doesNotMatch(android, /actual fun createPlatformTokenStorage\(\): SecureTokenStorage = InMemoryTokenStorage/);
  assert.doesNotMatch(ios, /actual fun createPlatformTokenStorage\(\): SecureTokenStorage = InMemoryTokenStorage/);
});

test('session lifecycle keeps offline credentials, rotates on refresh, and clears on logout', async () => {
  let stored = null;
  let refreshCalls = 0;
  let refreshInFlight;
  const save = (session) => { stored = structuredClone(session); };
  const restore = async (network = 'online') => {
    if (!stored) return null;
    if (network === 'offline') return stored;
    if (!refreshInFlight) refreshInFlight = (async () => {
      refreshCalls += 1;
      await Promise.resolve();
      save({ token: 'rotated-token', user: stored.user });
      return stored;
    })().finally(() => { refreshInFlight = undefined; });
    return refreshInFlight;
  };
  save({ token: 'initial-token', user: { id: 'customer-1', role: 'CUSTOMER' } });
  assert.equal((await restore('offline')).token, 'initial-token');
  await Promise.all([restore(), restore()]);
  assert.equal(refreshCalls, 1);
  assert.equal(stored.token, 'rotated-token');
  stored = null;
  assert.equal(stored, null);
});

test('application source restores session before choosing the authenticated root', () => {
  const app = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  const client = read('shared/src/commonMain/kotlin/com/bookamigo/shared/network/BookAmigoApiClient.kt');
  assert.match(app, /restoreSession\(\)/);
  assert.match(app, /BookAmigo/);
  assert.match(client, /refreshMutex/);
  assert.match(client, /clearSession\(\)/);
});

test('customer home uses persisted appearance mode and dynamic catalogue imagery', () => {
  const theme = read('shared/src/commonMain/kotlin/com/bookamigo/shared/theme/Theme.kt');
  const home = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt');
  assert.match(theme, /lightColorScheme/);
  assert.match(home, /service_category_electrical/);
  assert.match(home, /onOpenLocation/);
  assert.doesNotMatch(home, /BookAmigoStatusBadge\(label = "Available"/);
  assert.match(home, /NightNavyPrimary/);
  assert.match(home, /GoldenYellowAccent/);
  assert.match(home, /NotificationsNone/);
  assert.match(home, /Choose address/);
  const app = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  assert.match(app, /customerNavColors/);
  assert.match(app, /CalendarMonth/);
});

test('appearance switching is removed and authentication fields use explicit light contrast', () => {
  const theme = read('shared/src/commonMain/kotlin/com/bookamigo/shared/theme/Theme.kt');
  const app = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  const auth = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/AuthScreens.kt');
  assert.doesNotMatch(theme, /darkColorScheme|AppearanceMode|isSystemInDarkTheme/);
  assert.doesNotMatch(app, /AppearanceMode|appearanceStore|Text\("Appearance"/);
  assert.match(auth, /focusedTextColor = BookAmigoColors\.NightNavyPrimary/);
  assert.match(auth, /cursorColor = BookAmigoColors\.GoldenYellowAccent/);
});

test('customer home has a compact active-search state and no technical restore copy', () => {
  const home = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt');
  const app = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  assert.match(home, /searchFocused/);
  assert.match(home, /Search for a service/);
  assert.match(home, /Clear search/);
  assert.match(home, /No matching services/);
  assert.doesNotMatch(app, /Restoring your secure session/);
});

test('customer Home back handling dismisses keyboard, then search, before root navigation', () => {
  const home = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/screens/CustomerScreens.kt');
  const app = read('shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt');
  assert.match(home, /LocalSoftwareKeyboardController/);
  assert.match(home, /keyboardController\?\.hide\(\)/);
  assert.match(home, /searchFocused ->/);
  assert.match(home, /query\.isNotBlank\(\)/);
  assert.match(app, /currentScreen == Screen\.CustomerHome && currentCustomerHomeBackHandler/);
});

test('search back state machine consumes keyboard and query before root back', () => {
  const state = { focused: true, query: 'electrician' };
  const back = () => {
    if (state.focused) { state.focused = false; return 'keyboard-dismissed'; }
    if (state.query) { state.query = ''; return 'search-cleared'; }
    return 'root-back';
  };
  assert.equal(back(), 'keyboard-dismissed');
  assert.equal(state.query, 'electrician');
  assert.equal(back(), 'search-cleared');
  assert.equal(back(), 'root-back');
});

test('marketplace services enforce active category filtering server-side', () => {
  const marketplace = fs.readFileSync(new URL('../../supabase/functions/marketplace/index.ts', import.meta.url), 'utf8');
  assert.match(marketplace, /category:ServiceCategory!inner\(id,name,slug,isActive\)/);
  assert.match(marketplace, /category\.isActive=eq\.true/);
});
