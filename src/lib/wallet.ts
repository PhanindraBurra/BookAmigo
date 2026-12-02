import { assertValidPaise } from './money';
import { assertOwnershipOrAdmin, type SessionPayload } from './auth';

export type WalletEntryType = 'CREDIT' | 'DEBIT';

export function computeNextWalletBalancePaise(params: {
  currentBalancePaise: number;
  amountPaise: number;
  type: WalletEntryType;
}): number {
  const current = assertValidPaise(params.currentBalancePaise, false);
  const amount = assertValidPaise(params.amountPaise, false);
  if (amount <= 0) {
    throw new Error('Wallet transaction amount must be positive.');
  }
  if (params.type === 'CREDIT') {
    return current + amount;
  }
  if (amount > current) {
    throw new Error('Insufficient wallet balance.');
  }
  return current - amount;
}

export function assertWalletAccess(session: SessionPayload, ownerUserId: string): void {
  assertOwnershipOrAdmin(session, ownerUserId);
}
