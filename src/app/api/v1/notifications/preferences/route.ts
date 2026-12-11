import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const preferenceSchema = z.object({
  bookingUpdates: z.boolean().optional(),
  chatMessages: z.boolean().optional(),
  marketing: z.boolean().optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;
  const preferences = await db.notificationPreference.upsert({
    where: { userId: auth.session.userId },
    create: { userId: auth.session.userId },
    update: {},
  });
  return apiOk({ preferences });
}

export async function PATCH(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;
  const body = await parseJsonBody(req, preferenceSchema);
  if (!body.ok) return body.response;
  const preferences = await db.notificationPreference.upsert({
    where: { userId: auth.session.userId },
    create: { userId: auth.session.userId, ...body.data },
    update: body.data,
  });
  return apiOk({ preferences });
}
