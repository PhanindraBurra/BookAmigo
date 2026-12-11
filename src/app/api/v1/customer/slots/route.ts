import { NextRequest } from 'next/server';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { db } from '@/lib/db';
import { generateAvailableSlots } from '@/lib/slots';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const agentId = req.nextUrl.searchParams.get('agentId');
  const serviceId = req.nextUrl.searchParams.get('serviceId');
  const dateStr = req.nextUrl.searchParams.get('date'); // YYYY-MM-DD in Asia/Kolkata
  const excludeBookingId = req.nextUrl.searchParams.get('excludeBookingId');

  if (!agentId || !serviceId || !dateStr || !/^\d{4}-\d{2}-\d{2}$/.test(dateStr)) {
    return apiError(
      'VALIDATION_ERROR',
      'agentId, serviceId, and date (YYYY-MM-DD) are required.',
      400
    );
  }

  const [agent, service] = await Promise.all([
    db.agentProfile.findUnique({
      where: { id: agentId },
      select: { id: true, verificationStatus: true, weeklyHours: true },
    }),
    db.service.findUnique({
      where: { id: serviceId },
      select: { id: true, isActive: true },
    }),
  ]);

  if (!agent || agent.verificationStatus !== 'APPROVED') {
    return apiError('NOT_FOUND', 'Approved available professional not found.', 404);
  }
  if (!service || !service.isActive) {
    return apiError('NOT_FOUND', 'Active service not found.', 404);
  }

  if (excludeBookingId) {
    const targetBooking = await db.booking.findUnique({
      where: { id: excludeBookingId },
      select: { customerId: true, agentId: true, serviceId: true, status: true },
    });
    if (
      !targetBooking ||
      targetBooking.customerId !== auth.session.userId ||
      targetBooking.agentId !== agent.id ||
      targetBooking.serviceId !== service.id ||
      !['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED'].includes(targetBooking.status)
    ) {
      return apiError('FORBIDDEN', 'Cannot exclude unrelated or non-reschedulable booking.', 403);
    }
  }

  // Resolve Asia/Kolkata (+05:30) day-of-week working window from AgentProfile.weeklyHours
  const dayOfWeek = new Date(`${dateStr}T12:00:00+05:30`).getUTCDay();
  const weekly = Array.isArray(agent.weeklyHours)
    ? (agent.weeklyHours as Array<{
        dayOfWeek?: number;
        startTime?: string;
        endTime?: string;
        isClosed?: boolean;
      }>)
    : [];
  const dayEntry = weekly.find((w) => w.dayOfWeek === dayOfWeek);
  if (dayEntry?.isClosed) {
    return apiOk({ date: dateStr, timezone: 'Asia/Kolkata', slots: [] });
  }
  const startHhmm = dayEntry?.startTime || '09:00';
  const endHhmm = dayEntry?.endTime || '18:00';

  const windowStart = new Date(`${dateStr}T${startHhmm}:00+05:30`);
  const windowEnd = new Date(`${dateStr}T${endHhmm}:00+05:30`);

  const [bookings, timeOffs, breaks] = await Promise.all([
    db.booking.findMany({
      where: {
        agentId: agent.id,
        ...(excludeBookingId ? { id: { not: excludeBookingId } } : {}),
        status: { in: ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED', 'IN_PROGRESS'] },
        scheduledAt: { gte: windowStart, lte: windowEnd },
      },
      select: { scheduledAt: true, durationMins: true },
    }),
    db.agentTimeOff.findMany({
      where: {
        agentId: agent.id,
        startAt: { lte: windowEnd },
        endAt: { gte: windowStart },
      },
      select: { startAt: true, endAt: true },
    }),
    db.agentBreak.findMany({
      where: { agentId: agent.id, dayOfWeek },
      select: { startTime: true, endTime: true },
    }),
  ]);

  const defaultDurationMins = 60;
  const blockedIntervals = [
    ...bookings.map((b) => ({
      start: b.scheduledAt,
      end: new Date(b.scheduledAt.getTime() + (b.durationMins || defaultDurationMins) * 60_000),
    })),
    ...timeOffs.map((t) => ({ start: t.startAt, end: t.endAt })),
    ...breaks.map((b) => ({
      start: new Date(`${dateStr}T${b.startTime}:00+05:30`),
      end: new Date(`${dateStr}T${b.endTime}:00+05:30`),
    })),
  ];

  const slots = generateAvailableSlots({
    windowStart,
    windowEnd,
    slotDurationMinutes: defaultDurationMins,
    blockedIntervals,
  }).map((s) => ({
    startIso: s.start.toISOString(),
    endIso: s.end.toISOString(),
  }));

  return apiOk({ date: dateStr, timezone: 'Asia/Kolkata', slots });
}
