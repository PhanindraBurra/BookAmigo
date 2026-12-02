import { assertValidPaise } from './money';
import { requireConfiguredPolicy } from './business';
import { assertRole, assertOwnershipOrAdmin, type SessionPayload } from './auth';

export type PayoutLifecycleStatus = 'PENDING' | 'PROCESSING' | 'PAID' | 'FAILED';

const ALLOWED_PAYOUT_TRANSITIONS: Record<PayoutLifecycleStatus, PayoutLifecycleStatus[]> = {
  PENDING: ['PROCESSING', 'FAILED'],
  PROCESSING: ['PAID', 'FAILED'],
  PAID: [],
  FAILED: ['PENDING'],
};

export function assertValidPayoutTransition(
  current: PayoutLifecycleStatus,
  next: PayoutLifecycleStatus
): void {
  if (!ALLOWED_PAYOUT_TRANSITIONS[current].includes(next)) {
    throw new Error(`Invalid payout transition: ${current} -> ${next}`);
  }
}

export function computeNetAgentEarningPaise(params: {
  grossPaise: number;
  commissionPercent: number | undefined;
}): number {
  const gross = assertValidPaise(params.grossPaise, false);
  const commissionPct = requireConfiguredPolicy(params.commissionPercent, 'commissionPercent');
  if (commissionPct < 0 || commissionPct > 100) {
    throw new Error('commissionPercent must be between 0 and 100.');
  }
  const fee = Math.round((gross * commissionPct) / 100);
  return gross - fee;
}

export function maskPayoutAccount(account: string | null | undefined): string {
  if (!account || account.length < 4) return '****';
  return `${'*'.repeat(Math.max(4, account.length - 4))}${account.slice(-4)}`;
}

export function assertAdminCanManagePayout(session: SessionPayload): void {
  assertRole(session, ['ADMIN']);
}

export function assertAgentCanViewPayout(session: SessionPayload, agentUserId: string): void {
  assertOwnershipOrAdmin(session, agentUserId);
}

export const PAYOUT_HOLD_DAYS = 0;
export const COMPLETED_AT = 'updatedAt';

export function changedRecently(date: Date | null | undefined): boolean {
  if (!date) return false;
  return Date.now() - date.getTime() < 24 * 60 * 60 * 1000;
}

export function payoutDestination(account: string | null | undefined): string {
  return maskPayoutAccount(account);
}

export function payoutTotals(payouts: Array<{ amount: number; status: string }>): {
  totalPaise: number;
  paidPaise: number;
  pendingPaise: number;
} {
  let totalPaise = 0;
  let paidPaise = 0;
  let pendingPaise = 0;
  for (const p of payouts) {
    totalPaise += p.amount;
    if (p.status === 'PAID') paidPaise += p.amount;
    else if (p.status === 'PENDING' || p.status === 'PROCESSING') pendingPaise += p.amount;
  }
  return { totalPaise, paidPaise, pendingPaise };
}
