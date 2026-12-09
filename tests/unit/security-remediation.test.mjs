import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('Security Remediation: requireAuthenticatedUser fails securely when unauthenticated', async () => {
  const { requireAuthenticatedUser, requireAdmin, requireApprovedAgent } = await import('../../src/lib/auth.ts');
  await assert.rejects(() => requireAuthenticatedUser(), /Unauthorized/);
  await assert.rejects(() => requireAdmin(), /Unauthorized/);
  await assert.rejects(() => requireApprovedAgent(), /Unauthorized/);
});

test('Security: production deployment keeps pooled DB access and server secrets private', () => {
  const db = fs.readFileSync('src/lib/db.ts', 'utf8');
  const env = fs.readFileSync('src/lib/env.ts', 'utf8');
  const activity = fs.readFileSync('mobile/android/src/main/kotlin/com/bookamigo/android/MainActivity.kt', 'utf8');
  assert.match(db, /new Pool\(\{[\s\S]*max: 10/);
  assert.match(db, /idleTimeoutMillis: 30_000/);
  const publicSchema = env.split('const serverEnvSchema')[0];
  assert.doesNotMatch(publicSchema, /SERVICE_ROLE|JWT_SECRET|SUPER_ADMIN_KEY|FIREBASE_ADMIN_PRIVATE_KEY/);
  assert.match(activity, /isDebuggable && intent\.getBooleanExtra\("BOOKAMIGO_OTP_FIXTURE", false\)/);
});
