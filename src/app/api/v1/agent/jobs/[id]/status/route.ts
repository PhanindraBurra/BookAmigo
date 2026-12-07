import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const statusSchema = z.object({
  status: z.enum(['IN_PROGRESS', 'COMPLETED']),
});

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  if (auth.session.agentStatus !== 'APPROVED') {
    return apiError('FORBIDDEN', 'Professional account must be approved.', 403);
  }

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  const { id } = await context.params;
  const job = await db.booking.findUnique({ where: { id } });
  if (!job) return apiError('NOT_FOUND', 'Job not found.', 404);
  if (!agent || job.agentId !== agent.id) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }

  const body = await parseJsonBody(req, statusSchema);
  if (!body.ok) return body.response;

  const next = body.data.status;
  const valid =
    (job.status === 'ACCEPTED' && next === 'IN_PROGRESS') ||
    (job.status === 'IN_PROGRESS' && next === 'COMPLETED');

  if (!valid) {
    return apiError('CONFLICT', `Invalid transition from ${job.status} to ${next}.`, 409);
  }

  const updated = await db.booking.update({
    where: { id },
    data: { status: next },
  });
  return apiOk({ job: updated });
}
