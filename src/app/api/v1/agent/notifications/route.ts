import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, requireApiAuth } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const notifications = await db.notification.findMany({
    where: { userId: auth.session.userId },
    orderBy: { createdAt: 'desc' },
    take: 50,
  });

  return apiOk({ notifications });
}
