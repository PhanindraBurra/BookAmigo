'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { BookingStatus } from '@/generated/prisma/client';
import type { ActionResult } from '@/lib/actionResult';

export async function overrideBookingStatus(
  bookingId: string,
  formData: FormData
): Promise<void> {
  await requireAdmin();
  const status = formData.get('status') as BookingStatus;
  if (!status) return;
  await db.booking.update({
    where: { id: bookingId },
    data: { status },
  });
  revalidatePath('/admin/bookings');
}
