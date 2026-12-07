import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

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

  const slot = await db.availability.create({
    data: {
      agentId: auth.session.userId,
      date: new Date(body.data.date),
      startTime: body.data.startTime,
      endTime: body.data.endTime,
      active: true,
    },
  });
  return apiOk({ slot }, 201);
}
