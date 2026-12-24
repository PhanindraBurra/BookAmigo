'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function setAgentVerification(agentId: string, status: 'APPROVED' | 'REJECTED'): Promise<void> {
  await requireAdmin();
  await db.agentProfile.update({
    where: { id: agentId },
    data: { status, verificationStatus: status },
  });
  revalidatePath('/admin/agents');
  revalidatePath('/admin/dashboard');
  revalidatePath('/admin/payouts');
}

export async function toggleAgentSuspension(userId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const user = await db.user.findUnique({ where: { id: userId }, select: { isSuspended: true } });
  if (!user) return;
  await db.user.update({
    where: { id: userId },
    data: { isSuspended: !user.isSuspended },
  });
  revalidatePath('/admin/agents');
  revalidatePath('/admin/dashboard');
}
