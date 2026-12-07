import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const updateAgentSchema = z.object({
  name: z.string().trim().min(1).max(100).optional(),
  bio: z.string().trim().max(500).optional(),
  experienceYears: z.number().int().min(0).max(60).optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const profile = await db.agentProfile.findUnique({
    where: { userId: auth.session.userId },
    include: {
      services: { include: { service: true } },
      availability: { where: { active: true } },
    },
  });
  return apiOk({ profile });
}

export async function PATCH(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, updateAgentSchema);
  if (!body.ok) return body.response;

  const profile = await db.agentProfile.update({
    where: { userId: auth.session.userId },
    data: body.data,
  });
  return apiOk({ profile });
}
