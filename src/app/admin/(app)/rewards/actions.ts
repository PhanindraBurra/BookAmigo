'use server';

import crypto from 'node:crypto';
import { revalidatePath } from 'next/cache';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { requireSuperAdmin } from '@/lib/auth';
import { sendFcmNotification } from '@/lib/firebaseAdmin';

const ALLOWED_REWARD_TYPES = new Set([
  'EARNED',
  'ADJUSTMENT',
]);

export async function assignManualAgentReward(formData: FormData): Promise<void> {
  const superAdmin = await requireSuperAdmin();
  const agentId = String(formData.get('agentId') ?? '').trim();
  const rewardType = String(formData.get('rewardType') ?? 'ADJUSTMENT').trim().toUpperCase();
  const title = String(formData.get('title') ?? '').trim();
  const reason = String(formData.get('reason') ?? '').trim();
  const bookingId = String(formData.get('bookingId') ?? '').trim() || null;
  const confirmSubmit = String(formData.get('confirmSubmit') ?? '').trim();
  const submissionToken = String(formData.get('submissionToken') ?? '').trim();
  const pointsRaw = Number(formData.get('pointsDelta') ?? 0);
  const pointsDelta = Number.isFinite(pointsRaw) ? Math.trunc(pointsRaw) : 0;

  if (!agentId) {
    redirect('/admin/rewards?error=' + encodeURIComponent('Agent selection is required.'));
  }
  if (confirmSubmit !== 'confirmed') {
    redirect(
      `/admin/rewards?agentId=${encodeURIComponent(agentId)}&error=` +
        encodeURIComponent('Please tick the confirmation checkbox before assigning a reward.')
    );
  }
  if (!ALLOWED_REWARD_TYPES.has(rewardType)) {
    redirect(
      `/admin/rewards?agentId=${encodeURIComponent(agentId)}&error=` +
        encodeURIComponent('Invalid reward type selected.')
    );
  }
  if (!title || title.length < 3 || !reason || reason.length < 4) {
    redirect(
      `/admin/rewards?agentId=${encodeURIComponent(agentId)}&error=` +
        encodeURIComponent('Reward title and reason are required.')
    );
  }
  if (pointsDelta < 1 || pointsDelta > 100000) {
    redirect(
      `/admin/rewards?agentId=${encodeURIComponent(agentId)}&error=` +
        encodeURIComponent('Reward points must be a whole number between 1 and 100,000.')
    );
  }

  const eventKey = `superadmin-reward-${submissionToken || crypto.randomUUID()}`;
  const existing = await db.agentRewardEntry.findFirst({
    where: { agentId, eventKey },
    select: { id: true, referenceCode: true },
  });
  if (existing) {
    redirect(
      `/admin/rewards?agentId=${encodeURIComponent(agentId)}&notice=` +
        encodeURIComponent(`Reward ${existing.referenceCode} was already recorded (duplicate prevented).`)
    );
  }

  const agent = await db.agentProfile.findUnique({
    where: { id: agentId },
    select: {
      id: true,
      userId: true,
      name: true,
      user: { select: { id: true, isDeleted: true } },
    },
  });
  if (!agent || agent.user.isDeleted) {
    redirect('/admin/rewards?error=' + encodeURIComponent('Selected Agent account was not found.'));
  }

  if (bookingId) {
    const booking = await db.booking.findFirst({
      where: { id: bookingId, agentId },
      select: { id: true },
    });
    if (!booking) {
      redirect(
        `/admin/rewards?agentId=${encodeURIComponent(agentId)}&error=` +
          encodeURIComponent('Selected booking does not belong to this Agent.')
      );
    }
  }

  const referenceCode = `RWD-${crypto.randomUUID().replace(/-/g, '').slice(0, 6).toUpperCase()}`;
  const notificationBody = `You received ${pointsDelta} reward points (${title}) from BookAmigo Super Admin. Reason: ${reason}`;

  await db.$transaction(async (tx) => {
    const entry = await tx.agentRewardEntry.create({
      data: {
        agentId,
        bookingId,
        referenceCode,
        title: title.slice(0, 100),
        rewardType,
        pointsDelta,
        status: 'CREDITED',
        reason: reason.slice(0, 400),
        eventKey,
        createdByAdminId: superAdmin.userId,
      },
    });

    await tx.auditLog.create({
      data: {
        actorId: superAdmin.userId,
        action: 'SUPER_ADMIN_MANUAL_REWARD_ASSIGNED',
        entity: 'AgentRewardEntry',
        entityId: entry.id,
        targetType: 'AgentProfile',
        targetId: agentId,
        reason: reason.slice(0, 400),
        metadata: {
          referenceCode,
          rewardType,
          pointsDelta,
          title,
          bookingId,
        },
      },
    });

    await tx.notification.create({
      data: {
        userId: agent.userId,
        title: 'New Reward Credited',
        body: notificationBody,
        category: 'BOOKING',
        deepLinkScreen: 'AGENT_REWARDS',
        bookingId,
        referenceCode,
        eventKey: `notif-${eventKey}`,
      },
    });
  });

  const tokens = await db.deviceToken
    .findMany({ where: { userId: agent.userId }, select: { token: true } })
    .catch(() => []);
  for (const row of tokens) {
    await sendFcmNotification({
      token: row.token,
      title: 'New Reward Credited',
      body: notificationBody,
      data: {
        type: 'AGENT_REWARD_CREDITED',
        referenceCode,
        openScreen: 'AGENT_REWARDS',
      },
    }).catch(() => null);
  }

  revalidatePath('/admin/rewards');
  redirect(
    `/admin/rewards?agentId=${encodeURIComponent(agentId)}&notice=` +
      encodeURIComponent(`Reward ${referenceCode} (+${pointsDelta} pts) credited to ${agent.name ?? 'Agent'}.`)
  );
}
