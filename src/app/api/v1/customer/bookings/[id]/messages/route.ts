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
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id } });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);

  if (booking.customerId !== auth.session.userId && booking.agentId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Not a participant of this booking.', 403);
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
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id }, include: { agent: { select: { userId: true } } } });
  if (!booking) return apiError('NOT_FOUND', 'Booking not found.', 404);

  if (booking.customerId !== auth.session.userId && booking.agentId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Not a participant of this booking.', 403);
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
  if (booking.agent?.userId) await dispatchUserNotification({ userId: booking.agent.userId, category: 'CHAT', title: 'New booking message', body: 'You have a new message about an active booking.', data: { bookingId: id } });
  return apiOk({ message }, 201);
}
