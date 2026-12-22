export interface AuthoritativeAgentVerification {
  agentId: string;
  mobileVerified: boolean;
  emailVerified: boolean;
  registrationStatus: 'draft' | 'contact_verification_pending' | 'identity_verification_pending' | 'approved' | 'rejected';
  verificationStatus: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  nextAllowedAction: 'VERIFY_MOBILE' | 'AWAIT_ADMIN_VERIFICATION' | 'ENTER_DASHBOARD' | 'CONTACT_SUPPORT';
}

export function buildAgentVerificationState(params: {
  agentId: string;
  hasVerifiedFirebasePhone: boolean;
  verificationStatus: string;
}): AuthoritativeAgentVerification {
  const normalizedStatus = (
    params.verificationStatus === 'APPROVED' ||
    params.verificationStatus === 'REJECTED' ||
    params.verificationStatus === 'SUSPENDED'
      ? params.verificationStatus
      : 'PENDING'
  ) as AuthoritativeAgentVerification['verificationStatus'];

  if (!params.hasVerifiedFirebasePhone) {
    return {
      agentId: params.agentId,
      mobileVerified: false,
      emailVerified: false,
      registrationStatus: 'contact_verification_pending',
      verificationStatus: normalizedStatus,
      nextAllowedAction: 'VERIFY_MOBILE',
    };
  }

  return whenVerificationStatus(params.agentId, normalizedStatus);
}

function whenVerificationStatus(
  agentId: string,
  status: AuthoritativeAgentVerification['verificationStatus']
): AuthoritativeAgentVerification {
  switch (status) {
    case 'APPROVED':
      return {
        agentId,
        mobileVerified: true,
        emailVerified: false,
        registrationStatus: 'approved',
        verificationStatus: 'APPROVED',
        nextAllowedAction: 'ENTER_DASHBOARD',
      };
    case 'REJECTED':
    case 'SUSPENDED':
      return {
        agentId,
        mobileVerified: true,
        emailVerified: false,
        registrationStatus: 'rejected',
        verificationStatus: status,
        nextAllowedAction: 'CONTACT_SUPPORT',
      };
    case 'PENDING':
    default:
      return {
        agentId,
        mobileVerified: true,
        emailVerified: false,
        registrationStatus: 'identity_verification_pending',
        verificationStatus: 'PENDING',
        nextAllowedAction: 'AWAIT_ADMIN_VERIFICATION',
      };
  }
}
