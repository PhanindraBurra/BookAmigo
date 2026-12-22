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
});

const otpRateWindowMs = 60_000;
const otpRateMax = 10;

/**
 * Atomic PostgreSQL sliding-window rate limiter safe across stateless server replicas.
 */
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

  let user = await db.user.findFirst({
    where: {
      OR: [{ firebaseUid: uid }, { phone: phoneNumber }],
    },
  });

  if (user) {
    if (user.role === 'ADMIN') {
      return apiError(
        'FORBIDDEN',
        'Admin accounts cannot sign in via mobile OTP.',
        403
      );
    }
    if (user.isSuspended) {
      return apiError('FORBIDDEN', 'This account has been suspended.', 403);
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
      });
    }
  } else {
    const targetRole = body.data.role;
    user = await db.user.create({
      data: {
        phone: phoneNumber,
        firebaseUid: uid,
        role: targetRole,
        ...(targetRole === 'CUSTOMER'
          ? { customerProfile: { create: { name: phoneNumber, phone: phoneNumber } } }
          : {
              agentProfile: {
                create: {
                  name: phoneNumber,
                  status: 'PENDING',
                  verificationStatus: 'PENDING',
                },
              },
            }),
      },
    });
  }

  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: user.role,
  });

  return apiOk({
    token,
    user: {
      id: user.id,
      email: user.email,
      phone: user.phone,
      name: user.name,
      role: user.role,
    },
  });
}
