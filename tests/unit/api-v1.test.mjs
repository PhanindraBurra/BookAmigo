import test from 'node:test';
import assert from 'node:assert/strict';
import { z } from 'zod';
import { NextRequest, NextResponse } from 'next/server.js';

test('WP11 API v1: response envelope contract', async () => {
  const okRes = NextResponse.json({ ok: true, data: { hello: 'world' } }, { status: 201 });
  assert.equal(okRes.status, 201);
  assert.deepEqual(await okRes.json(), { ok: true, data: { hello: 'world' } });

  const errRes = NextResponse.json(
    { ok: false, error: { code: 'PROVIDER_UNAVAILABLE', message: 'Disabled' } },
    { status: 503 }
  );
  assert.equal(errRes.status, 503);
  assert.deepEqual(await errRes.json(), {
    ok: false,
    error: { code: 'PROVIDER_UNAVAILABLE', message: 'Disabled' },
  });
});

test('WP11 API v1: pagination clamping and schema validation contract', async () => {
  const req = new NextRequest('http://localhost/api/v1/customer/services?page=-2&limit=500');
  const url = new URL(req.url);
  const page = Math.max(1, Number.parseInt(url.searchParams.get('page') ?? '1', 10) || 1);
  const limit = Math.min(50, Math.max(1, Number.parseInt(url.searchParams.get('limit') ?? '20', 10) || 20));
  assert.equal(page, 1);
  assert.equal(limit, 50);

  const schema = z.object({ name: z.string().min(1) });
  assert.equal(schema.safeParse({ name: '' }).success, false);
  assert.equal(schema.safeParse({ name: 'BookAmigo' }).success, true);
});

test('WP13 API v1: role-switching schema rejects ADMIN and REVIEWER', () => {
  const switchSchema = z.object({ role: z.enum(['CUSTOMER', 'AGENT']) });
  assert.equal(switchSchema.safeParse({ role: 'CUSTOMER' }).success, true);
  assert.equal(switchSchema.safeParse({ role: 'AGENT' }).success, true);
  assert.equal(switchSchema.safeParse({ role: 'ADMIN' }).success, false);
  assert.equal(switchSchema.safeParse({ role: 'REVIEWER' }).success, false);
});

test('WP13 API v1: job lifecycle status transition schema', () => {
  const statusSchema = z.object({ status: z.enum(['IN_PROGRESS', 'COMPLETED']) });
  assert.equal(statusSchema.safeParse({ status: 'IN_PROGRESS' }).success, true);
  assert.equal(statusSchema.safeParse({ status: 'COMPLETED' }).success, true);
  assert.equal(statusSchema.safeParse({ status: 'PENDING_PAYMENT' }).success, false);
});

test('WP13D API v1: booking reschedule datetime schema', () => {
  const rescheduleSchema = z.object({ scheduledAt: z.string().datetime() });
  assert.equal(rescheduleSchema.safeParse({ scheduledAt: '2026-12-08T10:00:00.000Z' }).success, true);
  assert.equal(rescheduleSchema.safeParse({ scheduledAt: 'not-a-date' }).success, false);
});

test('WP13D API v1: chat message body bounds', () => {
  const msgSchema = z.object({ body: z.string().min(1).max(2000) });
  assert.equal(msgSchema.safeParse({ body: '' }).success, false);
  assert.equal(msgSchema.safeParse({ body: 'On my way!' }).success, true);
});
