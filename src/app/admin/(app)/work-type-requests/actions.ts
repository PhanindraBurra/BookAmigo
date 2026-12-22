'use server';

import { revalidatePath } from 'next/cache';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { requireSuperAdmin } from '@/lib/auth';
import { sendFcmNotification } from '@/lib/firebaseAdmin';
import { workTypeDisplayLabel } from '@/lib/workTypes';

interface RpcDecisionResult {
  status: 'APPROVED' | 'REJECTED';
  requestId: string;
  referenceCode: string;
  agentId: string;
  agentUserId: string;
  approvedWorkType?: string;
  currentWorkType?: string;
  rejectionReason?: string;
}

export async function decideWorkTypeChangeRequest(formData: FormData): Promise<void> {
  const superAdmin = await requireSuperAdmin();
  const requestId = String(formData.get('requestId') ?? '').trim();
  const decision = String(formData.get('decision') ?? '').trim().toUpperCase();
  const rejectionReason = String(formData.get('rejectionReason') ?? '').trim();

  if (!requestId || (decision !== 'APPROVE' && decision !== 'REJECT')) {
    redirect('/admin/work-type-requests?error=' + encodeURIComponent('Invalid work type decision parameters.'));
  }
  if (decision === 'REJECT' && rejectionReason.length < 3) {
    redirect(
      `/admin/work-type-requests?inspect=${encodeURIComponent(requestId)}&error=` +
        encodeURIComponent('Please enter a clear rejection reason (minimum 3 characters).')
    );
  }

  let result: RpcDecisionResult | null = null;
  try {
    const rows = await db.$queryRawUnsafe<Array<{ res: RpcDecisionResult }>>(
      'SELECT public.bookamigo_approve_work_type_request($1::text, $2::text, $3::text, $4::text) AS res',
      requestId,
      superAdmin.userId,
      decision,
      decision === 'REJECT' ? rejectionReason : null
    );
    result = rows?.[0]?.res ?? null;
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'Unable to process work type decision.';
    const friendly = msg.includes('REQUEST_ALREADY_PROCESSED')
      ? 'This work type change request has already been processed.'
      : msg.includes('SUPER_ADMIN_REQUIRED')
      ? 'Super Admin permission is required for work type decisions.'
      : 'Unable to save the work type decision. Please try again.';
    redirect(
      `/admin/work-type-requests?inspect=${encodeURIComponent(requestId)}&error=${encodeURIComponent(friendly)}`
    );
  }

  if (result?.agentUserId) {
    const isApproved = result.status === 'APPROVED';
    const approvedLabel = workTypeDisplayLabel(result.approvedWorkType);
    const title = isApproved ? 'Work Type Change Approved' : 'Work Type Change Rejected';
    const body = isApproved
      ? `Your work type change request has been approved. Your active work type is now ${approvedLabel}.`
      : `Your work type change request was rejected. Reason: ${result.rejectionReason ?? rejectionReason}. Your active work type remains unchanged.`;

    await db.notification
      .create({
        data: {
          userId: result.agentUserId,
          title,
          body,
          category: 'BOOKING',
          deepLinkScreen: 'AGENT_DASHBOARD',
          referenceCode: result.referenceCode,
          eventKey: `work-type-${result.status.toLowerCase()}-${result.requestId}`,
        },
      })
      .catch(() => null);

    const tokens = await db.deviceToken
      .findMany({ where: { userId: result.agentUserId }, select: { token: true } })
      .catch(() => []);
    for (const row of tokens) {
      await sendFcmNotification({
        token: row.token,
        title,
        body,
        data: {
          type: `WORK_TYPE_${result.status}`,
          requestId: result.requestId,
          referenceCode: result.referenceCode,
          openScreen: 'AGENT_DASHBOARD',
        },
      }).catch(() => null);
    }
  }

  revalidatePath('/admin/work-type-requests');
  revalidatePath('/admin/agents');
  const notice =
    result?.status === 'APPROVED'
      ? `Approved ${result.referenceCode}. Agent active work type updated to ${workTypeDisplayLabel(result.approvedWorkType)}.`
      : `Rejected ${result?.referenceCode ?? 'request'}. Agent work type remains unchanged.`;
  redirect(`/admin/work-type-requests?inspect=${encodeURIComponent(requestId)}&notice=${encodeURIComponent(notice)}`);
}
