import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from './legalDocuments';

export type AgentOnboardingStage =
  | 'MOBILE_OTP'
  | 'LEGAL_ACCEPTANCE'
  | 'PROFILE_COMPLETION'
  | 'SERVICE_CONFIGURATION'
  | 'IDENTITY_VERIFICATION_PENDING'
  | 'REJECTED'
  | 'DASHBOARD';

export type ProfileCompletionStatus = 'COMPLETE' | 'INCOMPLETE' | 'NEEDS_ATTENTION';

export interface ProfileCompletionSummary {
  percent: number;
  status: ProfileCompletionStatus;
  missingFields: string[];
  completedCount: number;
  totalRequired: number;
}

export interface OnboardingStateInput {
  userId: string;
  agentId: string;
  mobileVerified: boolean;
  fullName: string | null | undefined;
  profilePhotoPath: string | null | undefined;
  bio: string | null | undefined;
  experienceYears: number | null | undefined;
  experienceLabel: string | null | undefined;
  languages: string[] | null | undefined;
  legalAccepted: boolean;
  acceptedTermsVersion?: string | null;
  acceptedPrivacyVersion?: string | null;
  acceptedAt?: string | null;
  activeServicesCount: number;
  coverageRadius: number | null | undefined;
  hourlyRateInr: number | null | undefined;
  verificationStatus: string;
}

export interface AgentOnboardingState {
  userId: string;
  agentId: string;
  role: 'AGENT';
  mobileVerified: boolean;
  emailVerified: boolean;
  legalAccepted: boolean;
  acceptedTermsVersion: string | null;
  acceptedPrivacyVersion: string | null;
  acceptedAt: string | null;
  requiredTermsVersion: string;
  requiredPrivacyVersion: string;
  profileCompleted: boolean;
  profileCompletion: ProfileCompletionSummary;
  servicesConfigured: boolean;
  activeServicesCount: number;
  verificationStatus: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  currentStage: AgentOnboardingStage;
  canAccessDashboard: boolean;
}

export const ONBOARDING_LANGUAGE_OPTIONS = [
  'English',
  'Telugu',
  'Hindi',
  'Tamil',
  'Kannada',
  'Urdu',
] as const;

export const ONBOARDING_EXPERIENCE_OPTIONS = [
  { id: 'LESS_THAN_1', label: 'Less than 1 year', approxYears: 0 },
  { id: '1_TO_2', label: '1–2 years', approxYears: 1 },
  { id: '3_TO_5', label: '3–5 years', approxYears: 3 },
  { id: '6_TO_10', label: '6–10 years', approxYears: 6 },
  { id: 'MORE_THAN_10', label: 'More than 10 years', approxYears: 10 },
] as const;

export const ONBOARDING_RADIUS_OPTIONS_KM = [5, 10, 15, 25, 50] as const;

export function computeProfileCompletion(input: {
  fullName: string | null | undefined;
  profilePhotoPath: string | null | undefined;
  bio: string | null | undefined;
  experienceYears: number | null | undefined;
  experienceLabel: string | null | undefined;
  languages: string[] | null | undefined;
}): ProfileCompletionSummary {
  const missingFields: string[] = [];
  if (!input.fullName?.trim()) missingFields.push('fullName');
  if (!input.profilePhotoPath?.trim()) missingFields.push('profilePhoto');
  if (!input.bio?.trim()) missingFields.push('bio');
  const hasExperience =
    (typeof input.experienceYears === 'number' && input.experienceYears >= 0) ||
    Boolean(input.experienceLabel?.trim());
  if (!hasExperience) missingFields.push('experience');
  if (!Array.isArray(input.languages) || input.languages.filter((l) => l.trim()).length === 0) {
    missingFields.push('languages');
  }

  const totalRequired = 5;
  const completedCount = totalRequired - missingFields.length;
  const percent = Math.round((completedCount / totalRequired) * 100);
  const status: ProfileCompletionStatus =
    missingFields.length === 0
      ? 'COMPLETE'
      : completedCount <= 2
      ? 'NEEDS_ATTENTION'
      : 'INCOMPLETE';

  return { percent, status, missingFields, completedCount, totalRequired };
}

export function buildAgentOnboardingState(input: OnboardingStateInput): AgentOnboardingState {
  const profileCompletion = computeProfileCompletion(input);
  const profileCompleted = profileCompletion.missingFields.length === 0;
  const servicesConfigured =
    input.activeServicesCount > 0 &&
    typeof input.coverageRadius === 'number' &&
    input.coverageRadius >= 1 &&
    input.coverageRadius <= 200 &&
    typeof input.hourlyRateInr === 'number' &&
    input.hourlyRateInr > 0;

  const normalizedStatus: AgentOnboardingState['verificationStatus'] =
    input.verificationStatus === 'APPROVED' ||
    input.verificationStatus === 'REJECTED' ||
    input.verificationStatus === 'SUSPENDED'
      ? input.verificationStatus
      : 'PENDING';

  let currentStage: AgentOnboardingStage;
  if (!input.mobileVerified) {
    currentStage = 'MOBILE_OTP';
  } else if (!input.legalAccepted) {
    currentStage = 'LEGAL_ACCEPTANCE';
  } else if (!profileCompleted) {
    currentStage = 'PROFILE_COMPLETION';
  } else if (!servicesConfigured) {
    currentStage = 'SERVICE_CONFIGURATION';
  } else if (normalizedStatus === 'REJECTED' || normalizedStatus === 'SUSPENDED') {
    currentStage = 'REJECTED';
  } else if (normalizedStatus === 'APPROVED') {
    currentStage = 'DASHBOARD';
  } else {
    currentStage = 'IDENTITY_VERIFICATION_PENDING';
  }

  return {
    userId: input.userId,
    agentId: input.agentId,
    role: 'AGENT',
    mobileVerified: input.mobileVerified,
    emailVerified: false,
    legalAccepted: input.legalAccepted,
    acceptedTermsVersion: input.acceptedTermsVersion ?? null,
    acceptedPrivacyVersion: input.acceptedPrivacyVersion ?? null,
    acceptedAt: input.acceptedAt ?? null,
    requiredTermsVersion: CURRENT_TERMS_VERSION,
    requiredPrivacyVersion: CURRENT_PRIVACY_VERSION,
    profileCompleted,
    profileCompletion,
    servicesConfigured,
    activeServicesCount: input.activeServicesCount,
    verificationStatus: normalizedStatus,
    currentStage,
    canAccessDashboard:
      input.mobileVerified &&
      input.legalAccepted &&
      profileCompleted &&
      servicesConfigured &&
      normalizedStatus === 'APPROVED',
  };
}
