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
  termsAccepted: z.boolean().default(true),
  termsVersion: z.string().trim().min(1).max(32).default('2026-12-02'),
  marketingConsent: z.boolean().default(false),
});

export async function POST(req: NextRequest) {
  const body = await parseJsonBody(req, registerSchema);
  if (!body.ok) return body.response;

  if (!body.data.termsAccepted) {
    return apiError(
      'TERMS_REQUIRED',
      'Please read and accept the Terms & Conditions and Privacy Policy to continue.',
      400
    );
  }

  const email = body.data.email.trim().toLowerCase();
  const existing = await db.user.findUnique({ where: { email } });
  if (existing) {
    return apiError('CONFLICT', 'An account with this email already exists.', 409);
  }

  const passwordHash = await hashPassword(body.data.password);
  const user = await db.$transaction(async (tx) => {
    const created = await tx.user.create({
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
      select: { id: true, email: true, phone: true, name: true, role: true },
    });

    await tx.auditLog.create({
      data: {
        actorId: created.id,
        action: 'TERMS_ACCEPTED',
        entity: 'User',
        entityId: created.id,
        targetType: 'LegalConsent',
        targetId: body.data.termsVersion,
        metadata: {
          termsVersion: body.data.termsVersion,
          privacyVersion: body.data.termsVersion,
          acceptedAt: new Date().toISOString(),
          marketingConsent: body.data.marketingConsent,
          channel: 'API_REGISTER',
        },
      },
    });

    await tx.notificationPreference.upsert({
      where: { userId: created.id },
      update: { marketing: body.data.marketingConsent },
      create: {
        userId: created.id,
        bookingUpdates: true,
        chatMessages: true,
        marketing: body.data.marketingConsent,
      },
    });

    return created;
  });

  if (user.role === 'AGENT') {
    return apiOk(
      {
        pendingApproval: true,
        message: 'Your professional account was created and is pending admin approval.',
        user: { ...user, agentStatus: 'PENDING' },
      },
      201
    );
  }

  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: user.role,
  });

  return apiOk({ token, user }, 201);
}
