'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function toggleCustomerStatus(userId: string, isSuspended: boolean): Promise<void> {
  await requireAdmin();
  await db.user.update({
    where: { id: userId },
    data: { isSuspended },
  });
  revalidatePath('/admin/customers');
}
