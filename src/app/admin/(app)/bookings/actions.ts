'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { BookingStatus } from '@/generated/prisma/client';

export async function overrideBookingStatus(
  bookingId: string,
  status: BookingStatus
): Promise<{ error?: string }> {
  await requireAdmin();
  await db.booking.update({
    where: { id: bookingId },
    data: { status },
  });
  revalidatePath('/admin/bookings');
  return {};
}
