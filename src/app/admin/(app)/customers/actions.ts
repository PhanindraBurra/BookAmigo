'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function toggleCustomerStatus(userId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const user = await db.user.findUnique({ where: { id: userId }, select: { isSuspended: true } });
  if (!user) return;
  await db.user.update({
    where: { id: userId },
    data: { isSuspended: !user.isSuspended },
  });
  revalidatePath('/admin/customers');
}
