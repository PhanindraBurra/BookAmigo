import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const job = await db.booking.findUnique({
    where: { id },
    include: {
      service: true,
      customer: { select: { id: true, name: true } },
      address: true,
      payments: true,
      statusEvents: { orderBy: { createdAt: 'asc' } },
    },
  });

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  if (!job) return apiError('NOT_FOUND', 'Job not found.', 404);
  if (!agent || job.agentId !== agent.id) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }
  return apiOk({ job });
}
