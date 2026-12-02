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

export function isCategoryArchivable(hasHistoricalBookings: boolean): {
  canDelete: boolean;
  recommendedAction: 'DELETE' | 'DEACTIVATE';
} {
  if (hasHistoricalBookings) {
    return { canDelete: false, recommendedAction: 'DEACTIVATE' };
  }
  return { canDelete: true, recommendedAction: 'DELETE' };
}
