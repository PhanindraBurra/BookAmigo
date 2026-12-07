'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { ActionResult } from '@/lib/actionResult';

export async function saveCoupon(
  _prev: unknown,
  formData: FormData
): Promise<ActionResult> {
  await requireAdmin();
  const code = String(formData.get('code') ?? '').trim().toUpperCase();
  const discount = Number(formData.get('discount') ?? 0);
  const isPercent = formData.get('isPercent') === 'true';
  if (!code || !Number.isFinite(discount) || discount <= 0) {
    return { ok: false, error: 'Valid coupon code and positive discount are required.' };
  }
  await db.coupon.upsert({
    where: { code },
    update: { discount: Math.round(discount), isPercent, isActive: true },
    create: { code, discount: Math.round(discount), isPercent, isActive: true },
  });
  revalidatePath('/admin/coupons');
  return { ok: true };
}

export async function toggleCouponActive(couponId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const coupon = await db.coupon.findUnique({ where: { id: couponId }, select: { active: true, isActive: true } });
  if (!coupon) return;
  const nextActive = !coupon.active;
  await db.coupon.update({
    where: { id: couponId },
    data: { active: nextActive, isActive: nextActive },
  });
  revalidatePath('/admin/coupons');
}
