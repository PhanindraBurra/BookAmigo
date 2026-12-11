import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { Prisma } from '@/generated/prisma';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const availabilitySchema = z.object({
  date: z.string().datetime(),
  startTime: z.string().regex(/^\d{2}:\d{2}$/),
  endTime: z.string().regex(/^\d{2}:\d{2}$/),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const availability = await db.availability.findMany({
    where: { agentId: auth.session.userId, active: true },
    orderBy: { date: 'asc' },
    take: 50,
  });
  return apiOk({ availability });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, availabilitySchema);
  if (!body.ok) return body.response;

  let slot;
  try { slot = await db.$transaction(async (tx) => {
    const overlap = await tx.$queryRaw<Array<{ id: string }>>(Prisma.sql`
      SELECT "id" FROM "Availability"
      WHERE "agentId" = ${auth.session.userId} AND "active" = true
        AND "date" = ${new Date(body.data.date)}
        AND "startTime" < ${body.data.endTime} AND "endTime" > ${body.data.startTime}
      LIMIT 1 FOR UPDATE`);
    if (overlap.length) throw new Error('SLOT_OVERLAP');
    return tx.availability.create({ data: {
      agentId: auth.session.userId,
      date: new Date(body.data.date),
      startTime: body.data.startTime,
      endTime: body.data.endTime,
      active: true,
    } });
  }, { isolationLevel: 'Serializable' }); } catch (error) {
    if (String(error).includes('SLOT_OVERLAP')) return apiError('CONFLICT', 'Availability slots cannot overlap.', 409);
    throw error;
  }
  return apiOk({ slot }, 201);
}
