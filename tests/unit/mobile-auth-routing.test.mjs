import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const escaped = (value) => new RegExp(value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));

test('mobile auth uses the hosted Supabase origin and exact auth routes', () => {
  const gradle = fs.readFileSync('mobile/android/build.gradle.kts', 'utf8');
  const app = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/ui/BookAmigoApp.kt', 'utf8');
  const client = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/network/BookAmigoApiClient.kt', 'utf8');
  const ios = fs.readFileSync('mobile/shared/src/iosMain/kotlin/com/bookamigo/shared/MainViewController.kt', 'utf8');
  const authOrigin = 'https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/auth';
  assert.match(gradle, escaped(authOrigin));
  assert.match(app, escaped(authOrigin));
  assert.match(ios, escaped(authOrigin));
  assert.match(client, /postAuth\("\/login"/);
  assert.match(client, /postAuth<Map<String, String>, AuthResponse>\(\s*"\/otp"/s);
  assert.match(client, /postAuthWithToken<Map<String, String>, AuthResponse>\("\/refresh"/);
  assert.doesNotMatch(client, /post\("\/api\/v1\/auth\/login"/);
  assert.match(gradle, /functions\/v1\/marketplace/);
});

test('mobile client distinguishes HTTP, response parsing and network failures', () => {
  const client = fs.readFileSync('mobile/shared/src/commonMain/kotlin/com/bookamigo/shared/network/BookAmigoApiClient.kt', 'utf8');
  assert.match(client, /RESPONSE_PARSE_ERROR/);
  assert.match(client, /HTTP_\$\{e\.response\.status\.value\}/);
  assert.match(client, /NETWORK_ERROR/);
});
