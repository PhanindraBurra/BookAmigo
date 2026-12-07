import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { db } from '@/lib/db';

const tokenSchema = z.object({
  token: z.string().min(10).max(512),
  platform: z.enum(['ANDROID', 'IOS', 'WEB']),
});

const deleteSchema = z.object({
  token: z.string().min(10).max(512).optional(),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, tokenSchema);
  if (!body.ok) return body.response;

  const { token, platform } = body.data;

  await db.deviceToken.upsert({
    where: { token },
    update: {
      userId: auth.session.userId,
      platform,
    },
    create: {
      userId: auth.session.userId,
      token,
      platform,
    },
  });

  return apiOk({
    registered: true,
    platform,
  });
}

export async function DELETE(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  let token: string | undefined;
  try {
    const raw = await req.json();
    const parsed = deleteSchema.safeParse(raw);
    if (!parsed.success) {
      return apiError('VALIDATION_ERROR', 'Invalid device token payload.', 400);
    }
    token = parsed.data.token;
  } catch {
    // Empty body removes all device tokens for the authenticated user.
  }

  await db.deviceToken.deleteMany({
    where: {
      userId: auth.session.userId,
      ...(token ? { token } : {}),
    },
  });

  return apiOk({ removed: true });
}
