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
