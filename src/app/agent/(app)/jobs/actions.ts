'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireApprovedAgent } from '@/lib/auth';
import type { BookingStatus } from '@/generated/prisma/client';

export async function acceptJob(bookingId: string): Promise<{ error?: string }> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status: 'ASSIGNED' } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return {};
}

export async function rejectJob(bookingId: string): Promise<{ error?: string }> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status: 'CANCELLED' } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return {};
}

export async function advanceJobStatus(
  bookingId: string,
  status: BookingStatus
): Promise<{ error?: string }> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return {};
}

export async function reportLiveLocation(
  _bookingId: string,
  _lat: number,
  _lng: number
): Promise<{ error?: string }> {
  return {};
}
