import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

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

  const timeOff = await db.agentTimeOff.create({
    data: {
      agentId: auth.session.userId,
      startAt: new Date(body.data.startAt),
      endAt: new Date(body.data.endAt),
      reason: body.data.reason ?? null,
    },
  });
  return apiOk({ timeOff }, 201);
}
