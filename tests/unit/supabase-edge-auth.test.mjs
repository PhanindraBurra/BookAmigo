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

test('Supabase gateway bypass is scoped only to the custom-JWT auth function', () => {
  const config = fs.readFileSync('supabase/config.toml', 'utf8');
  const source = fs.readFileSync('supabase/functions/auth/index.ts', 'utf8');
  assert.match(config, /\[functions\.auth\]/);
  assert.match(config, /verify_jwt\s*=\s*false/);
  assert.doesNotMatch(config, /\[functions\.(?!auth)[^\]]+\][\s\S]*verify_jwt\s*=\s*false/);
  assert.match(source, /jwtVerify\(token, sessionKey\(\), \{ algorithms: \["HS256"\] \}/);
  assert.match(source, /user\.isSuspended/);
  assert.match(source, /segments\[0\] === "functions" && segments\[1\] === "v1"/);
  assert.match(source, /segments\[0\] === "auth"/);
  assert.match(source, /export async function handleRequest/);
  assert.match(source, /AUTH_BUILD_ID/);
  assert.match(source, /event: "auth_request"/);
  assert.match(source, /request\.method === "GET" && path === "health"/);
  assert.match(source, /request\.method !== "POST"/);
});
