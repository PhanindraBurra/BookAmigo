'use server';

import { db } from './db';
import { requireAuthenticatedUser } from './auth';
import { assertCanAccessBookingChat, validateChatMessageBody } from './chatGuards';

export async function sendChatMessage(
  bookingId: string,
  rawBody: string
): Promise<{ id?: string; error?: string }> {
  const session = await requireAuthenticatedUser();
  const body = validateChatMessageBody(rawBody);

  const booking = await db.booking.findUnique({
    where: { id: bookingId },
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
