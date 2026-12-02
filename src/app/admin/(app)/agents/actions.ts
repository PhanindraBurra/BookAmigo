'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function setAgentVerification(agentId: string, status: 'APPROVED' | 'REJECTED'): Promise<void> {
  await requireAdmin();
  await db.agentProfile.update({
    where: { id: agentId },
    data: { status },
  });
  revalidatePath('/admin/agents');
}

export async function toggleAgentSuspension(agentId: string, suspend: boolean): Promise<void> {
  await requireAdmin();
  await db.agentProfile.update({
    where: { id: agentId },
    data: { status: suspend ? 'SUSPENDED' : 'APPROVED' },
  });
  revalidatePath('/admin/agents');
}
