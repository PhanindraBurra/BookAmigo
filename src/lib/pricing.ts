import { assertValidPaise } from './money';
import { assertRole, type SessionPayload } from './auth';

export interface ServicePriceInput {
  basePricePaise: number;
  adminSession: SessionPayload;
}

export function validateServiceBasePrice({ basePricePaise, adminSession }: ServicePriceInput): number {
  assertRole(adminSession, ['ADMIN']);
  return assertValidPaise(basePricePaise, false);
}

export const PLATFORM_FEE_RATE = 0;
export const TAX_RATE = 0;
export const CANCELLATION_FEE_TIERS: Array<{ hoursBefore: number; feePaise: number }> = [];

export function isCategoryArchivable(hasHistoricalBookings: boolean): {
  canDelete: boolean;
  recommendedAction: 'DELETE' | 'DEACTIVATE';
} {
  if (hasHistoricalBookings) {
    return { canDelete: false, recommendedAction: 'DEACTIVATE' };
  }
  return { canDelete: true, recommendedAction: 'DELETE' };
}
