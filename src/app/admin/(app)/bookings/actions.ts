'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { BookingStatus } from '@/generated/prisma/client';
import type { ActionResult } from '@/lib/actionResult';

export async function overrideBookingStatus(
  bookingId: string,
  formData: FormData
): Promise<void> {
  await requireAdmin();
  const status = formData.get('status') as BookingStatus;
  if (!status) return;
  await db.booking.update({
    where: { id: bookingId },
    data: {
      status,
      ...(status !== 'AWAITING_AGENT' ? { needsAdminAllocation: false } : {}),
    },
  });
  revalidatePath('/admin/bookings');
  revalidatePath('/admin/dashboard');
}

export async function allocateAgentToBooking(
  bookingId: string,
  formData: FormData
): Promise<ActionResult<{ agentName: string }>> {
  const admin = await requireAdmin();
  const agentId = String(formData.get('agentId') ?? '').trim();
  if (!agentId) {
    return { ok: false, error: 'Please select an approved professional.' };
  }

  const [booking, agent] = await Promise.all([
    db.booking.findUnique({
      where: { id: bookingId },
      select: {
        id: true,
        status: true,
        customerId: true,
        serviceId: true,
        totalAmount: true,
        service: { select: { name: true } },
      },
    }),
    db.agentProfile.findUnique({
      where: { id: agentId },
      select: {
        id: true,
        userId: true,
        name: true,
        status: true,
        verificationStatus: true,
        user: { select: { name: true, isDeleted: true, isSuspended: true } },
      },
    }),
  ]);

  if (!booking) return { ok: false, error: 'Booking not found.' };
  if (!['PENDING', 'AWAITING_AGENT'].includes(booking.status)) {
    return { ok: false, error: `Booking is already ${booking.status.replaceAll('_', ' ')}.` };
  }
  if (
    !agent ||
    agent.status !== 'APPROVED' ||
    agent.verificationStatus !== 'APPROVED' ||
    agent.user.isDeleted ||
    agent.user.isSuspended
  ) {
    return { ok: false, error: 'Selected agent is not approved or active.' };
  }

  const agentName = agent.name?.trim() || agent.user.name?.trim() || 'BookAmigo Professional';
  const refCode = `BA-${booking.id.slice(-6).toUpperCase()}`;
  const serviceName = booking.service.name;
  const now = new Date();

  await db.$transaction(async (tx) => {
    await tx.booking.update({
      where: { id: booking.id },
      data: {
        agentId: agent.id,
        status: 'ACCEPTED',
        needsAdminAllocation: false,
        updatedAt: now,
      },
    });

    await tx.bookingOffer.updateMany({
      where: {
        bookingId: booking.id,
        agentId: { not: agent.id },
        status: 'PENDING',
      },
      data: { status: 'SUPERSEDED', updatedAt: now },
    });

    await tx.bookingOffer.upsert({
      where: { bookingId_agentId: { bookingId: booking.id, agentId: agent.id } },
      update: {
        status: 'ACCEPTED',
        respondedAt: now,
        updatedAt: now,
      },
      create: {
        bookingId: booking.id,
        agentId: agent.id,
        status: 'ACCEPTED',
        estimatedEarningPaise: booking.totalAmount,
        respondedAt: now,
      },
    });

    await tx.bookingStatusEvent.create({
      data: {
        bookingId: booking.id,
        actorId: admin.userId,
        status: 'ACCEPTED',
        note: `Assigned to ${agentName} by Admin after >15m offline queue.`,
      },
    });

    await tx.auditLog.create({
      data: {
        actorId: admin.userId,
        action: 'ADMIN_ALLOCATE_BOOKING',
        entity: 'Booking',
        targetType: 'Booking',
        targetId: booking.id,
        metadata: { agentId: agent.id, agentName, bookingRef: refCode },
      },
    });

    await tx.notification.createMany({
      data: [
        {
          userId: booking.customerId,
          category: 'BOOKING',
          title: 'Professional Assigned',
          body: `${agentName} has been assigned to your ${serviceName} booking (${refCode}).`,
          bookingId: booking.id,
          referenceCode: refCode,
        },
        {
          userId: agent.userId,
          category: 'BOOKING',
          title: 'New Job Assigned by Admin',
          body: `Admin assigned you to ${serviceName} (${refCode}). Open Active Jobs to proceed.`,
          bookingId: booking.id,
          referenceCode: refCode,
        },
      ],
    });
  });

  revalidatePath('/admin/bookings');
  revalidatePath('/admin/dashboard');
  return { ok: true, agentName };
}
