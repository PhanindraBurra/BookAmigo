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

export async function updateExtraWorkReportStatus(
  reportId: string,
  nextStatus: 'DEDUCTED_FROM_NEXT_WORK' | 'DISMISSED',
  _formData?: FormData,
): Promise<void> {
  await requireAdmin();
  await db.$executeRawUnsafe(
    `UPDATE public."ExtraWorkReport" SET status = $2, "updatedAt" = NOW() WHERE id = $1`,
    reportId,
    nextStatus,
  );
  if (nextStatus === 'DISMISSED') {
    await db.$executeRawUnsafe(
      `UPDATE public."AgentEarningEntry"
       SET status = 'DISMISSED', "updatedAt" = NOW()
       WHERE "entryType" = 'EXTRA_WORK_RECOVERY_DEDUCTION'
         AND "eventKey" = (SELECT 'extra_work_deduction:' || "bookingId" FROM public."ExtraWorkReport" WHERE id = $1 LIMIT 1)`,
      reportId,
    ).catch(() => undefined);
  }
  revalidatePath('/admin/payouts');
  revalidatePath('/admin/bookings');
}
