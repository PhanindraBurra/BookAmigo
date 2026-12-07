import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { hashPassword, signSessionToken } from '@/lib/auth';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';

const registerSchema = z.object({
  email: z.string().email(),
  password: z.string().min(8).max(128),
  name: z.string().trim().min(1).max(100),
  role: z.enum(['CUSTOMER', 'AGENT']).default('CUSTOMER'),
});

export async function POST(req: NextRequest) {
  const body = await parseJsonBody(req, registerSchema);
  if (!body.ok) return body.response;

  const email = body.data.email.trim().toLowerCase();
  const existing = await db.user.findUnique({ where: { email } });
  if (existing) {
    return apiError('CONFLICT', 'An account with this email already exists.', 409);
  }

  const passwordHash = await hashPassword(body.data.password);
  const user = await db.user.create({
    data: {
      email,
      name: body.data.name,
      role: body.data.role,
      passwordHash,
      ...(body.data.role === 'CUSTOMER'
        ? { customerProfile: { create: { name: body.data.name } } }
        : {
            agentProfile: {
              create: {
                name: body.data.name,
                status: 'PENDING',
                verificationStatus: 'PENDING',
              },
            },
          }),
    },
    select: { id: true, email: true, name: true, role: true },
  });

  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: user.role,
  });

  return apiOk({ token, user }, 201);
}
