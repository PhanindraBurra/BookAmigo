'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function openDispute(formData: FormData): Promise<void> {
  await requireAdmin();
  const bookingId = formData.get('bookingId');
  if (typeof bookingId !== 'string' || !bookingId) return;
  const raisedBy = formData.get('raisedBy');
  const category = formData.get('category');
  await db.dispute.create({
    data: {
      bookingId,
      raisedBy: typeof raisedBy === 'string' && raisedBy ? raisedBy : 'admin',
      category: typeof category === 'string' && category ? category : 'general',
      reason: typeof category === 'string' && category ? category : 'Dispute opened by admin',
    },
  });
  await db.booking.update({ where: { id: bookingId }, data: { status: 'DISPUTED' } });
  revalidatePath('/admin/disputes');
}

export async function advanceDispute(disputeId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  await db.dispute.update({
    where: { id: disputeId },
    data: { status: 'UNDER_REVIEW' },
  });
  revalidatePath('/admin/disputes');
}

export async function resolveDispute(disputeId: string, formData?: FormData): Promise<void> {
  await requireAdmin();
  const resolution = formData?.get('resolution');
  const dispute = await db.dispute.update({
    where: { id: disputeId },
    data: {
      status: 'RESOLVED',
      resolution: typeof resolution === 'string' && resolution ? resolution : 'Resolved by admin',
    },
  });
  await db.booking.update({ where: { id: dispute.bookingId }, data: { status: 'COMPLETED' } });
  revalidatePath('/admin/disputes');
}
