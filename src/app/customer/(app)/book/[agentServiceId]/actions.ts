'use server';

import { db } from '@/lib/db';

export async function quoteBooking(agentServiceId: string): Promise<{
  totalPaise: number;
  error?: string;
}> {
  const item = await db.agentService.findUnique({ where: { id: agentServiceId } });
  if (!item || !item.isActive) {
    return { totalPaise: 0, error: 'Service is unavailable.' };
  }
  return { totalPaise: item.price };
}

export async function getSlots(): Promise<Array<{ start: string; end: string }>> {
  return [];
}

export async function confirmBooking(): Promise<{ bookingId?: string; error?: string }> {
  return { error: 'Booking confirmation requires an active database and approved slot policy.' };
}

export async function reportBookingError(_message: string): Promise<void> {
  // Audit hook placeholder
}
