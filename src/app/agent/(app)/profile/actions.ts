'use server';

import { revalidatePath } from 'next/cache';
import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { requireApprovedAgent } from '@/lib/auth';
import type { ActionResult } from '@/lib/actionResult';

export async function updateBaseLocation(
  agentId: string,
  lat: number,
  lng: number,
  coverageRadius = 10
): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const profile = await db.agentProfile.findUnique({ where: { id: agentId } });
  if (!profile || profile.userId !== session.sub) {
    return { ok: false, error: 'Forbidden: cannot modify another professional profile.' };
  }
  await db.agentProfile.update({
    where: { id: agentId },
    data: { baseLat: lat, baseLng: lng, coverageRadius },
  });
  revalidatePath('/agent/profile');
  return { ok: true };
}

export async function updatePayoutDetails(
  agentId: string,
  payoutAccount: string
): Promise<ActionResult> {
  await db.agentProfile.update({
    where: { id: agentId },
    data: { payoutAccount },
  });
  revalidatePath('/agent/profile');
  return { ok: true };
}

export async function addTimeOff(
  agentId: string,
  startAt: Date,
  endAt: Date,
  reason?: string
): Promise<ActionResult> {
  await db.agentTimeOff.create({
    data: { agentId, startAt, endAt, reason },
  });
  revalidatePath('/agent/profile');
  return { ok: true };
}

export async function removeTimeOff(id: string): Promise<ActionResult> {
  await db.agentTimeOff.delete({ where: { id } });
  revalidatePath('/agent/profile');
  return { ok: true };
}

export async function setAvailability(
  agentId: string,
  dayOfWeek: number,
  startTime: string,
  endTime: string,
  isClosed: boolean
): Promise<ActionResult> {
  await db.agentWeeklyHour.upsert({
    where: { agentId_dayOfWeek: { agentId, dayOfWeek } },
    update: { startTime, endTime, isClosed },
    create: { agentId, dayOfWeek, startTime, endTime, isClosed },
  });
  revalidatePath('/agent/profile');
  return { ok: true };
}

export async function agentLogout(): Promise<void> {
  const jar = await cookies();
  jar.delete('ba_session');
  redirect('/agent/login');
}

export const logout = agentLogout;

export async function addService(
  agentId: string,
  serviceId: string,
  price: number
): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const profile = await db.agentProfile.findUnique({ where: { id: agentId } });
  if (!profile || profile.userId !== session.sub) {
    return { ok: false, error: 'Forbidden: cannot modify another professional profile.' };
  }
  await db.agentService.upsert({
    where: { agentId_serviceId: { agentId, serviceId } },
    update: { price: Math.round(price), isActive: true },
    create: { agentId, serviceId, price: Math.round(price), isActive: true },
  });
  revalidatePath('/agent/profile');
  return { ok: true };
}
