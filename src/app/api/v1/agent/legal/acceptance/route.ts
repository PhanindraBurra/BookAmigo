import crypto from 'node:crypto';
import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { buildAgentOnboardingState } from '@/lib/agentOnboarding';
import { db } from '@/lib/db';
import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from '@/lib/legalDocuments';

const acceptanceSchema = z.object({
  termsVersion: z.string().trim().min(1),
  privacyVersion: z.string().trim().min(1),
  accepted: z.literal(true),
  platform: z.string().trim().max(32).optional(),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, acceptanceSchema);
  if (!body.ok) return body.response;

  if (
    body.data.termsVersion !== CURRENT_TERMS_VERSION ||
    body.data.privacyVersion !== CURRENT_PRIVACY_VERSION
  ) {
    return apiError(
      'VALIDATION_ERROR',
      'Legal document version mismatch. Refresh the latest Terms & Privacy Policy.',
      400
    );
  }

  const clientIp =
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
  const ipHash = crypto.createHash('sha256').update(clientIp).digest('hex');

  const existing = await db.agentLegalAcceptance.findUnique({
    where: {
      userId_termsVersion_privacyVersion: {
        userId: auth.session.userId,
        termsVersion: CURRENT_TERMS_VERSION,
        privacyVersion: CURRENT_PRIVACY_VERSION,
      },
    },
  });

  const record =
    existing ??
    (await db.agentLegalAcceptance.create({
      data: {
        userId: auth.session.userId,
        role: 'AGENT',
        termsVersion: CURRENT_TERMS_VERSION,
        privacyVersion: CURRENT_PRIVACY_VERSION,
        platform: body.data.platform ?? null,
        sourceIpHash: ipHash,
      },
    }));

  if (!existing) {
    await db.auditLog.create({
      data: {
        actorId: auth.session.userId,
        action: 'AGENT_LEGAL_ACCEPTED',
        entity: 'AgentLegalAcceptance',
        targetType: 'AgentLegalAcceptance',
        targetId: record.id,
        metadata: {
          termsVersion: CURRENT_TERMS_VERSION,
          privacyVersion: CURRENT_PRIVACY_VERSION,
        },
      },
    });
  }

  const user = await db.user.findUnique({
    where: { id: auth.session.userId },
    include: { agentProfile: { include: { services: { select: { id: true } } } } },
  });

  const onboarding = user?.agentProfile
    ? buildAgentOnboardingState({
        userId: user.id,
        agentId: user.agentProfile.id,
        mobileVerified: Boolean(user.firebaseUid && user.phone),
        fullName: user.agentProfile.name ?? user.name,
        profilePhotoPath: user.agentProfile.profilePhotoPath,
        bio: user.agentProfile.bio,
        experienceYears: user.agentProfile.experienceYears,
        experienceLabel: user.agentProfile.experienceLabel,
        languages: user.agentProfile.languages,
        legalAccepted: true,
        acceptedTermsVersion: record.termsVersion,
        acceptedPrivacyVersion: record.privacyVersion,
        acceptedAt: record.acceptedAt.toISOString(),
        activeServicesCount: user.agentProfile.services.length,
        coverageRadius: user.agentProfile.coverageRadius,
        hourlyRateInr: user.agentProfile.hourlyRateInr,
        verificationStatus: user.agentProfile.verificationStatus,
      })
    : null;

  return apiOk({
    acceptance: {
      accepted: true,
      userId: record.userId,
      role: record.role,
      termsVersion: record.termsVersion,
      privacyVersion: record.privacyVersion,
      acceptedAt: record.acceptedAt.toISOString(),
    },
    onboarding,
  });
}
