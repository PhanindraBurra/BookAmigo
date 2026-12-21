import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { signSessionToken, verifyPassword } from '@/lib/auth';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';

const loginSchema = z.object({
  email: z.string().email(),
  password: z.string().min(1),
  role: z.enum(['CUSTOMER', 'AGENT']).optional(),
});

export async function POST(req: NextRequest) {
  const body = await parseJsonBody(req, loginSchema);
  if (!body.ok) return body.response;

  const email = body.data.email.trim().toLowerCase();
  const user = await db.user.findUnique({
    where: { email },
    include: { agentProfile: { select: { status: true } } },
  });

  if (!user || user.isDeleted || !user.passwordHash) {
    return apiError('UNAUTHORIZED', 'Invalid email or password.', 401);
  }

  const valid = await verifyPassword(body.data.password, user.passwordHash);
  if (!valid) {
    return apiError('UNAUTHORIZED', 'Invalid email or password.', 401);
  }

  if (user.isSuspended) {
    return apiError('FORBIDDEN', 'This account has been suspended.', 403);
  }

  if (user.role === 'ADMIN') {
    return apiError('FORBIDDEN', 'Admin accounts cannot sign in via the mobile app.', 403);
  }

  if (body.data.role && user.role !== body.data.role) {
    const expectedLabel = user.role === 'AGENT' ? 'Service Professional' : 'Customer';
    return apiError(
      'ROLE_MISMATCH',
      `This account is registered as a ${expectedLabel}. Please select ${expectedLabel} to sign in.`,
      403
    );
  }

  if (user.role === 'AGENT' && user.agentProfile?.status !== 'APPROVED') {
    return apiError('FORBIDDEN', 'Professional account is not approved.', 403);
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
      phone: user.phone,
      name: user.name,
      role: user.role,
      agentStatus: user.agentProfile?.status ?? null,
    },
  });
}
