import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';
import { buildAgentVerificationState } from '@/lib/agentVerification';
import { signSessionToken } from '@/lib/auth';
import { db } from '@/lib/db';
import {
  FirebaseProviderUnavailableError,
  verifyFirebaseIdToken,
} from '@/lib/firebaseAdmin';

const registrationSchema = z.object({
  fullName: z.string().trim().min(1).max(100),
  email: z.string().trim().email().max(160),
  bio: z.string().trim().max(500).optional().default(''),
  experienceYearsApprox: z.number().int().min(0).max(60).optional().default(0),
  serviceRadiusKm: z.number().int().min(1).max(200).optional().default(10),
  hourlyRateInr: z.number().int().min(1).max(100000).optional(),
  categorySlugs: z.array(z.string().trim().min(1).max(80)).max(30).optional().default([]),
  termsAccepted: z.boolean().refine((v) => v === true, 'Terms acceptance is required.'),
  privacyAccepted: z.boolean().refine((v) => v === true, 'Privacy acceptance is required.'),
});

const verifyFirebaseSchema = z.object({
  idToken: z.string().min(20),
  expectedPhone: z.string().trim().min(6).max(20).optional(),
  registration: registrationSchema.optional(),
});

const otpRateWindowMs = 60_000;
const otpRateMax = 10;

async function isRateLimited(ip: string): Promise<boolean> {
  const key = `agent-mobile-otp:${ip}`;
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
      'Too many verification attempts. Please wait a minute and try again.',
      429
    );
  }

  const body = await parseJsonBody(req, verifyFirebaseSchema);
  if (!body.ok) return body.response;

  let verified;
  try {
    verified = await verifyFirebaseIdToken(body.data.idToken);
  } catch (err) {
    if (err instanceof FirebaseProviderUnavailableError) {
      return apiError('PROVIDER_UNAVAILABLE', err.message, 503);
    }
    return apiError('UNAUTHORIZED', 'Invalid or expired Firebase OTP token.', 401);
  }

  if (verified.signInProvider !== 'phone') {
    return apiError('UNAUTHORIZED', 'Firebase token must originate from phone authentication.', 401);
  }

  if (body.data.expectedPhone && body.data.expectedPhone !== verified.phoneNumber) {
    return apiError(
      'PHONE_MISMATCH',
      'The verified mobile number does not match the number entered on your registration.',
      409
    );
  }

  const { uid, phoneNumber } = verified;
  const reg = body.data.registration;
  const normalizedEmail = reg?.email.trim().toLowerCase();

  let user = await db.user.findFirst({
    where: {
      OR: [
        { firebaseUid: uid },
        { phone: phoneNumber },
        ...(normalizedEmail ? [{ email: normalizedEmail }] : []),
      ],
    },
    include: { agentProfile: true },
  });

  if (user) {
    if (user.role === 'ADMIN') {
      return apiError('FORBIDDEN', 'Admin accounts cannot verify via Agent mobile OTP.', 403);
    }
    if (user.isDeleted || user.isSuspended) {
      return apiError('FORBIDDEN', 'This account is inactive or suspended.', 403);
    }
    if (user.firebaseUid && user.firebaseUid !== uid) {
      return apiError(
        'CONFLICT',
        'This mobile number is already linked to a different verified account.',
        409
      );
    }
    if (normalizedEmail) {
      const emailOwner = await db.user.findUnique({ where: { email: normalizedEmail } });
      if (emailOwner && emailOwner.id !== user.id) {
        return apiError(
          'CONFLICT',
          'An account with this email address already exists under a different mobile number.',
          409
        );
      }
    }
  }

  if (!user && !reg) {
    return apiError(
      'NOT_FOUND',
      'No Agent account found for this mobile number. Please register as an Agent first.',
      404
    );
  }

  if (!user && reg) {
    user = await db.user.create({
      data: {
        phone: phoneNumber,
        firebaseUid: uid,
        email: normalizedEmail ?? null,
        name: reg.fullName,
        role: 'AGENT',
        agentProfile: {
          create: {
            name: reg.fullName,
            bio: reg.bio || null,
            experienceYears: reg.experienceYearsApprox,
            coverageRadius: reg.serviceRadiusKm,
            status: 'PENDING',
            verificationStatus: 'PENDING',
          },
        },
      },
      include: { agentProfile: true },
    });
  } else if (user) {
    if (user.role !== 'AGENT' && !reg) {
      return apiError(
        'FORBIDDEN',
        'This mobile number is registered as a Customer account, not an Agent account.',
        403
      );
    }

    user = await db.user.update({
      where: { id: user.id },
      data: {
        firebaseUid: uid,
        phone: phoneNumber,
        ...(reg
          ? {
              name: reg.fullName,
              email: normalizedEmail ?? user.email,
              role: 'AGENT',
            }
          : {}),
      },
      include: { agentProfile: true },
    });

    if (!user.agentProfile && reg) {
      const createdProfile = await db.agentProfile.create({
        data: {
          userId: user.id,
          name: reg.fullName,
          bio: reg.bio || null,
          experienceYears: reg.experienceYearsApprox,
          coverageRadius: reg.serviceRadiusKm,
          status: 'PENDING',
          verificationStatus: 'PENDING',
        },
      });
      user = { ...user, agentProfile: createdProfile };
    } else if (user.agentProfile && reg) {
      const updatedProfile = await db.agentProfile.update({
        where: { id: user.agentProfile.id },
        data: {
          name: reg.fullName,
          bio: reg.bio || user.agentProfile.bio,
          experienceYears: reg.experienceYearsApprox,
          coverageRadius: reg.serviceRadiusKm,
        },
      });
      user = { ...user, agentProfile: updatedProfile };
    }
  }

  const profile = user!.agentProfile;
  if (!profile) {
    return apiError('FORBIDDEN', 'Agent profile is missing for this account.', 403);
  }

  await db.auditLog.create({
    data: {
      actorId: user!.id,
      action: 'AGENT_MOBILE_OTP_VERIFIED',
      entity: 'AgentProfile',
      targetType: 'AgentProfile',
      targetId: profile.id,
    },
  });

  const state = buildAgentVerificationState({
    agentId: profile.id,
    hasVerifiedFirebasePhone: Boolean(user!.firebaseUid && user!.phone),
    verificationStatus: profile.verificationStatus,
  });

  const isApproved = state.verificationStatus === 'APPROVED';
  const token = isApproved
    ? await signSessionToken({
        sub: user!.id,
        userId: user!.id,
        role: user!.role,
      })
    : null;

  return apiOk({
    ...state,
    token,
    user: {
      id: user!.id,
      email: user!.email,
      phone: user!.phone,
      name: user!.name,
      role: user!.role,
      agentStatus: profile.verificationStatus,
    },
  });
}
