import { NextRequest } from 'next/server';
import { apiOk, requireApiAuth } from '@/lib/api/v1';
import { db } from '@/lib/db';
import {
  CURRENT_PRIVACY_VERSION,
  CURRENT_TERMS_VERSION,
  getApprovedLegalDocuments,
} from '@/lib/legalDocuments';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const docs = getApprovedLegalDocuments();
  const acceptance = await db.agentLegalAcceptance.findUnique({
    where: {
      userId_termsVersion_privacyVersion: {
        userId: auth.session.userId,
        termsVersion: CURRENT_TERMS_VERSION,
        privacyVersion: CURRENT_PRIVACY_VERSION,
      },
    },
  });

  return apiOk({
    ...docs,
    acceptance: {
      accepted: Boolean(acceptance),
      termsVersion: acceptance?.termsVersion ?? null,
      privacyVersion: acceptance?.privacyVersion ?? null,
      acceptedAt: acceptance?.acceptedAt?.toISOString() ?? null,
    },
  });
}
