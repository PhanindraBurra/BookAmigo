import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { signSessionToken } from '@/lib/auth';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const switchSchema = z.object({
  role: z.enum(['CUSTOMER', 'AGENT']),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, switchSchema);
  if (!body.ok) return body.response;

  const targetRole = body.data.role;
  const user = await db.user.update({
    where: { id: auth.session.userId },
    data: { role: targetRole },
    include: { agentProfile: { select: { status: true } } },
  });

  if (targetRole === 'AGENT' && !user.agentProfile) {
    await db.agentProfile.create({
      data: {
        userId: user.id,
        name: user.name ?? 'Professional',
        status: 'PENDING',
        verificationStatus: 'PENDING',
      },
    });
  } else if (targetRole === 'CUSTOMER') {
    const cp = await db.customerProfile.findUnique({ where: { userId: user.id } });
    if (!cp) {
      await db.customerProfile.create({
        data: { userId: user.id, name: user.name ?? 'Customer' },
      });
    }
  }

  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: targetRole,
    agentStatus: user.agentProfile?.status,
  });

  if (user.isSuspended) {
    return apiError('FORBIDDEN', 'Account is suspended.', 403);
  }

  return apiOk({ token, role: targetRole });
}
