import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { validateChatMessageBody } from '@/lib/chatGuards';
import { dispatchUserNotification } from '@/lib/notificationDispatch';

const messageSchema = z.object({
  body: z.string().min(1).max(2000),
});

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id }, include: { customer: { select: { id: true } } } });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (!agent || booking.agentId !== agent.id) {
    return apiError('FORBIDDEN', 'Not assigned to this booking.', 403);
  }

  const messages = await db.chatMessage.findMany({
    where: { bookingId: id },
    orderBy: { createdAt: 'asc' },
  });
  return apiOk({ messages });
}

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { id: true } });
  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id }, include: { customer: { select: { id: true } } } });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);
  if (!agent || booking.agentId !== agent.id) {
    return apiError('FORBIDDEN', 'Not assigned to this booking.', 403);
  }

  const body = await parseJsonBody(req, messageSchema);
  if (!body.ok) return body.response;

  let cleanBody: string;
  try {
    cleanBody = validateChatMessageBody(body.data.body);
  } catch (err) {
    return apiError('VALIDATION_ERROR', err instanceof Error ? err.message : 'Invalid message.', 400);
  }

  const message = await db.chatMessage.create({
    data: {
      bookingId: id,
      senderId: auth.session.userId,
      body: cleanBody,
    },
  });
  await dispatchUserNotification({ userId: booking.customer.id, category: 'CHAT', title: 'New booking message', body: 'You have a new message about your booking.', data: { bookingId: id } });
  return apiOk({ message }, 201);
}
