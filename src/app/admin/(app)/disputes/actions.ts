'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function openDispute(bookingId: string): Promise<void> {
  await requireAdmin();
  await db.booking.update({ where: { id: bookingId }, data: { status: 'DISPUTED' } });
  revalidatePath('/admin/disputes');
}

export async function advanceDispute(bookingId: string): Promise<void> {
  await requireAdmin();
  await db.booking.update({ where: { id: bookingId }, data: { status: 'DISPUTED' } });
  revalidatePath('/admin/disputes');
}

export async function resolveDispute(bookingId: string): Promise<void> {
  await requireAdmin();
  await db.booking.update({ where: { id: bookingId }, data: { status: 'COMPLETED' } });
  revalidatePath('/admin/disputes');
}
