import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { signSessionToken, verifyPassword } from '@/lib/auth';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';

const loginSchema = z.object({
  email: z.string().email(),
  password: z.string().min(1),
});

export async function POST(req: NextRequest) {
  const body = await parseJsonBody(req, loginSchema);
  if (!body.ok) return body.response;

  const email = body.data.email.trim().toLowerCase();
  const user = await db.user.findUnique({
    where: { email },
    include: { agentProfile: { select: { status: true } } },
  });

  if (!user || !user.passwordHash || user.isSuspended) {
    return apiError('UNAUTHORIZED', 'Invalid email or password.', 401);
  }

  const valid = await verifyPassword(body.data.password, user.passwordHash);
  if (!valid) {
    return apiError('UNAUTHORIZED', 'Invalid email or password.', 401);
  }

  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: user.role,
    agentStatus: user.agentProfile?.status,
  });

  return apiOk({
    token,
    user: {
      id: user.id,
      email: user.email,
      name: user.name,
      role: user.role,
      agentStatus: user.agentProfile?.status ?? null,
    },
  });
}
