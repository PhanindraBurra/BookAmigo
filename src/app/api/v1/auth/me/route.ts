import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const user = await db.user.findUnique({
    where: { id: auth.session.userId },
    select: {
      id: true,
      email: true,
      phone: true,
      name: true,
      role: true,
      isSuspended: true,
      customerProfile: true,
      agentProfile: true,
    },
  });

  if (!user) return apiError('NOT_FOUND', 'User not found.', 404);
  return apiOk({ user });
}
