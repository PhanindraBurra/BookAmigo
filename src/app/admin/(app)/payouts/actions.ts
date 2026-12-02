'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function markPayoutPaid(
  payoutId: string,
  reference?: string
): Promise<{ error?: string }> {
  await requireAdmin();
  await db.payout.update({
    where: { id: payoutId },
    data: { status: 'PAID', reference: reference ?? null },
  });
  revalidatePath('/admin/payouts');
  return {};
}
