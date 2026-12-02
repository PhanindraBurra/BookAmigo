import { assertValidPaise } from './money';

export interface CouponRecord {
  code: string;
  discount: number;
  isPercent: boolean;
  maxUses: number | null;
  usedCount: number;
  isActive: boolean;
  expiresAt: Date | null;
}

export function computeCouponDiscountPaise(params: {
  coupon: CouponRecord;
  bookingAmountPaise: number;
  now?: Date;
}): number {
  const amount = assertValidPaise(params.bookingAmountPaise, false);
  const { coupon } = params;
  const now = params.now ?? new Date();

  if (!coupon.isActive) {
    throw new Error('Coupon is inactive.');
  }
  if (coupon.expiresAt && coupon.expiresAt.getTime() <= now.getTime()) {
    throw new Error('Coupon has expired.');
  }
  if (coupon.maxUses !== null && coupon.usedCount >= coupon.maxUses) {
    throw new Error('Coupon redemption limit reached.');
  }

  const rawDiscount = coupon.isPercent
    ? Math.round((amount * coupon.discount) / 100)
    : coupon.discount;

  return Math.min(assertValidPaise(rawDiscount, false), amount);
}

export function couponBenefit(coupon: { discount: number; isPercent: boolean }): string {
  return coupon.isPercent ? `${coupon.discount}% off` : `₹${Math.round(coupon.discount / 100)} off`;
}

export function couponTerms(coupon: { maxUses?: number | null; expiresAt?: Date | null }): string {
  const parts: string[] = [];
  if (coupon.maxUses) parts.push(`Max ${coupon.maxUses} uses`);
  if (coupon.expiresAt) parts.push(`Valid until ${coupon.expiresAt.toISOString().slice(0, 10)}`);
  return parts.join(' · ') || 'Standard terms apply';
}
