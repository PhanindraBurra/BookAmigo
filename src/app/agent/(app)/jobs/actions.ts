'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireApprovedAgent } from '@/lib/auth';
import type { BookingStatus } from '@/generated/prisma/client';
import type { ActionResult } from '@/lib/actionResult';

export async function acceptJob(bookingId: string): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { ok: false, error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status: 'ASSIGNED' } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return { ok: true };
}

export async function rejectJob(bookingId: string): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { ok: false, error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status: 'CANCELLED' } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return { ok: true };
}

export async function advanceJobStatus(
  bookingId: string,
  status: BookingStatus
): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const booking = await db.booking.findUnique({ where: { id: bookingId }, include: { agent: true } });
  if (!booking || booking.agent?.userId !== session.sub) {
    return { ok: false, error: 'Forbidden: job not assigned to this professional.' };
  }
  await db.booking.update({ where: { id: bookingId }, data: { status } });
  revalidatePath(`/agent/jobs/${bookingId}`);
  return { ok: true };
}

export async function reportLiveLocation(
  _bookingId: string,
  _lat: number,
  _lng: number
): Promise<{ error?: string }> {
  return {};
}
