import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';

test('Admin Web keeps protected navigation and real dashboard signals', () => {
  const chrome = fs.readFileSync('src/app/admin/(app)/AdminChrome.tsx', 'utf8');
  const dashboard = fs.readFileSync('src/app/admin/(app)/dashboard/page.tsx', 'utf8');
  const layout = fs.readFileSync('src/app/admin/(app)/layout.tsx', 'utf8');
  assert.match(layout, /session\.role !== "ADMIN" && session\.role !== "REVIEWER"/);
  assert.match(chrome, /Toggle admin navigation/);
  assert.equal((chrome.match(/overflow-x-auto border-b/g) ?? []).length, 0);
  assert.match(dashboard, /db\.booking\.findMany/);
  assert.match(dashboard, /pendingAgents/);
  assert.match(dashboard, /openDisputes/);
});
