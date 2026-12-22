import { NextRequest } from 'next/server';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { buildAgentOnboardingState } from '@/lib/agentOnboarding';
import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from '@/lib/legalDocuments';
import { db } from '@/lib/db';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const user = await db.user.findUnique({
    where: { id: auth.session.userId },
    include: {
      agentProfile: {
        include: {
          services: { select: { id: true } },
        },
      },
      legalAcceptances: {
        where: {
          termsVersion: CURRENT_TERMS_VERSION,
          privacyVersion: CURRENT_PRIVACY_VERSION,
        },
        take: 1,
      },
    },
  });

  if (!user || !user.agentProfile) {
    return apiError('NOT_FOUND', 'Professional profile not found.', 404);
  }

  const legalRow = user.legalAcceptances[0] ?? null;
  const state = buildAgentOnboardingState({
    userId: user.id,
    agentId: user.agentProfile.id,
    mobileVerified: Boolean(user.firebaseUid && user.phone),
    fullName: user.agentProfile.name ?? user.name,
    profilePhotoPath: user.agentProfile.profilePhotoPath,
    bio: user.agentProfile.bio,
    experienceYears: user.agentProfile.experienceYears,
    experienceLabel: user.agentProfile.experienceLabel,
    languages: user.agentProfile.languages,
    legalAccepted: Boolean(legalRow),
    acceptedTermsVersion: legalRow?.termsVersion ?? null,
    acceptedPrivacyVersion: legalRow?.privacyVersion ?? null,
    acceptedAt: legalRow?.acceptedAt?.toISOString() ?? null,
    activeServicesCount: user.agentProfile.services.length,
    coverageRadius: user.agentProfile.coverageRadius,
    hourlyRateInr: user.agentProfile.hourlyRateInr,
    verificationStatus: user.agentProfile.verificationStatus,
  });

  return apiOk(state);
}
