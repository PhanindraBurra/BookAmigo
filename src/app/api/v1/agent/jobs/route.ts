import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, parsePagination, requireApiAuth } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  if (!agent) return apiOk({ jobs: [], pagination: { page: 1, limit: 20, total: 0 } });

  const { page, limit, skip } = parsePagination(req);
  const where = { agentId: agent.id };

  const [jobs, total] = await Promise.all([
    db.booking.findMany({
      where,
      include: {
        service: { select: { id: true, name: true, basePrice: true } },
        customer: { select: { id: true, name: true } },
        address: true,
      },
      orderBy: { scheduledAt: 'desc' },
      skip,
      take: limit,
    }),
    db.booking.count({ where }),
  ]);

  return apiOk({ jobs, pagination: { page, limit, total } });
}
