import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('Supabase Edge auth adapter is Deno-safe and preserves fail-closed OTP boundary', () => {
  const source = fs.readFileSync('supabase/functions/auth/index.ts', 'utf8');
  assert.doesNotMatch(source, /from ['"](?:node:|pg|@prisma|next\/)/);
  assert.match(source, /https:\/\/esm\.sh\/bcryptjs@3\.0\.3/);
  assert.match(source, /https:\/\/esm\.sh\/jose@6\.2\.4/);
  assert.match(source, /SUPABASE_SERVICE_ROLE_KEY/);
  assert.match(source, /OTP exchange is not enabled on Edge until its atomic rate-limit function is deployed/);
  assert.match(source, /isSuspended/);
  assert.match(source, /AgentProfile\(status\)/);
});
