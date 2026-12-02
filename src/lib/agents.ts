import { z } from 'zod';
import { assertRole, assertOwnershipOrAdmin, type SessionPayload } from './auth';

export type AgentApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';

export const agentApplicationSchema = z.object({
  bio: z.string().min(10).max(500).optional(),
  baseLat: z.number().min(-90).max(90),
  baseLng: z.number().min(-180).max(180),
  coverageRadius: z.number().int().min(1).max(50).default(10),
});

export function canSwitchToAgentMode(session: SessionPayload): boolean {
  return !session.isSuspended && session.role === 'AGENT' && session.agentStatus === 'APPROVED';
}

export function assertValidAgentTransition(
  current: AgentApprovalStatus,
  next: AgentApprovalStatus
): void {
  const allowed: Record<AgentApprovalStatus, AgentApprovalStatus[]> = {
    PENDING: ['APPROVED', 'REJECTED', 'SUSPENDED'],
    APPROVED: ['SUSPENDED'],
    REJECTED: ['PENDING'],
    SUSPENDED: ['APPROVED'],
  };
  if (!allowed[current].includes(next)) {
    throw new Error(`Invalid professional status transition: ${current} -> ${next}`);
  }
}

export function assertAdminCanReviewAgent(session: SessionPayload): void {
  assertRole(session, ['ADMIN']);
}

export function assertAgentProfileAccess(session: SessionPayload, ownerUserId: string): void {
  assertOwnershipOrAdmin(session, ownerUserId);
}

export const BOOKABLE_AGENT = {
  status: 'APPROVED' as const,
  user: { isSuspended: false },
};

export function isInternalTestAgent(emailOrPhone?: string | null): boolean {
  if (!emailOrPhone) return false;
  return emailOrPhone.toLowerCase().includes('test') || emailOrPhone.endsWith('@bookamigo.local');
}
