'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function updateSupportTicket(ticketId: string, formData: FormData): Promise<void> {
  await requireAdmin();
  const status = formData.get('status');
  if (status !== 'OPEN' && status !== 'IN_REVIEW' && status !== 'RESOLVED') return;
  await db.supportTicket.update({ where: { id: ticketId }, data: { status } });
  revalidatePath('/admin/support');
}
