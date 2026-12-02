import test from 'node:test';
import assert from 'node:assert/strict';

test('Security Remediation: requireAuthenticatedUser fails securely when unauthenticated', async () => {
  const { requireAuthenticatedUser, requireAdmin, requireApprovedAgent } = await import('../../src/lib/auth.ts');
  await assert.rejects(() => requireAuthenticatedUser(), /Unauthorized/);
  await assert.rejects(() => requireAdmin(), /Unauthorized/);
  await assert.rejects(() => requireApprovedAgent(), /Unauthorized/);
});
