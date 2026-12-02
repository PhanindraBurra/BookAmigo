import { assertActiveSession, type SessionPayload } from './auth';

const MAX_MESSAGE_LENGTH = 2000;

export function assertCanAccessBookingChat(params: {
  session: SessionPayload;
  customerId: string;
  assignedAgentUserId: string | null;
}): void {
  assertActiveSession(params.session);
  if (params.session.role === 'ADMIN') {
    return; // Admin support access (must be audit-logged by caller)
  }
  const isCustomer = params.session.sub === params.customerId;
  const isAssignedAgent =
    params.assignedAgentUserId !== null && params.session.sub === params.assignedAgentUserId;
  if (!isCustomer && !isAssignedAgent) {
    throw new Error('Forbidden: you are not a participant in this booking chat.');
  }
}

export function validateChatMessageBody(body: string): string {
  const trimmed = body.trim();
  if (!trimmed) {
    throw new Error('Message body cannot be empty.');
  }
  if (trimmed.length > MAX_MESSAGE_LENGTH) {
    throw new Error(`Message body exceeds ${MAX_MESSAGE_LENGTH} characters.`);
  }
  return trimmed;
}

export async function sendChatMessage(params: {
  bookingId: string;
  body: string;
}): Promise<{ error?: string }> {
  validateChatMessageBody(params.body);
  return { error: 'Real-time chat requires an active database connection.' };
}
