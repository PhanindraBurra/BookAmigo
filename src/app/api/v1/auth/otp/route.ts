import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';
import { signSessionToken } from '@/lib/auth';
import { db } from '@/lib/db';
import {
  FirebaseProviderUnavailableError,
  verifyFirebaseIdToken,
} from '@/lib/firebaseAdmin';

const otpSchema = z.object({
  idToken: z.string().min(20),
  role: z.enum(['CUSTOMER', 'AGENT']).optional().default('CUSTOMER'),
  termsAccepted: z.union([z.boolean(), z.enum(['true', 'false'])]).optional(),
  termsVersion: z.string().trim().min(1).max(32).optional().default('2026-12-02'),
  marketingConsent: z.union([z.boolean(), z.enum(['true', 'false'])]).optional(),
});

const otpRateWindowMs = 60_000;
const otpRateMax = 10;

async function isRateLimited(ip: string): Promise<boolean> {
  const key = `otp:${ip}`;
  const cutoff = new Date(Date.now() - otpRateWindowMs);
  const rows = await db.$queryRaw<Array<{ count: number }>>`
    INSERT INTO "OtpRateLimit" ("key", "count", "windowStart")
    VALUES (${key}, 1, NOW())
    ON CONFLICT ("key") DO UPDATE
      SET "count" = CASE
            WHEN "OtpRateLimit"."windowStart" < ${cutoff} THEN 1
            ELSE "OtpRateLimit"."count" + 1
          END,
          "windowStart" = CASE
            WHEN "OtpRateLimit"."windowStart" < ${cutoff} THEN NOW()
            ELSE "OtpRateLimit"."windowStart"
          END
    RETURNING "count";
  `;
  return (rows[0]?.count ?? 1) > otpRateMax;
}

export async function POST(req: NextRequest) {
  const clientIp =
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
  if (await isRateLimited(clientIp)) {
    return apiError(
      'RATE_LIMITED',
      'Too many OTP verification attempts. Please wait a minute and try again.',
      429
    );
  }

  const body = await parseJsonBody(req, otpSchema);
  if (!body.ok) return body.response;

  let verified;
  try {
    verified = await verifyFirebaseIdToken(body.data.idToken);
  } catch (err) {
    if (err instanceof FirebaseProviderUnavailableError) {
      return apiError('PROVIDER_UNAVAILABLE', err.message, 503);
    }
    return apiError(
      'UNAUTHORIZED',
      'Invalid or expired Firebase OTP token.',
      401
    );
  }

  const { uid, phoneNumber } = verified;
  const termsAccepted = body.data.termsAccepted === true || body.data.termsAccepted === 'true';
  const marketingConsent = body.data.marketingConsent === true || body.data.marketingConsent === 'true';

  let user = await db.user.findFirst({
    where: {
      OR: [{ firebaseUid: uid }, { phone: phoneNumber }],
    },
    include: { agentProfile: { select: { status: true } } },
  });

  if (user) {
    if (user.role === 'ADMIN') {
      return apiError(
        'FORBIDDEN',
        'Admin accounts cannot sign in via mobile OTP.',
        403
      );
    }
    if (user.isDeleted || user.isSuspended) {
      return apiError('FORBIDDEN', 'This account is inactive or suspended.', 403);
    }
    if (user.role !== body.data.role) {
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
    if (user.firebaseUid && user.firebaseUid !== uid) {
      return apiError(
        'CONFLICT',
        'Phone number is already linked to a different Firebase identity.',
        409
      );
    }
    if (!user.firebaseUid) {
      user = await db.user.update({
        where: { id: user.id },
        data: { firebaseUid: uid },
        include: { agentProfile: { select: { status: true } } },
      });
    }
  } else {
    const targetRole = body.data.role;
    if (targetRole === 'AGENT') {
      return apiError('FORBIDDEN', 'Professional accounts must be approved before OTP sign-in.', 403);
    }
    if (!termsAccepted) {
      return apiOk({
        requiresTermsConsent: true,
        phone: phoneNumber,
        message: 'Please accept the Terms & Conditions and Privacy Policy to finish creating your customer account.',
      });
    }
    user = await db.$transaction(async (tx) => {
      const created = await tx.user.create({
        data: {
          phone: phoneNumber,
          firebaseUid: uid,
          role: 'CUSTOMER',
          customerProfile: { create: { name: phoneNumber, phone: phoneNumber } },
        },
        include: { agentProfile: { select: { status: true } } },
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
            marketingConsent,
            channel: 'API_PHONE_OTP_SIGNUP',
          },
        },
      });
      await tx.notificationPreference.upsert({
        where: { userId: created.id },
        update: { marketing: marketingConsent },
        create: {
          userId: created.id,
          bookingUpdates: true,
          chatMessages: true,
          marketing: marketingConsent,
        },
      });
      return created;
    });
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
