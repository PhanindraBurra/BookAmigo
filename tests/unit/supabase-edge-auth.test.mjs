import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('Supabase Edge auth adapter is Deno-safe and verifies Firebase phone tokens', () => {
  const source = fs.readFileSync('supabase/functions/auth/index.ts', 'utf8');
  assert.doesNotMatch(source, /from ['"](?:node:|pg|@prisma|next\/)/);
  assert.match(source, /https:\/\/esm\.sh\/bcryptjs@3\.0\.3/);
  assert.match(source, /https:\/\/esm\.sh\/jose@6\.2\.4/);
  assert.match(source, /SUPABASE_SERVICE_ROLE_KEY/);
  assert.match(source, /createRemoteJWKSet/);
  assert.match(source, /securetoken@system\.gserviceaccount\.com/);
  assert.match(source, /FIREBASE_PROJECT_ID/);
  assert.match(source, /securetoken\.google\.com/);
  assert.match(source, /firebase\.sign_in_provider !== "phone"/);
  assert.doesNotMatch(source, /PROVIDER_UNAVAILABLE.*OTP exchange/s);
  assert.match(source, /isSuspended/);
  assert.match(source, /AgentProfile\(status\)/);
  assert.match(source, /bookamigo_check_auth_rate_limit/);
  assert.match(source, /p_account_key/);
  assert.match(source, /p_ip_key/);
  assert.match(source, /Too many sign-in attempts/);
  assert.match(source, /Too many OTP requests/);
  assert.match(source, /agent\/mobile\/check-registered/);
  assert.match(source, /agentMobileCheckRegistered/);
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

test('auth rate-limit migration is additive, atomic, restricted, and reversible', () => {
  const migration = fs.readFileSync('supabase/migrations/20261210_auth_rate_limit_rpc.sql', 'utf8');
  const rollback = fs.readFileSync('supabase/rollback/20261210_auth_rate_limit_rpc.rollback.sql', 'utf8');
  assert.equal(fs.existsSync('supabase/migrations/20261210_auth_rate_limit_rpc.rollback.sql'), false);
  assert.match(migration, /security definer/);
  assert.match(migration, /set search_path = public/);
  assert.match(migration, /on conflict \("key"\) do update/);
  assert.match(migration, /auth:account:/);
  assert.match(migration, /auth:ip:/);
  assert.match(migration, /revoke all on function/);
  assert.match(migration, /grant execute .* service_role/);
  assert.match(rollback, /drop function if exists public\.bookamigo_check_auth_rate_limit/);
});
