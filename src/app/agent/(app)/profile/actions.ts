'use server';

import { revalidatePath } from 'next/cache';
import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { requireApprovedAgent } from '@/lib/auth';

export async function updateBaseLocation(
  agentId: string,
  lat: number,
  lng: number,
  coverageRadius = 10
): Promise<{ error?: string }> {
  const session = await requireApprovedAgent();
  const profile = await db.agentProfile.findUnique({ where: { id: agentId } });
  if (!profile || profile.userId !== session.sub) {
    return { error: 'Forbidden: cannot modify another professional profile.' };
  }
  await db.agentProfile.update({
    where: { id: agentId },
    data: { baseLat: lat, baseLng: lng, coverageRadius },
  });
  revalidatePath('/agent/profile');
  return {};
}

export async function updatePayoutDetails(
  agentId: string,
  payoutAccount: string
): Promise<{ error?: string }> {
  await db.agentProfile.update({
    where: { id: agentId },
    data: { payoutAccount },
  });
  revalidatePath('/agent/profile');
  return {};
}

export async function addTimeOff(
  agentId: string,
  startAt: Date,
  endAt: Date,
  reason?: string
): Promise<{ error?: string }> {
  await db.agentTimeOff.create({
    data: { agentId, startAt, endAt, reason },
  });
  revalidatePath('/agent/profile');
  return {};
}

export async function removeTimeOff(id: string): Promise<{ error?: string }> {
  await db.agentTimeOff.delete({ where: { id } });
  revalidatePath('/agent/profile');
  return {};
}

export async function setAvailability(
  agentId: string,
  dayOfWeek: number,
  startTime: string,
  endTime: string,
  isClosed: boolean
): Promise<{ error?: string }> {
  await db.agentWeeklyHour.upsert({
    where: { agentId_dayOfWeek: { agentId, dayOfWeek } },
    update: { startTime, endTime, isClosed },
    create: { agentId, dayOfWeek, startTime, endTime, isClosed },
  });
  revalidatePath('/agent/profile');
  return {};
}

export async function agentLogout(): Promise<void> {
  const jar = await cookies();
  jar.delete('ba_session');
  redirect('/agent/login');
}
