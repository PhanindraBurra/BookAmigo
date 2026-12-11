import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { Prisma } from '@/generated/prisma';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const timeOffSchema = z.object({
  startAt: z.string().datetime(),
  endAt: z.string().datetime(),
  reason: z.string().trim().max(200).optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const timeOffs = await db.agentTimeOff.findMany({
    where: { agentId: auth.session.userId },
    orderBy: { startAt: 'asc' },
    take: 50,
  });
  return apiOk({ timeOffs });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, timeOffSchema);
  if (!body.ok) return body.response;

  if (new Date(body.data.endAt) <= new Date(body.data.startAt)) return apiError('VALIDATION_ERROR', 'End time must be after start time.', 400);
  let timeOff;
  try { timeOff = await db.$transaction(async (tx) => {
    const overlap = await tx.$queryRaw<Array<{ id: string }>>(Prisma.sql`
      SELECT "id" FROM "AgentTimeOff"
      WHERE "agentId" = ${auth.session.userId}
        AND "startAt" < ${new Date(body.data.endAt)} AND "endAt" > ${new Date(body.data.startAt)}
      LIMIT 1 FOR UPDATE`);
    if (overlap.length) throw new Error('TIME_OFF_OVERLAP');
    return tx.agentTimeOff.create({ data: {
      agentId: auth.session.userId,
      startAt: new Date(body.data.startAt),
      endAt: new Date(body.data.endAt),
      reason: body.data.reason ?? null,
    } });
  }, { isolationLevel: 'Serializable' }); } catch (error) {
    if (String(error).includes('TIME_OFF_OVERLAP')) return apiError('CONFLICT', 'Time-off periods cannot overlap.', 409);
    throw error;
  }
  return apiOk({ timeOff }, 201);
}
