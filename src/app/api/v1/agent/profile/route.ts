import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import {
  buildAgentOnboardingState,
  computeProfileCompletion,
  ONBOARDING_EXPERIENCE_OPTIONS,
  ONBOARDING_LANGUAGE_OPTIONS,
} from '@/lib/agentOnboarding';
import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from '@/lib/legalDocuments';
import { db } from '@/lib/db';
import { createSignedDownloadUrl } from '@/lib/supabaseStorage';

const PROTECTED_KEYS = new Set([
  'role',
  'status',
  'verificationStatus',
  'phone',
  'email',
  'userId',
  'agentId',
]);

const updateProfileSchema = z.object({
  name: z.string().trim().min(1).max(100).optional(),
  fullName: z.string().trim().min(1).max(100).optional(),
  bio: z.string().trim().min(1).max(500),
  experienceYears: z.number().int().min(0).max(60).optional(),
  experienceLabel: z.string().trim().min(1).max(60).optional(),
  languages: z.array(z.string().trim().min(1).max(40)).min(1),
  profilePhotoPath: z.string().trim().max(260).optional().nullable(),
  removeProfilePhoto: z.boolean().optional(),
});

async function buildProfilePayload(userId: string) {
  const user = await db.user.findUnique({
    where: { id: userId },
    include: {
      agentProfile: { include: { services: { select: { id: true } } } },
      legalAcceptances: {
        where: {
          termsVersion: CURRENT_TERMS_VERSION,
          privacyVersion: CURRENT_PRIVACY_VERSION,
        },
        take: 1,
      },
    },
  });
  const prof = user?.agentProfile;
  if (!user || !prof) return null;

  let profilePhotoUrl: string | null = null;
  if (prof.profilePhotoPath) {
    try {
      profilePhotoUrl = (
        await createSignedDownloadUrl({
          bucket: 'profile-photos',
          objectPath: prof.profilePhotoPath,
        })
      ).signedUrl;
    } catch {
      profilePhotoUrl = null;
    }
  }

  const completion = computeProfileCompletion({
    fullName: prof.name ?? user.name,
    profilePhotoPath: prof.profilePhotoPath,
    bio: prof.bio,
    experienceYears: prof.experienceYears,
    experienceLabel: prof.experienceLabel,
    languages: prof.languages,
  });

  const legalRow = user.legalAcceptances[0] ?? null;
  const onboarding = buildAgentOnboardingState({
    userId: user.id,
    agentId: prof.id,
    mobileVerified: Boolean(user.firebaseUid && user.phone),
    fullName: prof.name ?? user.name,
    profilePhotoPath: prof.profilePhotoPath,
    bio: prof.bio,
    experienceYears: prof.experienceYears,
    experienceLabel: prof.experienceLabel,
    languages: prof.languages,
    legalAccepted: Boolean(legalRow),
    acceptedTermsVersion: legalRow?.termsVersion ?? null,
    acceptedPrivacyVersion: legalRow?.privacyVersion ?? null,
    acceptedAt: legalRow?.acceptedAt?.toISOString() ?? null,
    activeServicesCount: prof.services.length,
    coverageRadius: prof.coverageRadius,
    hourlyRateInr: prof.hourlyRateInr,
    verificationStatus: prof.verificationStatus,
  });

  return {
    profile: {
      id: prof.id,
      userId: user.id,
      fullName: prof.name ?? user.name ?? '',
      email: user.email,
      phone: user.phone,
      mobileVerified: Boolean(user.firebaseUid && user.phone),
      emailVerified: false,
      bio: prof.bio ?? '',
      experienceYears: prof.experienceYears,
      experienceLabel: prof.experienceLabel,
      languages: prof.languages,
      profilePhotoPath: prof.profilePhotoPath,
      profilePhotoUrl,
      coverageRadius: prof.coverageRadius,
      hourlyRateInr: prof.hourlyRateInr,
      verificationStatus: prof.verificationStatus,
    },
    completion,
    onboarding,
    config: {
      maxBioLength: 500,
      isBioMandatory: true,
      languageOptions: [...ONBOARDING_LANGUAGE_OPTIONS],
      experienceOptions: [...ONBOARDING_EXPERIENCE_OPTIONS],
    },
  };
}

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const payload = await buildProfilePayload(auth.session.userId);
  if (!payload) {
    return apiError('NOT_FOUND', 'Professional profile not found.', 404);
  }
  return apiOk(payload);
}

export async function PATCH(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const rawBody = await req.clone().json().catch(() => null) as Record<string, unknown> | null;
  if (rawBody && Object.keys(rawBody).some((key) => PROTECTED_KEYS.has(key))) {
    return apiError(
      'FORBIDDEN',
      'Protected account and verification fields cannot be changed here.',
      403
    );
  }

  const body = await parseJsonBody(req, updateProfileSchema);
  if (!body.ok) return body.response;

  const resolvedName = (body.data.fullName ?? body.data.name ?? '').trim();
  if (!resolvedName) {
    return apiError('VALIDATION_ERROR', 'Full name is required.', 400);
  }

  if (body.data.profilePhotoPath) {
    const clean = body.data.profilePhotoPath.trim();
    if (!clean.startsWith(`${auth.session.userId}/`) || clean.includes('..')) {
      return apiError('FORBIDDEN', 'Invalid profile photo ownership path.', 403);
    }
  }

  const expOpt = ONBOARDING_EXPERIENCE_OPTIONS.find(
    (o) => o.id === body.data.experienceLabel || o.label === body.data.experienceLabel
  );
  const expYears = body.data.experienceYears ?? expOpt?.approxYears;
  if (expYears === undefined) {
    return apiError('VALIDATION_ERROR', 'Years of experience is required.', 400);
  }

  const uniqueLanguages = Array.from(new Set(body.data.languages.map((l) => l.trim()).filter(Boolean)));
  if (uniqueLanguages.length === 0) {
    return apiError('VALIDATION_ERROR', 'Select at least one language.', 400);
  }

  await db.$transaction([
    db.agentProfile.update({
      where: { userId: auth.session.userId },
      data: {
        name: resolvedName,
        bio: body.data.bio.trim(),
        experienceYears: expYears,
        experienceLabel: expOpt?.id ?? body.data.experienceLabel ?? null,
        languages: uniqueLanguages,
        ...(body.data.removeProfilePhoto
          ? { profilePhotoPath: null }
          : body.data.profilePhotoPath
          ? { profilePhotoPath: body.data.profilePhotoPath.trim() }
          : {}),
      },
    }),
    db.user.update({
      where: { id: auth.session.userId },
      data: { name: resolvedName },
    }),
    db.auditLog.create({
      data: {
        actorId: auth.session.userId,
        action: 'AGENT_PROFILE_UPDATED',
        entity: 'AgentProfile',
        targetType: 'AgentProfile',
        targetId: auth.session.userId,
      },
    }),
  ]);

  const payload = await buildProfilePayload(auth.session.userId);
  return apiOk(payload);
}
