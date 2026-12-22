import { NextRequest } from 'next/server';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { buildAgentVerificationState } from '@/lib/agentVerification';
import { db } from '@/lib/db';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const user = await db.user.findUnique({
    where: { id: auth.session.userId },
    include: { agentProfile: true },
  });

  if (!user || user.isDeleted || user.isSuspended || !user.agentProfile) {
    return apiError('FORBIDDEN', 'Agent profile is unavailable.', 403);
  }

  return apiOk(
    buildAgentVerificationState({
      agentId: user.agentProfile.id,
      hasVerifiedFirebasePhone: Boolean(user.firebaseUid && user.phone),
      verificationStatus: user.agentProfile.verificationStatus,
    })
  );
}
