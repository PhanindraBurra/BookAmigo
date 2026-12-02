export type ActivityEventType =
  | 'ACCOUNT_REGISTERED'
  | 'AGENT_APPLIED'
  | 'AGENT_APPROVED'
  | 'AGENT_REJECTED'
  | 'BOOKING_CREATED'
  | 'BOOKING_CONFIRMED'
  | 'BOOKING_ASSIGNED'
  | 'BOOKING_COMPLETED'
  | 'BOOKING_CANCELLED'
  | 'PAYMENT_VERIFIED'
  | 'REFUND_UPDATED';

export interface ActivityRecordInput {
  actorId: string;
  type: ActivityEventType;
  entity: string;
  entityId: string;
  summary: string;
}

export function buildActivityRecord(input: ActivityRecordInput): ActivityRecordInput {
  if (!input.actorId || !input.entity || !input.entityId) {
    throw new Error('Activity record requires actorId, entity, and entityId.');
  }
  return {
    ...input,
    summary: input.summary.trim().slice(0, 300),
  };
}

export async function logActivity(input: ActivityRecordInput): Promise<void> {
  const record = buildActivityRecord(input);
  const { db } = await import('./db');
  await db.userActivity.create({
    data: {
      userId: record.actorId,
      action: `${record.type}: ${record.summary}`,
    },
  });
}
