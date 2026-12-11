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
  payoutAccount: string,
  bankIfsc = ""
): Promise<ActionResult> {
  const session = await requireApprovedAgent();
  const normalized = payoutAccount.trim();
  const upi = /^[a-z0-9._-]{2,}@[a-z]{2,}$/i;
  const bankAccount = /^\d{9,18}$/;
  const ifsc = /^[A-Z]{4}0[A-Z0-9]{6}$/i;
  if (!normalized || (!upi.test(normalized) && !bankAccount.test(normalized))) {
    return { ok: false, error: 'Enter a valid UPI ID or bank account number.' };
  }
  if (bankAccount.test(normalized) && !ifsc.test(bankIfsc.trim())) {
    return { ok: false, error: 'Enter a valid IFSC code for the bank account.' };
  }
  const agent = await db.agentProfile.findUnique({ where: { userId: session.sub }, select: { id: true } });
  if (!agent) return { ok: false, error: 'Professional profile not found.' };
  await db.agentProfile.update({
    where: { id: agent.id },
    data: { payoutAccount: normalized },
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
  const session = await requireApprovedAgent();
  const profile = await db.agentProfile.findUnique({ where: { id: agentId }, select: { userId: true } });
  if (!profile || profile.userId !== session.sub) return { ok: false, error: 'Forbidden: cannot modify another professional schedule.' };
  if (!(startAt instanceof Date) || !(endAt instanceof Date) || Number.isNaN(startAt.getTime()) || Number.isNaN(endAt.getTime()) || endAt <= startAt) {
    return { ok: false, error: 'Time off must have a valid start before its end.' };
  }
  const overlap = await db.agentTimeOff.findFirst({
    where: { agentId, startAt: { lt: endAt }, endAt: { gt: startAt } },
    select: { id: true },
  });
  if (overlap) return { ok: false, error: 'This time-off period overlaps an existing period.' };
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
  const session = await requireApprovedAgent();
  if (!Number.isInteger(dayOfWeek) || dayOfWeek < 0 || dayOfWeek > 6) return { ok: false, error: 'Choose a valid weekday.' };
  const profile = await db.agentProfile.findUnique({ where: { id: agentId }, select: { userId: true } });
  if (!profile || profile.userId !== session.sub) return { ok: false, error: 'Forbidden: cannot modify another professional schedule.' };
  const timePattern = /^([01]\d|2[0-3]):[0-5]\d$/;
  if (!isClosed && (!timePattern.test(startTime) || !timePattern.test(endTime) || endTime <= startTime)) {
    return { ok: false, error: 'Working hours must use valid 24-hour times with end after start.' };
  }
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
