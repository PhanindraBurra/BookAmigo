import { assertValidPaise } from './money';

export interface ServicePriceInput {
  basePricePaise: number;
}

export function validateServiceBasePrice({ basePricePaise }: ServicePriceInput): number {
  return assertValidPaise(basePricePaise, false);
}

export const CANCELLABLE_STATUSES = ['PENDING', 'CONFIRMED', 'ASSIGNED'] as const;

export function amountPaidOnline(payments: Array<{ status: string; amount: number }>): number {
  let total = 0;
  for (const p of payments) {
    if (p.status === 'PAID') total += p.amount;
  }
  return total;
}

export function computeCancellationFee(_totalPaise: number, _hoursBefore: number): number {
  return 0; // Unconfigured policy; returns 0 until owner approves cancellation fee tiers
}

export const PLATFORM_FEE_RATE = 0.15; // 15% customer-facing platform fee on service price only (Customer Terms §4.2)
export const PROVIDER_COMMISSION_RATE = 0; // 0% commission deducted from provider payouts (Provider Terms §7.1)
export const REFUND_INITIATION_HOURS = 48; // Approved refunds initiated within 48 hours (Customer Terms §7.2)
export const TAX_RATE = 0;
export const CANCELLATION_FEE_TIERS: Array<{ moreThanHours: number; fee: number }> = [];

/**
 * Computes the customer-facing 15% platform fee on service price only,
 * excluding spare parts, materials, and taxes (Customer Terms §4.2).
 */
export function calculatePlatformFeePaise(serviceSubtotalPaise: number): number {
  const safeBase = assertValidPaise(serviceSubtotalPaise, false);
  return Math.round(safeBase * PLATFORM_FEE_RATE);
}

export function isCategoryArchivable(hasHistoricalBookings: boolean): {
  canDelete: boolean;
  recommendedAction: 'DELETE' | 'DEACTIVATE';
} {
  if (hasHistoricalBookings) {
    return { canDelete: false, recommendedAction: 'DEACTIVATE' };
  }
  return { canDelete: true, recommendedAction: 'DELETE' };
}
