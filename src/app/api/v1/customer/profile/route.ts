import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const updateProfileSchema = z.object({
  name: z.string().trim().min(1).max(100),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const profile = await db.customerProfile.findUnique({
    where: { userId: auth.session.userId },
  });
  return apiOk({ profile });
}

export async function PATCH(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, updateProfileSchema);
  if (!body.ok) return body.response;

  await db.user.update({
    where: { id: auth.session.userId },
    data: { name: body.data.name },
  });
  const profile = await db.customerProfile.upsert({
    where: { userId: auth.session.userId },
    update: { name: body.data.name },
    create: { userId: auth.session.userId, name: body.data.name },
  });

  return apiOk({ profile });
}
