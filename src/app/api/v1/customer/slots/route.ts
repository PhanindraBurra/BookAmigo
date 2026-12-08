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
      select: { id: true, verificationStatus: true, isAvailable: true },
    }),
    db.service.findUnique({
      where: { id: serviceId },
      select: { id: true, durationMinutes: true, isActive: true },
    }),
  ]);

  if (!agent || agent.verificationStatus !== 'APPROVED' || !agent.isAvailable) {
    return apiError('NOT_FOUND', 'Approved available professional not found.', 404);
  }
  if (!service || !service.isActive) {
    return apiError('NOT_FOUND', 'Active service not found.', 404);
  }

  // Asia/Kolkata (+05:30) working window: 09:00 to 18:00 IST
  const windowStart = new Date(`${dateStr}T09:00:00+05:30`);
  const windowEnd = new Date(`${dateStr}T18:00:00+05:30`);

  const [bookings, timeOffs] = await Promise.all([
    db.booking.findMany({
      where: {
        agentId: agent.id,
        status: { in: ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED', 'IN_PROGRESS'] },
        scheduledAt: { gte: windowStart, lte: windowEnd },
      },
      select: { scheduledAt: true, durationMinutes: true },
    }),
    db.agentTimeOff.findMany({
      where: {
        agentId: agent.id,
        startAt: { lte: windowEnd },
        endAt: { gte: windowStart },
      },
      select: { startAt: true, endAt: true },
    }),
  ]);

  const blockedIntervals = [
    ...bookings.map((b) => ({
      start: b.scheduledAt,
      end: new Date(b.scheduledAt.getTime() + (b.durationMinutes || service.durationMinutes) * 60_000),
    })),
    ...timeOffs.map((t) => ({ start: t.startAt, end: t.endAt })),
  ];

  const slots = generateAvailableSlots({
    windowStart,
    windowEnd,
    slotDurationMinutes: service.durationMinutes,
    blockedIntervals,
  }).map((s) => ({
    startIso: s.start.toISOString(),
    endIso: s.end.toISOString(),
  }));

  return apiOk({ date: dateStr, timezone: 'Asia/Kolkata', slots });
}
