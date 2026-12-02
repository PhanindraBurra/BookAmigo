'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function saveCoupon(
  _prev: unknown,
  formData: FormData
): Promise<{ error?: string }> {
  await requireAdmin();
  const code = String(formData.get('code') ?? '').trim().toUpperCase();
  const discount = Number(formData.get('discount') ?? 0);
  const isPercent = formData.get('isPercent') === 'true';
  if (!code || !Number.isFinite(discount) || discount <= 0) {
    return { error: 'Valid coupon code and positive discount are required.' };
  }
  await db.coupon.upsert({
    where: { code },
    update: { discount: Math.round(discount), isPercent, isActive: true },
    create: { code, discount: Math.round(discount), isPercent, isActive: true },
  });
  revalidatePath('/admin/coupons');
  return {};
}

export async function toggleCouponActive(couponId: string, isActive: boolean): Promise<void> {
  await requireAdmin();
  await db.coupon.update({
    where: { id: couponId },
    data: { isActive },
  });
  revalidatePath('/admin/coupons');
}
