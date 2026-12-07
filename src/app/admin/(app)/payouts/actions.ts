'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { ActionResult } from '@/lib/actionResult';

export async function markPayoutPaid(formData: FormData): Promise<ActionResult> {
  await requireAdmin();
  const payoutId = String(formData.get('payoutId') ?? '').trim();
  const reference = String(formData.get('reference') ?? '').trim() || null;
  if (!payoutId) {
    return { ok: false, error: 'Payout ID is required.' };
  }
  await db.payout.update({
    where: { id: payoutId },
    data: { status: 'PAID', reference },
  });
  revalidatePath('/admin/payouts');
  return { ok: true };
}
