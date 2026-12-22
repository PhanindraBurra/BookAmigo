'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function openDispute(formData: FormData): Promise<void> {
  await requireAdmin();
  const bookingId = formData.get('bookingId');
  if (typeof bookingId !== 'string' || !bookingId) return;
  const raisedBy = formData.get('raisedBy');
  const category = formData.get('category');
  await db.dispute.create({
    data: {
      bookingId,
      raisedBy: typeof raisedBy === 'string' && raisedBy ? raisedBy : 'admin',
      category: typeof category === 'string' && category ? category : 'general',
      reason: typeof category === 'string' && category ? category : 'Dispute opened by admin',
    },
  });
  await db.booking.update({ where: { id: bookingId }, data: { status: 'DISPUTED' } });
  revalidatePath('/admin/disputes');
}

export async function advanceDispute(disputeId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  await db.dispute.update({
    where: { id: disputeId },
    data: { status: 'UNDER_REVIEW' },
  });
  revalidatePath('/admin/disputes');
}

export async function resolveDispute(disputeId: string, formData?: FormData): Promise<void> {
  await requireAdmin();
  const resolution = formData?.get('resolution');
  const dispute = await db.dispute.update({
    where: { id: disputeId },
    data: {
      status: 'RESOLVED',
      resolution: typeof resolution === 'string' && resolution ? resolution : 'Resolved by admin',
    },
  });
  await db.booking.update({ where: { id: dispute.bookingId }, data: { status: 'COMPLETED' } });
  revalidatePath('/admin/disputes');
}

const ALLOWED_SUPPORT_STATUSES = new Set(['OPEN', 'IN_REVIEW', 'RESOLVED', 'CLOSED']);

export async function updateSupportTicketStatus(ticketId: string, formData?: FormData): Promise<void> {
  const admin = await requireAdmin();
  const rawStatus = formData?.get('status');
  const nextStatus =
    typeof rawStatus === 'string' && ALLOWED_SUPPORT_STATUSES.has(rawStatus.trim().toUpperCase())
      ? rawStatus.trim().toUpperCase()
      : 'IN_REVIEW';
  const rawNote = formData?.get('adminNote');
  const adminNote = typeof rawNote === 'string' ? rawNote.trim().slice(0, 600) : '';

  const updated = await db.supportTicket.update({
    where: { id: ticketId },
    data: {
      status: nextStatus,
      adminNote: adminNote || undefined,
    },
    select: {
      id: true,
      caseReference: true,
      userId: true,
      userRole: true,
      bookingId: true,
      status: true,
    },
  });

  await db.auditLog.create({
    data: {
      actorId: admin.userId,
      action: 'SUPPORT_TICKET_UPDATED',
      entity: 'SupportTicket',
      entityId: updated.id,
      reason: adminNote || `Status changed to ${nextStatus}`,
      metadata: {
        status: nextStatus,
        caseReference: updated.caseReference,
      },
    },
  });

  const caseLabel = updated.caseReference ?? `#${updated.id.slice(-8).toUpperCase()}`;
  await db.notification.create({
    data: {
      userId: updated.userId,
      title: `Support Case ${caseLabel} Updated`,
      body: adminNote
        ? `Status is now ${nextStatus.replaceAll('_', ' ')}: ${adminNote}`
        : `Your payment support case is now ${nextStatus.replaceAll('_', ' ')}.`,
      category: 'PAYMENT',
      deepLinkScreen: updated.userRole === 'AGENT' ? 'AGENT_PAYMENT_SUPPORT' : 'SUPPORT',
      bookingId: updated.bookingId ?? undefined,
      referenceCode: updated.caseReference ?? undefined,
      eventKey: `support-status:${updated.id}:${nextStatus}`,
    },
  });

  revalidatePath('/admin/disputes');
}
