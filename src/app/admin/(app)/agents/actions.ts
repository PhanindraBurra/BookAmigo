'use server';

import { revalidatePath } from 'next/cache';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function verifyAgentDocument(
  agentId: string,
  verified: boolean,
  _formData?: FormData,
): Promise<void> {
  const admin = await requireAdmin();
  const rows = await db
    .$queryRawUnsafe<Array<{ verificationDocPath: string | null }>>(
      `SELECT "verificationDocPath" FROM public."AgentProfile" WHERE id = $1 LIMIT 1`,
      agentId,
    )
    .catch(() => []);
  const docPath = rows[0]?.verificationDocPath ?? null;
  if (verified && !docPath) {
    redirect('/admin/agents?notice=No+ID+document+uploaded+yet+for+this+professional.');
  }
  await db
    .$executeRawUnsafe(
      `UPDATE public."AgentProfile"
       SET "verificationDocVerified" = $2,
           "verificationDocVerifiedAt" = CASE WHEN $2 THEN NOW() ELSE NULL END,
           "verificationDocVerifiedBy" = CASE WHEN $2 THEN $3 ELSE NULL END,
           "updatedAt" = NOW()
       WHERE id = $1`,
      agentId,
      verified,
      admin.userId,
    )
    .catch(() => undefined);

  await db.auditLog
    .create({
      data: {
        actorId: admin.userId,
        action: verified ? 'AGENT_DOC_VERIFIED' : 'AGENT_DOC_UNVERIFIED',
        entity: 'AgentProfile',
        targetType: 'AgentProfile',
        targetId: agentId,
      },
    })
    .catch(() => undefined);

  revalidatePath('/admin/agents');
  revalidatePath('/admin/dashboard');
  redirect(
    verified
      ? '/admin/agents?notice=Document+marked+verified.+You+can+now+approve+this+professional.'
      : '/admin/agents?notice=Document+verification+cleared.',
  );
}

export async function setAgentVerification(
  agentId: string,
  status: 'APPROVED' | 'REJECTED',
  _formData?: FormData,
): Promise<void> {
  const admin = await requireAdmin();
  if (status === 'APPROVED') {
    const rows = await db
      .$queryRawUnsafe<
        Array<{ verificationDocPath: string | null; verificationDocVerified: boolean | null }>
      >(
        `SELECT "verificationDocPath", "verificationDocVerified" FROM public."AgentProfile" WHERE id = $1 LIMIT 1`,
        agentId,
      )
      .catch(() => []);
    const row = rows[0];
    if (row && (!row.verificationDocPath || !row.verificationDocVerified)) {
      redirect(
        '/admin/agents?notice=Please+view+and+verify+the+agent+ID+document+before+approving.',
      );
    }
  }
  await db.agentProfile.update({
    where: { id: agentId },
    data: { status, verificationStatus: status },
  });
  await db.auditLog
    .create({
      data: {
        actorId: admin.userId,
        action: status === 'APPROVED' ? 'AGENT_APPROVED' : 'AGENT_REJECTED',
        entity: 'AgentProfile',
        targetType: 'AgentProfile',
        targetId: agentId,
      },
    })
    .catch(() => undefined);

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
