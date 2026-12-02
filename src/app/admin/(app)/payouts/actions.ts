'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';

export async function markPayoutPaid(
  payoutId: string,
  reference?: string
): Promise<{ error?: string }> {
  await db.payout.update({
    where: { id: payoutId },
    data: { status: 'PAID', reference: reference ?? null },
  });
  revalidatePath('/admin/payouts');
  return {};
}
