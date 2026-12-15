import { db } from '@/lib/db';

/** Durable dispatch is owned by PostgreSQL so it survives closed applications. */
export async function assignNearestEligibleAgent(bookingId: string): Promise<string | null> {
  const rows = await db.$queryRaw<Array<{ bookamigo_dispatch_next: unknown }>>`
    select public.bookamigo_dispatch_next(${bookingId}) as bookamigo_dispatch_next
  `;
  const result = rows[0]?.bookamigo_dispatch_next;
  if (!result || typeof result !== 'object') return null;
  const payload = result as { assigned?: boolean; agentId?: string };
  return payload.assigned && payload.agentId ? payload.agentId : null;
}
