'use server';

import { db } from './db';
import { requireAuthenticatedUser } from './auth';
import { assertCanAccessBookingChat, validateChatMessageBody } from './chatGuards';

export async function sendChatMessage(params: {
  bookingId: string;
  body: string;
}): Promise<{ id?: string; error?: string }> {
  const session = await requireAuthenticatedUser();
  const body = validateChatMessageBody(params.body);

  const booking = await db.booking.findUnique({
    where: { id: params.bookingId },
    include: { agent: true },
  });
  if (!booking) {
    return { error: 'Booking not found.' };
  }

  assertCanAccessBookingChat({
    session,
    customerId: booking.customerId,
    assignedAgentUserId: booking.agent?.userId ?? null,
  });

  const msg = await db.chatMessage.create({
    data: {
      bookingId: booking.id,
      senderId: session.sub,
      body,
    },
  });
  return { id: msg.id };
}
