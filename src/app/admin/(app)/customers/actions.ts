'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';

export async function toggleCustomerStatus(userId: string, isSuspended: boolean): Promise<void> {
  await db.user.update({
    where: { id: userId },
    data: { isSuspended },
  });
  revalidatePath('/admin/customers');
}
