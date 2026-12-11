import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { dispatchUserNotification } from '@/lib/notificationDispatch';

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  if (auth.session.agentStatus !== 'APPROVED') {
    return apiError('FORBIDDEN', 'Professional account must be approved to accept jobs.', 403);
  }

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  const { id } = await context.params;
  const job = await db.booking.findUnique({ where: { id } });
  if (!job) return apiError('NOT_FOUND', 'Job not found.', 404);
  if (!agent || job.agentId !== agent.id) {
    return apiError('FORBIDDEN', 'Access denied.', 403);
  }
  if (job.status !== 'AWAITING_AGENT') {
    return apiError('CONFLICT', `Job in status ${job.status} cannot be accepted.`, 409);
  }

  const updated = await db.booking.update({
    where: { id },
    data: { status: 'ACCEPTED' },
  });
  await dispatchUserNotification({ userId: job.customerId, category: 'BOOKING', title: 'Professional accepted your booking', body: 'Your professional has accepted the booking request.', data: { bookingId: id } });
  return apiOk({ job: updated });
}
