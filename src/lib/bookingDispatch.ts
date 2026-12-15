import { db } from '@/lib/db';
import { haversineDistanceKm } from '@/lib/geo';

/** Assigns only after payment is confirmed; missing coordinates leave the job unassigned. */
export async function assignNearestEligibleAgent(bookingId: string): Promise<string | null> {
  return db.$transaction(async (tx) => {
    const booking = await tx.booking.findUnique({
      where: { id: bookingId },
      include: { address: true, service: true },
    });
    if (!booking || booking.status !== 'AWAITING_AGENT' || booking.agentId || !booking.address?.lat || !booking.address.lng) return null;
    const candidates = await tx.agentProfile.findMany({
      where: {
        status: 'APPROVED',
        verificationStatus: 'APPROVED',
        user: { isSuspended: false, isDeleted: false },
        services: { some: { serviceId: booking.serviceId, isActive: true } },
      },
      select: { id: true, baseLat: true, baseLng: true, coverageRadius: true },
    });
    const ranked = candidates
      .filter((candidate) => candidate.baseLat !== null && candidate.baseLng !== null)
      .map((candidate) => ({ candidate, distance: haversineDistanceKm({ lat: candidate.baseLat!, lng: candidate.baseLng! }, { lat: booking.address!.lat!, lng: booking.address!.lng! }) }))
      .filter(({ candidate, distance }) => distance <= candidate.coverageRadius)
      .sort((a, b) => a.distance - b.distance);
    for (const { candidate } of ranked) {
      await tx.$executeRaw`select pg_advisory_xact_lock(hashtext(${'bookamigo:agent:' + candidate.id}))`;
      const conflict = await tx.booking.findFirst({ where: { agentId: candidate.id, status: { in: ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'IN_PROGRESS'] }, scheduledAt: { lt: new Date(booking.scheduledAt.getTime() + (booking.durationMins ?? 60) * 60000) }, AND: [{ scheduledAt: { gte: new Date(booking.scheduledAt.getTime() - 24 * 60 * 60000) } }] } });
      if (conflict && conflict.id !== booking.id && conflict.scheduledAt.getTime() + (conflict.durationMins ?? 60) * 60000 > booking.scheduledAt.getTime()) continue;
      await tx.booking.update({ where: { id: booking.id }, data: { agentId: candidate.id, status: 'AWAITING_AGENT' } });
      return candidate.id;
    }
    return null;
  }, { isolationLevel: 'Serializable' });
}
