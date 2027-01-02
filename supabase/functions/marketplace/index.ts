import { errorResponse, json, pagination, routePath } from "../_shared/http.ts";
import { verifyAgentOnboardingJwt, verifyBookAmigoJwt } from "../_shared/security.ts";
import {
  agentDashboardHandler,
  agentJobDetailHandler,
  agentRequestsListHandler,
  agentScheduleHandler,
  bookingChatListHandler,
  bookingChatSendHandler,
  broadcastRealtime,
  createAgentBreakValidatedHandler,
  createAgentTimeOffHandler,
  customerLifecycleNotify,
  deleteAgentTimeOffHandler,
  deviceTokensHandler,
  dispatchOffersForBooking,
  enrichAgentServicesWithBookings,
  handleAgentOfferActionAndNotify,
  realtimeAuthHandler,
  realtimeConfigHandler,
  sendFcmToUsers,
  updateAgentOnlineStatusHandler,
  updateAgentWeeklyScheduleHandler,
} from "../_shared/agentDispatch.ts";
import {
  agentAdditionalWorkListHandler,
  agentEarningsOverviewHandler,
  agentPayoutMethodEnhancedHandler,
  agentQuoteAdditionalWorkHandler,
  agentRewardsHandler,
  createAdditionalWorkRazorpayOrderHandler,
  createAgentAdditionalWorkProposalHandler,
  createEvidenceUploadUrlHandler,
  customerBookingAdditionalWorkHandler,
  customerDecideAdditionalWorkHandler,
  evaluateRewardsForCompletedBooking,
  verifyAdditionalWorkRazorpayPaymentHandler,
} from "../_shared/agentFinanceRewardsWork.ts";
import {
  agentProfileSettingsHandler,
  createSupportEvidenceUploadUrlHandler,
  markAllNotificationsReadHandler,
  notificationPreferencesExtendedHandler,
  notificationsCenterListHandler,
  paymentSupportHandler,
} from "../_shared/agentFinalScreens.ts";
import {
  cancelAgentWorkTypeRequestHandler,
  chooseBestAgentsHandler,
  getAgentBookingReviewHandler,
  getAgentReviewsSummaryHandler,
  getAgentWorkTypeStateHandler,
  requestAgentWorkTypeChangeHandler,
} from "../_shared/fourFeatures.ts";
import {
  bucketAddOrUpdateHandler,
  bucketCheckoutCreateHandler,
  bucketCheckoutVerifyHandler,
  bucketDeleteItemHandler,
  bucketGetHandler,
  bucketPatchItemHandler,
} from "../_shared/customerBucket.ts";
import { reverseCustomerPlace, searchCustomerPlaces } from "../_shared/places.ts";
import { importPKCS8, SignJWT } from "https://esm.sh/jose@6.2.4";

export const MARKETPLACE_BUILD_ID = "marketplace-security-v25-bucket-and-catalog";
const CURRENT_LEGAL_VERSION = "2027-01-01";
const CUSTOMER_PLATFORM_FEE_RATE = 0.15;

function parsePositiveInt(raw: unknown, fallback: number, min: number, max: number) {
  const n = Number(raw);
  return Number.isInteger(n) ? Math.min(max, Math.max(min, n)) : fallback;
}

function normalizeSwitchVariant(raw: unknown) {
  const v = typeof raw === "string" ? raw.trim().toUpperCase() : "NORMAL";
  return v === "POWER" || v === "SMART" ? v : "NORMAL";
}

async function resolveSwitchboardSubtotalPaise(switchCount: number, socketCount: number, boardCount: number, switchVariant: string) {
  const swServiceId = switchVariant === "POWER"
    ? "svc_el_sw_power"
    : switchVariant === "SMART"
      ? "svc_el_sw_smart"
      : "svc_el_sw_normal";
  const pricesRes = await postgrest(
    "Service",
    `select=id,basePrice&id=in.(${encodeURIComponent(swServiceId)},svc_el_socket)`,
  );
  const rows = (pricesRes.data ?? []) as Array<{ id: string; basePrice: number }>;
  const swPrice = Number(rows.find((r) => r.id === swServiceId)?.basePrice ?? 4900);
  const sockPrice = Number(rows.find((r) => r.id === "svc_el_socket")?.basePrice ?? 5900);
  return ((switchCount * swPrice) + (socketCount * sockPrice)) * Math.max(1, boardCount);
}

const TANK_SURCHARGE_SERVICE_IDS = new Set([
  "svc_hc_tank_1000",
  "svc_hc_conc_tank_1000",
  "svc_hc_sump_5000",
]);

function computeFixedSubtotalPaise(serviceId: string, unitPrice: number, quantity: number, extraUnits: number) {
  const base = Math.max(0, Math.round(unitPrice)) * Math.max(1, quantity);
  const extra = TANK_SURCHARGE_SERVICE_IDS.has(serviceId) ? Math.max(0, extraUnits) * 10000 : 0;
  return base + extra;
}

function buildCustomerQuotation(unitPrice: number, _durationMins: number) {
  // Fixed-price service catalog (no hourly multiplication).
  const serviceAmount = Math.max(0, Math.round(unitPrice));
  const platformFeeAmount = Math.round(serviceAmount * CUSTOMER_PLATFORM_FEE_RATE);
  return {
    hourlyRate: serviceAmount,
    serviceAmount,
    platformFeeRate: CUSTOMER_PLATFORM_FEE_RATE,
    platformFeeAmount,
    totalAmount: serviceAmount + platformFeeAmount,
  };
}

const ONBOARDING_LANGUAGE_OPTIONS = ["English", "Telugu", "Hindi", "Tamil", "Kannada", "Urdu"];
const ONBOARDING_EXPERIENCE_OPTIONS = [
  { id: "LESS_THAN_1", label: "Less than 1 year", approxYears: 0 },
  { id: "1_TO_2", label: "1-2 years", approxYears: 1 },
  { id: "3_TO_5", label: "3-5 years", approxYears: 3 },
  { id: "6_TO_10", label: "6-10 years", approxYears: 6 },
  { id: "MORE_THAN_10", label: "More than 10 years", approxYears: 10 },
];
const ONBOARDING_LEGAL_DOCS = {
  terms: {
    id: "TERMS",
    version: CURRENT_LEGAL_VERSION,
    title: "Service Provider Terms & Conditions",
    lastUpdated: CURRENT_LEGAL_VERSION,
    paragraphs: [
      "Operated by: SAAWIKA TECHNOLOGIES PRIVATE LIMITED. Effective Date: 1 January 2027. Registered Office: 1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296. You must accept these Terms & Conditions before completing provider registration or accepting bookings.",
      "1. About BookAmigo: BookAmigo is an online service-booking platform operated by SAAWIKA TECHNOLOGIES PRIVATE LIMITED connecting customers with independent service providers for cleaning, plumbing, electrical work, appliance repair and other listed services.",
      "2. Service Provider Registration: Submit accurate personal, business, identity, address, bank/UPI, photo and qualification details. Documents must be genuine and valid. Notify BookAmigo of changes. Approval does not guarantee minimum bookings or income. Never share credentials or allow unauthorised persons to use your account.",
      "3. Independent Service Provider Relationship: Providers use BookAmigo as independent service providers — not employees, partners, joint venturers or agents. Providers remain responsible for applicable taxes, licences, registrations and statutory obligations.",
      "4. Booking Assignment and Acceptance: Review category, location, time and scope before accepting. Attend confirmed bookings on time and promptly notify BookAmigo if unable to attend. Repeated cancellations, unjustified refusals or no-shows may result in restrictions.",
      "5. Service Standards and Responsibilities: Perform services with reasonable care, skill and diligence; arrive within the confirmed slot; perform only booked or separately approved work; use safe tools; follow safety standards; protect customer property; and report incidents promptly.",
      "6. Pricing and Additional Charges: Follow BookAmigo pricing. Never increase agreed prices independently. Additional work, spare parts or materials must be disclosed and approved by the customer through BookAmigo before starting. Do not demand unauthorised tips or cash payments.",
      "7. Platform Fee, Commission and Deductions: BookAmigo currently charges its platform fee to customers and does not deduct any commission from provider payouts (0% provider commission). Any future provider commission or fee must be disclosed and agreed in advance. Only agreed fees, statutory taxes, verified provider-related refunds/reversals or genuine overpayment recoveries may adjust payouts.",
      "8. Provider Payments and Weekly Settlements: Customer online payments are processed securely through authorised payment gateways such as Razorpay. Eligible completed bookings are settled every Saturday via the provider's registered bank account or UPI details. Disputed amounts may be temporarily held with notice of reason and review date; undisputed amounts remain payable in the normal weekly settlement.",
      "9–10. Cancellations, No-Shows, Property Damage & Complaints: Do not cancel accepted bookings without valid reason or ask customers to cancel to arrange direct work. Report pre-existing damage before starting and report accidental damage immediately. Cooperate with investigations.",
      "11. Additional Services and Off-Platform Transactions: Do not divert customers to personal phone numbers, private accounts or off-platform arrangements to avoid BookAmigo bookings or fees. Additional work must be amended/booked through BookAmigo with customer approval. Violations may result in warnings, suspension or removal.",
      "12. Customer Information and Confidentiality: Use customer contact details and addresses solely to perform accepted BookAmigo bookings. Never sell, share, retain or use customer data to solicit private bookings. Confidentiality continues after leaving the platform.",
      "13–17. Safety, Tools, Reviews, Verification & Suspension: Harassment, theft, fraud, impairment, fake completion records, unauthorised helpers, review manipulation or false documents are prohibited and may lead to warnings, restriction, suspension or termination.",
      "18–20. Liability, Changes & Governing Law: Providers remain responsible for their own service performance, conduct and legal compliance, without excluding BookAmigo's own negligence, fraud, wilful misconduct or non-excludable legal obligations. Governed by the laws of India with jurisdiction of competent courts in Andhra Pradesh.",
      "21. Provider Support & Grievance Redressal: SAAWIKA TECHNOLOGIES PRIVATE LIMITED · Support Email: bookamigo.Support@gmail.com · Phone: 7989322332 · Grievance Officer: Amarnath Padala (Padalaamar@gmail.com) · Address: 1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296. Complaints are acknowledged within 48 hours with a reference number and aimed to be resolved within one month.",
    ],
  },
  privacy: {
    id: "PRIVACY",
    version: CURRENT_LEGAL_VERSION,
    title: "Privacy Policy",
    lastUpdated: CURRENT_LEGAL_VERSION,
    paragraphs: [
      "Operated by: SAAWIKA TECHNOLOGIES PRIVATE LIMITED. Effective Date: 1 January 2027. This policy explains what personal data we collect when you use the BookAmigo website and mobile apps, why we collect it, and your rights under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.",
      "Account details: Your mobile number or email address, and your name. Service professionals also provide a bio, experience, languages spoken, service area, bank/UPI settlement details and verification documents.",
      "Addresses and location: Service addresses and map coordinates are used to dispatch nearby professionals and reach your location accurately. Professionals' live location is shared with an active job's customer while en route and stops once marked arrived or completed.",
      "Payments: Payments are processed by Razorpay. We store payment reference IDs and amounts and never store card numbers, CVV, or UPI PINs.",
      "Grievance Officer: Amarnath Padala (Padalaamar@gmail.com) · Support: bookamigo.Support@gmail.com / 7989322332 · Registered Office: 1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296. We acknowledge grievances within 48 hours and redress them within one month.",
    ],
  },
};

const env = (name: string) => { const value = Deno.env.get(name); if (!value) throw new Error(`Missing ${name}`); return value; };
const withMeta = (body: Record<string, unknown>) => ({ ...body, buildId: MARKETPLACE_BUILD_ID });
const newId = () => crypto.randomUUID().replace(/-/g, "");
const rzpKeyId = () => Deno.env.get("RAZORPAY_KEY_ID") || Deno.env.get("NEXT_PUBLIC_RAZORPAY_KEY_ID") || "";
const rzpKeySecret = () => Deno.env.get("RAZORPAY_KEY_SECRET") || "";

async function getFcmAccessToken(): Promise<string | null> {
  const clientEmail = Deno.env.get("FIREBASE_ADMIN_CLIENT_EMAIL");
  const rawPrivateKey = Deno.env.get("FIREBASE_ADMIN_PRIVATE_KEY");
  const projectId = Deno.env.get("FIREBASE_PROJECT_ID");
  if (!clientEmail || !rawPrivateKey || !projectId) return null;
  const key = await importPKCS8(rawPrivateKey.replace(/\\n/g, "\n"), "RS256");
  const now = Math.floor(Date.now() / 1000);
  const assertion = await new SignJWT({ scope: "https://www.googleapis.com/auth/firebase.messaging" })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(clientEmail)
    .setSubject(clientEmail)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  if (!res.ok) return null;
  const data = await res.json() as { access_token?: string };
  return data.access_token ?? null;
}

async function sendFcmToUser(userId: string, category: "BOOKING" | "CHAT", title: string, body: string, data: Record<string, string> = {}) {
  try {
    const prefRes = await postgrest("NotificationPreference", `select=bookingUpdates,chatMessages&userId=eq.${encodeURIComponent(userId)}&limit=1`);
    const pref = prefRes.data?.[0] as { bookingUpdates?: boolean; chatMessages?: boolean } | undefined;
    if (pref && category === "BOOKING" && pref.bookingUpdates === false) return 0;
    if (pref && category === "CHAT" && pref.chatMessages === false) return 0;
    await postgrest("Notification", "select=id", "POST", { id: newId(), userId, title, body, isRead: false });
    const projectId = Deno.env.get("FIREBASE_PROJECT_ID");
    const accessToken = await getFcmAccessToken();
    if (!projectId || !accessToken) return 0;
    const tokensRes = await postgrest("DeviceToken", `select=token&userId=eq.${encodeURIComponent(userId)}&limit=20`);
    let pushed = 0;
    for (const row of (tokensRes.data ?? []) as Array<{ token: string }>) {
      const fcmRes = await fetch(`https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`, {
        method: "POST",
        headers: { Authorization: `Bearer ${accessToken}`, "content-type": "application/json" },
        body: JSON.stringify({ message: { token: row.token, notification: { title, body }, data } }),
      });
      if (fcmRes.ok) pushed += 1;
    }
    return pushed;
  } catch {
    return 0;
  }
}

async function postgrest(table: string, query: string, method = "GET", body?: unknown, prefer = "count=exact,return=representation") {
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/${table}?${query}`, { method, headers: { apikey: key, Authorization: `Bearer ${key}`, Prefer: prefer, "content-type": "application/json" }, body: body === undefined ? undefined : JSON.stringify(body) });
  if (!response.ok) {
    const detail = await response.text().catch(() => "");
    throw new Error(`PostgREST ${response.status}: ${detail.slice(0, 300)}`);
  }
  return { data: await response.json(), count: Number(response.headers.get("content-range")?.split("/")[1] ?? 0) };
}

async function rpc(name: string, body: Record<string, unknown>) {
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/rpc/${name}`, { method: "POST", headers: { apikey: key, Authorization: `Bearer ${key}`, "content-type": "application/json" }, body: JSON.stringify(body) });
  if (!response.ok) {
    const detail = (await response.text()).slice(0, 500);
    throw new Error(`RPC_${response.status}:${detail}`);
  }
  return response.status === 204 ? null : await response.json();
}

async function logStatusEvent(bookingId: string, actorId: string | null, status: string, note: string) {
  try {
    await postgrest("BookingStatusEvent", "select=id", "POST", { id: newId(), bookingId, actorId, status, note });
  } catch {
    // Non-fatal history annotation
  }
}

async function signStorageObject(method: string, bucket: string, objectPath: string, expiresIn = 300) {
  const baseUrl = env("SUPABASE_URL");
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const res = await fetch(`${baseUrl}/storage/v1/object/${method}/${bucket}/${objectPath}`, {
    method: "POST",
    headers: { apikey: key, Authorization: `Bearer ${key}`, "content-type": "application/json" },
    body: JSON.stringify({ expiresIn }),
  });
  if (!res.ok) throw new Error(`Storage sign ${res.status}`);
  const payload = await res.json() as { url?: string; signedURL?: string };
  const rawPath = payload.url ?? payload.signedURL ?? "";
  if (!rawPath) throw new Error("Missing signed storage path");
  const fullUrl = rawPath.startsWith("http")
    ? rawPath
    : rawPath.startsWith("/storage/v1")
    ? `${baseUrl}${rawPath}`
    : `${baseUrl}/storage/v1${rawPath.startsWith("/") ? rawPath : `/${rawPath}`}`;
  return { signedUrl: fullUrl, path: objectPath };
}

function computeCompletionSummary(input: {
  fullName?: string | null;
  profilePhotoPath?: string | null;
  bio?: string | null;
  experienceYears?: number | null;
  experienceLabel?: string | null;
  languages?: string[] | null;
}) {
  const missing: string[] = [];
  if (!input.fullName?.trim()) missing.push("fullName");
  if (!input.profilePhotoPath?.trim()) missing.push("profilePhoto");
  if (!input.bio?.trim()) missing.push("bio");
  const hasExp = (typeof input.experienceYears === "number" && input.experienceYears >= 0) || Boolean(input.experienceLabel?.trim());
  if (!hasExp) missing.push("experience");
  if (!Array.isArray(input.languages) || input.languages.filter((l) => l.trim()).length === 0) missing.push("languages");
  const completedCount = 5 - missing.length;
  const percent = Math.round((completedCount / 5) * 100);
  return {
    percent,
    status: missing.length === 0 ? "COMPLETE" : completedCount <= 2 ? "NEEDS_ATTENTION" : "INCOMPLETE",
    missingFields: missing,
    completedCount,
    totalRequired: 5,
  };
}

async function computeAgentOnboarding(userId: string) {
  const [userRes, profileRes, legalRes] = await Promise.all([
    postgrest("User", `select=id,name,email,phone,firebaseUid,role&id=eq.${encodeURIComponent(userId)}&limit=1`),
    postgrest("AgentProfile", `select=id,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,servicesConfiguredAt,coverageRadius,workType,status,verificationStatus&userId=eq.${encodeURIComponent(userId)}&limit=1`),
    postgrest("AgentLegalAcceptance", `select=id,termsVersion,privacyVersion,acceptedAt&userId=eq.${encodeURIComponent(userId)}&termsVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&privacyVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&limit=1`),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profileRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof) return null;
  const svcRes = await postgrest("AgentService", `select=id&agentId=eq.${encodeURIComponent(String(prof.id))}`);
  const legal = legalRes.data?.[0] as Record<string, unknown> | undefined;
  const mobileVerified = Boolean(user.firebaseUid && user.phone);
  const legalAccepted = Boolean(legal);
  const completion = computeCompletionSummary({
    fullName: (prof.name ?? user.name) as string | null,
    profilePhotoPath: prof.profilePhotoPath as string | null,
    bio: prof.bio as string | null,
    experienceYears: prof.experienceYears as number | null,
    experienceLabel: prof.experienceLabel as string | null,
    languages: (prof.languages ?? []) as string[],
  });
  const profileCompleted = completion.missingFields.length === 0;
  const activeServicesCount = svcRes.count ?? svcRes.data?.length ?? 0;
  const coverageRadius = typeof prof.coverageRadius === "number" ? prof.coverageRadius : 0;
  const hourlyRateInr = typeof prof.hourlyRateInr === "number" ? prof.hourlyRateInr : null;
  const servicesConfigured = activeServicesCount > 0 && coverageRadius >= 1 && coverageRadius <= 200 && (Boolean(prof.servicesConfiguredAt) || (typeof hourlyRateInr === "number" && hourlyRateInr > 0));
  const verStatus = prof.verificationStatus === "APPROVED" || prof.verificationStatus === "REJECTED" || prof.verificationStatus === "SUSPENDED" ? String(prof.verificationStatus) : "PENDING";
  let currentStage = "IDENTITY_VERIFICATION_PENDING";
  if (!mobileVerified) currentStage = "MOBILE_OTP";
  else if (!legalAccepted) currentStage = "LEGAL_ACCEPTANCE";
  else if (!profileCompleted) currentStage = "PROFILE_COMPLETION";
  else if (!servicesConfigured) currentStage = "SERVICE_CONFIGURATION";
  else if (verStatus === "REJECTED" || verStatus === "SUSPENDED") currentStage = "REJECTED";
  else if (verStatus === "APPROVED") currentStage = "DASHBOARD";
  return {
    userId,
    agentId: String(prof.id),
    role: "AGENT",
    mobileVerified,
    emailVerified: false,
    legalAccepted,
    acceptedTermsVersion: legal?.termsVersion ?? null,
    acceptedPrivacyVersion: legal?.privacyVersion ?? null,
    acceptedAt: legal?.acceptedAt ?? null,
    requiredTermsVersion: CURRENT_LEGAL_VERSION,
    requiredPrivacyVersion: CURRENT_LEGAL_VERSION,
    profileCompleted,
    profileCompletion: completion,
    servicesConfigured,
    activeServicesCount,
    verificationStatus: verStatus,
    workType: typeof prof.workType === "string" ? prof.workType : "SERVICE_TO_SERVICE",
    currentStage,
    canAccessDashboard: mobileVerified && legalAccepted && profileCompleted && servicesConfigured && verStatus === "APPROVED",
  };
}

async function agentLegalDocuments(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const legalRes = await postgrest("AgentLegalAcceptance", `select=id,termsVersion,privacyVersion,acceptedAt&userId=eq.${encodeURIComponent(claims.userId)}&termsVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&privacyVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&limit=1`);
  const row = legalRes.data?.[0] as Record<string, unknown> | undefined;
  return {
    ...ONBOARDING_LEGAL_DOCS,
    acceptance: {
      accepted: Boolean(row),
      termsVersion: row?.termsVersion ?? null,
      privacyVersion: row?.privacyVersion ?? null,
      acceptedAt: row?.acceptedAt ?? null,
    },
  };
}

async function acceptAgentLegal(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (!body || body.accepted !== true || body.termsVersion !== CURRENT_LEGAL_VERSION || body.privacyVersion !== CURRENT_LEGAL_VERSION) {
    return errorResponse("VALIDATION_ERROR", "Valid document versions and explicit acceptance are required.", 400);
  }
  const existing = await postgrest("AgentLegalAcceptance", `select=id,userId,role,termsVersion,privacyVersion,acceptedAt&userId=eq.${encodeURIComponent(claims.userId)}&termsVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&privacyVersion=eq.${encodeURIComponent(CURRENT_LEGAL_VERSION)}&limit=1`);
  let row = existing.data?.[0] as Record<string, unknown> | undefined;
  if (!row) {
    const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() ?? "unknown";
    const ipDigest = Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(ip)))).map((b) => b.toString(16).padStart(2, "0")).join("");
    const inserted = await postgrest("AgentLegalAcceptance", "select=id,userId,role,termsVersion,privacyVersion,acceptedAt", "POST", {
      id: crypto.randomUUID(),
      userId: claims.userId,
      role: "AGENT",
      termsVersion: CURRENT_LEGAL_VERSION,
      privacyVersion: CURRENT_LEGAL_VERSION,
      platform: typeof body.platform === "string" ? body.platform.slice(0, 32) : null,
      sourceIpHash: ipDigest,
    });
    row = inserted.data?.[0] as Record<string, unknown> | undefined;
    await postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "AGENT_LEGAL_ACCEPTED",
      entity: "AgentLegalAcceptance",
      targetType: "AgentLegalAcceptance",
      targetId: String(row?.id ?? claims.userId),
      metadata: { termsVersion: CURRENT_LEGAL_VERSION, privacyVersion: CURRENT_LEGAL_VERSION },
    });
  }
  const onboarding = await computeAgentOnboarding(claims.userId);
  return {
    acceptance: {
      accepted: true,
      userId: claims.userId,
      role: "AGENT",
      termsVersion: String(row?.termsVersion ?? CURRENT_LEGAL_VERSION),
      privacyVersion: String(row?.privacyVersion ?? CURRENT_LEGAL_VERSION),
      acceptedAt: String(row?.acceptedAt ?? new Date().toISOString()),
    },
    onboarding,
  };
}

async function getAgentOnboardingProfile(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const [userRes, profileRes] = await Promise.all([
    postgrest("User", `select=id,name,email,phone,firebaseUid,role&id=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest("AgentProfile", `select=id,userId,name,bio,bioAudioPath,bioAudioLanguage,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,coverageRadius,status,verificationStatus&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profileRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  let profilePhotoUrl: string | null = null;
  if (typeof prof.profilePhotoPath === "string" && prof.profilePhotoPath.trim()) {
    try {
      profilePhotoUrl = (await signStorageObject("sign", "profile-photos", prof.profilePhotoPath.trim(), 600)).signedUrl;
    } catch {
      profilePhotoUrl = null;
    }
  }
  let bioAudioUrl: string | null = null;
  if (typeof prof.bioAudioPath === "string" && prof.bioAudioPath.trim()) {
    try {
      bioAudioUrl = (await signStorageObject("sign", "agent-voice-bios", prof.bioAudioPath.trim(), 600)).signedUrl;
    } catch {
      bioAudioUrl = null;
    }
  }
  const docRes = await postgrest("AgentProfile", `select=verificationDocPath&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`).catch(() => ({ data: [] }));
  const verificationDocPath = typeof (docRes.data?.[0] as Record<string, unknown> | undefined)?.verificationDocPath === "string"
    ? String((docRes.data?.[0] as Record<string, unknown>).verificationDocPath)
    : null;
  const completion = computeCompletionSummary({
    fullName: (prof.name ?? user.name) as string | null,
    profilePhotoPath: prof.profilePhotoPath as string | null,
    bio: (prof.bio as string | null) || (typeof prof.bioAudioPath === "string" && prof.bioAudioPath.trim() ? "Voice introduction uploaded" : null),
    experienceYears: prof.experienceYears as number | null,
    experienceLabel: prof.experienceLabel as string | null,
    languages: (prof.languages ?? []) as string[],
  });
  return {
    profile: {
      id: String(prof.id),
      userId: claims.userId,
      fullName: String(prof.name ?? user.name ?? ""),
      email: user.email ?? null,
      phone: user.phone ?? null,
      mobileVerified: Boolean(user.firebaseUid && user.phone),
      emailVerified: false,
      bio: prof.bio ?? "",
      bioAudioPath: prof.bioAudioPath ?? null,
      bioAudioUrl,
      bioAudioLanguage: prof.bioAudioLanguage ?? null,
      experienceYears: typeof prof.experienceYears === "number" ? prof.experienceYears : null,
      experienceLabel: prof.experienceLabel ?? null,
      languages: Array.isArray(prof.languages) ? prof.languages : [],
      profilePhotoPath: prof.profilePhotoPath ?? null,
      profilePhotoUrl,
      verificationDocPath,
      coverageRadius: typeof prof.coverageRadius === "number" ? prof.coverageRadius : 10,
      hourlyRateInr: typeof prof.hourlyRateInr === "number" ? prof.hourlyRateInr : null,
      verificationStatus: String(prof.verificationStatus ?? "PENDING"),
    },
    completion,
    config: {
      maxBioLength: 500,
      isBioMandatory: true,
      languageOptions: ONBOARDING_LANGUAGE_OPTIONS,
      experienceOptions: ONBOARDING_EXPERIENCE_OPTIONS,
    },
  };
}

async function patchAgentOnboardingProfile(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (!body) return errorResponse("VALIDATION_ERROR", "Profile payload is required.", 400);
  if ("role" in body || "status" in body || "verificationStatus" in body || "phone" in body || "email" in body || "userId" in body || "agentId" in body) {
    return errorResponse("FORBIDDEN", "Protected account and verification fields cannot be changed here.", 403);
  }
  const fullName = typeof body.name === "string" ? body.name.trim() : typeof body.fullName === "string" ? body.fullName.trim() : "";
  const rawBioAudioPath = typeof body.bioAudioPath === "string" ? body.bioAudioPath.trim() : "";
  const bio = typeof body.bio === "string" && body.bio.trim()
    ? body.bio.trim()
    : rawBioAudioPath
      ? "Voice introduction recorded for admin review."
      : "";
  if (!fullName || fullName.length > 100) return errorResponse("VALIDATION_ERROR", "Please enter a valid full name (1-100 characters).", 400);
  if (!bio || bio.length > 500) return errorResponse("VALIDATION_ERROR", "Professional biography (or voice introduction) must be 1-500 characters.", 400);
  const expOpt = typeof body.experienceLabel === "string" ? ONBOARDING_EXPERIENCE_OPTIONS.find((o) => o.id === body.experienceLabel || o.label === body.experienceLabel) : undefined;
  const expYears = typeof body.experienceYears === "number" && Number.isInteger(body.experienceYears) && body.experienceYears >= 0 && body.experienceYears <= 60 ? body.experienceYears : expOpt?.approxYears ?? null;
  if (expYears === null) return errorResponse("VALIDATION_ERROR", "Please select your years of experience.", 400);
  const languages = Array.isArray(body.languages) ? Array.from(new Set(body.languages.filter((x) => typeof x === "string").map((x) => x.trim()).filter(Boolean))) : [];
  if (languages.length === 0) return errorResponse("VALIDATION_ERROR", "Select at least one language you speak.", 400);
  const patchPayload: Record<string, unknown> = {
    name: fullName,
    bio,
    experienceYears: expYears,
    experienceLabel: expOpt?.id ?? (typeof body.experienceLabel === "string" ? body.experienceLabel.trim().slice(0, 60) : null),
    languages,
    updatedAt: new Date().toISOString(),
  };
  if (body.removeBioAudio === true) {
    patchPayload.bioAudioPath = null;
  } else if (rawBioAudioPath) {
    if (!rawBioAudioPath.startsWith(`${claims.userId}/`) || rawBioAudioPath.includes("..")) {
      return errorResponse("FORBIDDEN", "Invalid voice bio ownership path.", 403);
    }
    patchPayload.bioAudioPath = rawBioAudioPath;
  }
  if (typeof body.bioAudioLanguage === "string" && body.bioAudioLanguage.trim()) {
    patchPayload.bioAudioLanguage = body.bioAudioLanguage.trim().slice(0, 32);
  }
  if (body.removeProfilePhoto === true) {
    patchPayload.profilePhotoPath = null;
  } else if (typeof body.profilePhotoPath === "string" && body.profilePhotoPath.trim()) {
    const cleanPath = body.profilePhotoPath.trim();
    if (!cleanPath.startsWith(`${claims.userId}/`) || cleanPath.includes("..")) {
      return errorResponse("FORBIDDEN", "Invalid profile photo ownership path.", 403);
    }
    patchPayload.profilePhotoPath = cleanPath;
  }
  if (typeof body.verificationDocPath === "string" && body.verificationDocPath.trim()) {
    const cleanDocPath = body.verificationDocPath.trim();
    if (!cleanDocPath.startsWith(`${claims.userId}/`) || cleanDocPath.includes("..")) {
      return errorResponse("FORBIDDEN", "Invalid verification document ownership path.", 403);
    }
    patchPayload.verificationDocPath = cleanDocPath;
  }
  await Promise.all([
    postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", patchPayload),
    postgrest("User", `id=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { name: fullName, updatedAt: new Date().toISOString() }),
  ]);
  await postgrest("AuditLog", "select=id", "POST", {
    id: crypto.randomUUID(),
    actorId: claims.userId,
    action: "AGENT_PROFILE_UPDATED",
    entity: "AgentProfile",
    targetType: "AgentProfile",
    targetId: claims.userId,
  });
  const updated = await getAgentOnboardingProfile(claims);
  if (updated instanceof Response) return updated;
  return { ...updated, onboarding: await computeAgentOnboarding(claims.userId) };
}

async function createProfilePhotoUploadUrl(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const fileName = typeof body?.fileName === "string" ? body.fileName.trim() : "";
  const mimeType = typeof body?.mimeType === "string" ? body.mimeType.trim().toLowerCase() : "";
  const sizeBytes = typeof body?.sizeBytes === "number" ? body.sizeBytes : 0;
  if (!fileName || fileName.length > 128 || !/^[a-zA-Z0-9._-]+$/.test(fileName)) return errorResponse("VALIDATION_ERROR", "Valid file name is required.", 400);
  if (!["image/jpeg", "image/png", "image/webp"].includes(mimeType)) return errorResponse("VALIDATION_ERROR", "Profile photo must be JPEG, PNG, or WEBP.", 400);
  if (!Number.isInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > 5 * 1024 * 1024) return errorResponse("VALIDATION_ERROR", "Profile photo must be between 1 byte and 5 MB.", 400);
  const objectPath = `${claims.userId}/${Date.now()}-${fileName}`;
  return await signStorageObject("upload/sign", "profile-photos", objectPath, 300);
}

async function createVerificationDocUploadUrl(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const fileName = typeof body?.fileName === "string" ? body.fileName.trim() : "";
  const mimeType = typeof body?.mimeType === "string" ? body.mimeType.trim().toLowerCase() : "";
  const sizeBytes = typeof body?.sizeBytes === "number" ? body.sizeBytes : 0;
  if (!fileName || fileName.length > 128 || !/^[a-zA-Z0-9._-]+$/.test(fileName)) return errorResponse("VALIDATION_ERROR", "Valid file name is required.", 400);
  if (!["image/jpeg", "image/png", "image/webp", "application/pdf"].includes(mimeType)) return errorResponse("VALIDATION_ERROR", "Verification document must be JPEG, PNG, WEBP, or PDF.", 400);
  if (!Number.isInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > 5 * 1024 * 1024) return errorResponse("VALIDATION_ERROR", "Verification document must be between 1 byte and 5 MB.", 400);
  const objectPath = `${claims.userId}/${Date.now()}-${fileName}`;
  return await signStorageObject("upload/sign", "verification-docs", objectPath, 300);
}

async function createBioAudioUploadUrl(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const fileName = typeof body?.fileName === "string" ? body.fileName.trim() : "";
  const mimeType = typeof body?.mimeType === "string" ? body.mimeType.trim().toLowerCase() : "";
  const sizeBytes = typeof body?.sizeBytes === "number" ? body.sizeBytes : 0;
  if (!fileName || fileName.length > 128 || !/^[a-zA-Z0-9._-]+$/.test(fileName)) return errorResponse("VALIDATION_ERROR", "Valid audio file name is required.", 400);
  if (!["audio/mp4", "audio/m4a", "audio/x-m4a", "audio/mpeg", "audio/aac", "audio/amr", "audio/3gpp", "audio/wav", "audio/webm"].includes(mimeType)) {
    return errorResponse("VALIDATION_ERROR", "Voice bio must be M4A, MP4, AAC, AMR, WAV, MP3, or WEBM audio.", 400);
  }
  if (!Number.isInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > 5 * 1024 * 1024) return errorResponse("VALIDATION_ERROR", "Voice bio audio must be between 1 byte and 5 MB.", 400);
  const objectPath = `${claims.userId}/${Date.now()}-${fileName}`;
  return await signStorageObject("upload/sign", "agent-voice-bios", objectPath, 300);
}

async function reportExtraWorkDone(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const workDescription = typeof body?.workDescription === "string" ? body.workDescription.trim() : "";
  const extraPaidPaise = typeof body?.extraPaidPaise === "number" ? Math.round(body.extraPaidPaise) : 0;
  if (workDescription.length < 2 || workDescription.length > 500) {
    return errorResponse("VALIDATION_ERROR", "Please describe the extra work done (2-500 characters).", 400);
  }
  if (!Number.isInteger(extraPaidPaise) || extraPaidPaise <= 0 || extraPaidPaise > 50_000_000) {
    return errorResponse("VALIDATION_ERROR", "Please enter a valid extra amount paid.", 400);
  }
  try {
    const report = await rpc("bookamigo_report_extra_work", {
      p_customer_id: claims.userId,
      p_booking_id: bookingId,
      p_work_description: workDescription,
      p_extra_paid_paise: extraPaidPaise,
    });
    return { report };
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Could not record extra work report.";
    if (msg.includes("BOOKING_NOT_OWNED") || msg.includes("BOOKING_NOT_FOUND")) return errorResponse("NOT_FOUND", "Booking not found.", 404);
    if (msg.includes("BOOKING_NOT_COMPLETED")) return errorResponse("INVALID_STATE", "Extra work can be reported only after the booking is completed.", 409);
    if (msg.includes("AGENT_NOT_ASSIGNED")) return errorResponse("INVALID_STATE", "No professional is assigned to this booking.", 409);
    return errorResponse("EXTRA_WORK_REPORT_ERROR", "Could not submit extra work report right now.", 400);
  }
}

async function getAgentServicesConfig(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const [profRes, catsRes, svcsRes] = await Promise.all([
    postgrest("AgentProfile", `select=id,coverageRadius,hourlyRateInr,servicesConfiguredAt,verificationStatus&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest("ServiceCategory", "select=id,name,slug,icon,group,sortOrder,isActive&isActive=eq.true&order=sortOrder.asc,name.asc"),
    postgrest("Service", "select=id,categoryId,name,slug,description,cluster,basePrice,isActive&isActive=eq.true&order=name.asc"),
  ]);
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!prof) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  const selectedRes = await postgrest("AgentService", `select=id,serviceId,price,isActive,service:Service(id,categoryId,name,slug,basePrice)&agentId=eq.${encodeURIComponent(String(prof.id))}`);
  const allServices = (svcsRes.data ?? []) as Array<Record<string, unknown>>;
  const byCategory = new Map<string, Array<Record<string, unknown>>>();
  for (const s of allServices) {
    const cid = String(s.categoryId);
    const list = byCategory.get(cid) ?? [];
    list.push({ id: s.id, categoryId: cid, name: s.name, slug: s.slug, description: s.description ?? null, cluster: s.cluster ?? null, basePrice: Number(s.basePrice ?? 0), isActive: Boolean(s.isActive) });
    byCategory.set(cid, list);
  }
  const categoriesList = ((catsRes.data ?? []) as Array<Record<string, unknown>>).map((c) => ({
    id: String(c.id),
    name: String(c.name),
    slug: String(c.slug),
    icon: c.icon ?? null,
    isActive: Boolean(c.isActive),
    services: byCategory.get(String(c.id)) ?? [],
  }));
  const selectedServices = ((selectedRes.data ?? []) as Array<Record<string, unknown>>).map((row) => {
    const svc = (row.service ?? null) as Record<string, unknown> | null;
    const pricePaise = Number(row.price ?? 0);
    return {
      id: String(row.id),
      serviceId: String(row.serviceId),
      categoryId: String(svc?.categoryId ?? ""),
      serviceName: String(svc?.name ?? ""),
      pricePaise,
      rateInr: Math.max(1, Math.round(pricePaise / 100)),
      isActive: Boolean(row.isActive),
    };
  });
  const verStatus = String(prof.verificationStatus ?? "PENDING");
  return await enrichAgentServicesWithBookings(String(prof.id), {
    categories: categoriesList,
    selectedServices,
    configuration: {
      coverageRadiusKm: typeof prof.coverageRadius === "number" ? prof.coverageRadius : 10,
      hourlyRateInr: typeof prof.hourlyRateInr === "number" ? prof.hourlyRateInr : null,
      verificationStatus: verStatus,
      isBookableByCustomers: verStatus === "APPROVED",
      servicesConfigured: Boolean(prof.servicesConfiguredAt) || (typeof prof.hourlyRateInr === "number" && prof.hourlyRateInr > 0),
      radiusOptionsKm: [5, 10, 15, 25, 50],
      minRadiusKm: 1,
      maxRadiusKm: 200,
    },
  });
}

async function putAgentServicesConfig(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (!body) return errorResponse("VALIDATION_ERROR", "Service configuration payload is required.", 400);
  const coverageRadiusKm = typeof body.coverageRadiusKm === "number" ? Math.trunc(body.coverageRadiusKm) : 0;
  const rawHourly = body.hourlyRateInr;
  let hourlyRateInr: number | null = null;
  if (rawHourly !== undefined && rawHourly !== null) {
    if (typeof rawHourly !== "number" || !Number.isFinite(rawHourly) || rawHourly < 0 || rawHourly > 100000) {
      return errorResponse("VALIDATION_ERROR", "Hourly rate must be between ₹1 and ₹1,00,000, or left optional.", 400);
    }
    hourlyRateInr = Math.trunc(rawHourly) > 0 ? Math.trunc(rawHourly) : null;
  }
  const rawItems = Array.isArray(body.items) ? body.items : [];
  if (coverageRadiusKm < 1 || coverageRadiusKm > 200) return errorResponse("VALIDATION_ERROR", "Service radius must be between 1 and 200 km.", 400);
  if (rawItems.length === 0) return errorResponse("VALIDATION_ERROR", "Select at least one service to offer.", 400);
  const seenIds = new Set<string>();
  const rpcItems: Array<{ serviceId: string; pricePaise: number; isActive: boolean }> = [];
  for (const item of rawItems) {
    if (!item || typeof item !== "object") continue;
    const obj = item as Record<string, unknown>;
    const serviceId = typeof obj.serviceId === "string" ? obj.serviceId.trim() : "";
    const itemRate = typeof obj.rateInr === "number" && Number.isFinite(obj.rateInr) ? Math.trunc(obj.rateInr) : 0;
    if (itemRate < 0 || itemRate > 100000) {
      return errorResponse("VALIDATION_ERROR", "Service rate must be a positive INR amount or left optional.", 400);
    }
    const effectiveItemRate = itemRate > 0 ? itemRate : (hourlyRateInr ?? 0);
    if (!serviceId || seenIds.has(serviceId)) return errorResponse("VALIDATION_ERROR", "Duplicate or invalid service selection.", 400);
    seenIds.add(serviceId);
    rpcItems.push({ serviceId, pricePaise: effectiveItemRate > 0 ? effectiveItemRate * 100 : 0, isActive: obj.isActive !== false });
  }
  const profRes = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profRes.data?.[0]?.id;
  if (!agentId) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  try {
    await rpc("bookamigo_save_agent_services", {
      p_agent_id: agentId,
      p_coverage_radius: coverageRadiusKm,
      p_hourly_rate_inr: hourlyRateInr,
      p_items: rpcItems,
    });
  } catch (err) {
    const msg = err instanceof Error ? err.message : "";
    if (msg.includes("INACTIVE_OR_UNKNOWN_SERVICE")) return errorResponse("VALIDATION_ERROR", "One or more selected services are inactive or invalid.", 400);
    return errorResponse("CONFLICT", "Could not save your service configuration.", 409);
  }
  await postgrest("AuditLog", "select=id", "POST", {
    id: crypto.randomUUID(),
    actorId: claims.userId,
    action: "AGENT_SERVICES_CONFIGURED",
    entity: "AgentProfile",
    targetType: "AgentProfile",
    targetId: agentId,
    metadata: { coverageRadiusKm, hourlyRateInr, serviceCount: rpcItems.length },
  });
  const latest = await getAgentServicesConfig(claims);
  if (latest instanceof Response) return latest;
  return { ...latest, onboarding: await computeAgentOnboarding(claims.userId) };
}

async function categories() {
  const result = await postgrest("ServiceCategory", "select=id,name,slug,icon,group,sortOrder&isActive=eq.true&order=sortOrder.asc,name.asc");
  return { categories: result.data ?? [] };
}

async function services(request: Request) {
  const params = new URL(request.url).searchParams;
  const page = Math.max(1, Number(params.get("page") ?? "1") || 1);
  const limit = Math.min(200, Math.max(1, Number(params.get("limit") ?? "150") || 150));
  const offset = (page - 1) * limit;
  const baseFilters = [
    "isActive=eq.true",
    "category.isActive=eq.true",
    `offset=${offset}`,
    `limit=${limit}`,
    "order=cluster.asc.nullslast,basePrice.asc,name.asc",
  ];
  const fallbackFilters = [
    "isActive=eq.true",
    "category.isActive=eq.true",
    `offset=${offset}`,
    `limit=${limit}`,
    "order=basePrice.asc,name.asc",
  ];
  if (params.get("categoryId")) {
    const f = `categoryId=eq.${encodeURIComponent(params.get("categoryId")!)}`;
    baseFilters.push(f);
    fallbackFilters.push(f);
  }
  if (params.get("search")?.trim()) {
    const f = `name=ilike.*${encodeURIComponent(params.get("search")!.trim())}*`;
    baseFilters.push(f);
    fallbackFilters.push(f);
  }
  try {
    const result = await postgrest(
      "Service",
      `select=id,categoryId,name,slug,description,basePrice,cluster,pricingMode,isPricePending,category:ServiceCategory!inner(id,name,slug,isActive)&${baseFilters.join("&")}`,
    );
    return { services: result.data ?? [], pagination: { page, limit, total: result.count } };
  } catch {
    const result = await postgrest(
      "Service",
      `select=id,categoryId,name,slug,description,basePrice,category:ServiceCategory!inner(id,name,slug,isActive)&${fallbackFilters.join("&")}`,
    );
    return { services: result.data ?? [], pagination: { page, limit, total: result.count } };
  }
}

async function providers(request: Request) {
  const { page, limit, offset } = pagination(request.url);
  const params = new URL(request.url).searchParams;
  const serviceId = params.get("serviceId");
  const reqLat = params.get("lat") !== null ? Number(params.get("lat")) : NaN;
  const reqLng = params.get("lng") !== null ? Number(params.get("lng")) : NaN;
  const hasCustomerCoords = Number.isFinite(reqLat) && Number.isFinite(reqLng);
  const result = await postgrest(
    "AgentProfile",
    `select=id,userId,name,bio,experienceYears,verificationStatus,coverageRadius,isOnline,baseLat,baseLng,user:User!inner(isSuspended),services:AgentService(serviceId,price,isActive,service:Service(id,name,basePrice))&status=eq.APPROVED&verificationStatus=eq.APPROVED&user.isSuspended=eq.false&offset=${offset}&limit=${limit}&order=createdAt.desc`,
  );
  const rows = (result.data ?? []) as Array<Record<string, unknown>>;
  const agentIds = rows.map((r) => String(r.id));
  const reviewMap = new Map<string, { sum: number; count: number }>();
  if (agentIds.length > 0) {
    try {
      const reviewsRes = await postgrest("Review", `select=agentId,rating&agentId=in.(${agentIds.map((id) => encodeURIComponent(id)).join(",")})&limit=1000`);
      for (const rev of (reviewsRes.data ?? []) as Array<{ agentId?: string; rating?: number }>) {
        if (!rev.agentId || typeof rev.rating !== "number") continue;
        const curr = reviewMap.get(rev.agentId) ?? { sum: 0, count: 0 };
        curr.sum += rev.rating;
        curr.count += 1;
        reviewMap.set(rev.agentId, curr);
      }
    } catch {
      // keep empty review summary if query fails
    }
  }
  const filtered = rows
    .filter((row) => {
      if (hasCustomerCoords && typeof row.baseLat === "number" && typeof row.baseLng === "number") {
        const radius = typeof row.coverageRadius === "number" ? row.coverageRadius : 10;
        const dLat = ((reqLat - row.baseLat) * Math.PI) / 180;
        const dLng = ((reqLng - row.baseLng) * Math.PI) / 180;
        const a = Math.sin(dLat / 2) ** 2 + Math.cos((row.baseLat * Math.PI) / 180) * Math.cos((reqLat * Math.PI) / 180) * Math.sin(dLng / 2) ** 2;
        const distKm = 2 * 6371 * Math.asin(Math.sqrt(a));
        if (distKm > radius) return false;
      }
      if (!serviceId) return true;
      const svcs = Array.isArray(row.services) ? row.services as Array<Record<string, unknown>> : [];
      return svcs.some((s) => s.serviceId === serviceId && s.isActive === true);
    })
    .map((row) => {
      const stats = reviewMap.get(String(row.id));
      const rating = stats && stats.count > 0 ? Number((stats.sum / stats.count).toFixed(1)) : null;
      const svcs = Array.isArray(row.services) ? row.services as Array<Record<string, unknown>> : [];
      const matched = serviceId ? svcs.find((s) => s.serviceId === serviceId && s.isActive === true) : null;
      return {
        id: row.id,
        userId: row.userId,
        name: row.name,
        bio: row.bio ?? null,
        experienceYears: row.experienceYears ?? null,
        verificationStatus: row.verificationStatus,
        coverageRadiusKm: typeof row.coverageRadius === "number" ? row.coverageRadius : 10,
        isOnline: Boolean(row.isOnline),
        hourlyRatePaise: matched && typeof matched.price === "number" ? matched.price : null,
        rating,
        reviewCount: stats?.count ?? 0,
      };
    });
  return { providers: filtered, pagination: { page, limit, total: result.count } };
}

async function profile(_request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const table = claims.role === "CUSTOMER" ? "CustomerProfile" : "AgentProfile";
  const result = await postgrest(table, `select=*&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  return { profile: result.data?.[0] ?? null };
}

async function addresses(_request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const result = await postgrest(
    "Address",
    `select=id,label,line1,landmark,city,pincode,lat,lng,isDefault&userId=eq.${encodeURIComponent(claims.userId)}&order=isDefault.desc,createdAt.desc`,
  );
  return { addresses: result.data ?? [] };
}

async function createAddress(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (!body || typeof body.label !== "string" || typeof body.line1 !== "string" || typeof body.city !== "string" || typeof body.pincode !== "string") {
    return errorResponse("VALIDATION_ERROR", "Address label, street address, city, and pincode are required.", 400);
  }
  const label = body.label.trim();
  const line1 = body.line1.trim();
  const city = body.city.trim();
  const pincode = body.pincode.replace(/\s+/g, "").trim();
  if (!label || !line1 || !city) {
    return errorResponse("VALIDATION_ERROR", "Please enter address label, street line, and city.", 400);
  }
  if (!/^\d{6}$/.test(pincode)) {
    return errorResponse("VALIDATION_ERROR", "Please enter a valid 6-digit pincode.", 400);
  }
  const landmark = typeof body.landmark === "string" && body.landmark.trim() ? body.landmark.trim().slice(0, 120) : null;
  const lat = typeof body.lat === "number" && Number.isFinite(body.lat) ? body.lat : null;
  const lng = typeof body.lng === "number" && Number.isFinite(body.lng) ? body.lng : null;
  const existing = await postgrest("Address", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const isDefault = body.isDefault === true || !(existing.data?.length);
  if (isDefault) {
    await postgrest("Address", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { isDefault: false });
  }
  const id = newId();
  const result = await postgrest(
    "Address",
    "select=id,label,line1,landmark,city,pincode,lat,lng,isDefault",
    "POST",
    { id, userId: claims.userId, label, line1, landmark, city, pincode, lat, lng, isDefault },
  );
  return { address: result.data?.[0] ?? null };
}

async function updateProfile(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (!body || typeof body.name !== "string" || !body.name.trim()) return errorResponse("VALIDATION_ERROR", "Name is required.", 400);
  const name = body.name.trim().slice(0, 100);
  const now = new Date().toISOString();
  await postgrest("User", `id=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { name, updatedAt: now });
  const table = claims.role === "CUSTOMER" ? "CustomerProfile" : "AgentProfile";
  const existing = await postgrest(table, `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (existing.data?.length) {
    const result = await postgrest(table, `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { name, updatedAt: now });
    return { updated: result.data?.length === 1, profile: result.data?.[0] ?? null };
  }
  const inserted = await postgrest(table, "select=*", "POST", { id: newId(), userId: claims.userId, name, updatedAt: now });
  return { updated: inserted.data?.length === 1, profile: inserted.data?.[0] ?? null };
}

async function mutateAddress(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, addressId: string, method: string) {
  const body = method === "PATCH" ? await request.json().catch(() => null) as Record<string, unknown> | null : null;
  const label = body?.label;
  const line1 = body?.line1;
  const city = body?.city;
  const pincode = body?.pincode;
  if (method === "PATCH" && (typeof label !== "string" || typeof line1 !== "string" || typeof city !== "string" || typeof pincode !== "string")) {
    return errorResponse("VALIDATION_ERROR", "Address fields are required.", 400);
  }
  const patchPayload = body
    ? {
        label: (label as string).trim(),
        line1: (line1 as string).trim(),
        city: (city as string).trim(),
        pincode: (pincode as string).trim(),
        ...(typeof body.landmark === "string" ? { landmark: body.landmark.trim() || null } : {}),
        ...(typeof body.lat === "number" ? { lat: body.lat } : {}),
        ...(typeof body.lng === "number" ? { lng: body.lng } : {}),
      }
    : undefined;
  const result = await postgrest("Address", `id=eq.${encodeURIComponent(addressId)}&userId=eq.${encodeURIComponent(claims.userId)}`, method, patchPayload);
  return { updated: method === "PATCH" ? result.data?.length === 1 : true };
}

async function setDefaultAddress(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, addressId: string) {
  const owned = await postgrest("Address", `select=id&id=eq.${encodeURIComponent(addressId)}&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (!owned.data?.[0]) return errorResponse("NOT_FOUND", "Address not found.", 404);
  try {
    await rpc("bookamigo_set_default_address", { p_user_id: claims.userId, p_address_id: addressId });
  } catch {
    await postgrest("Address", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { isDefault: false });
    await postgrest("Address", `id=eq.${encodeURIComponent(addressId)}&userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { isDefault: true });
  }
  return { updated: true, addressId };
}

async function bookings(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, request: Request) {
  const { page, limit, offset } = pagination(request.url);
  const result = await postgrest(
    "Booking",
    `select=id,status,totalAmount,scheduledAt,durationMins,agentId,serviceId,addressId,notes,createdAt,service:Service(id,name,slug,basePrice),agent:AgentProfile(id,name),address:Address(id,label,line1,city,pincode,lat,lng),payments:Payment(id,status,amount,providerOrderId,createdAt),review:Review(id,rating,comment,createdAt)&customerId=eq.${encodeURIComponent(claims.userId)}&offset=${offset}&limit=${limit}&order=createdAt.desc`,
  );
  const normalized = ((result.data ?? []) as Array<Record<string, unknown>>).map((row) => ({
    ...row,
    payments: Array.isArray(row.payments) ? row.payments : [],
    review: Array.isArray(row.review) ? (row.review[0] ?? null) : (row.review ?? null),
  }));
  return { bookings: normalized, pagination: { page, limit, total: result.count } };
}

async function bookingDetails(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const result = await postgrest(
    "Booking",
    `select=id,status,totalAmount,hourlyRate,scheduledAt,durationMins,agentId,serviceId,addressId,notes,createdAt,updatedAt,service:Service(id,name,slug,description,basePrice),agent:AgentProfile(id,name,bio,experienceYears),address:Address(id,label,line1,landmark,city,pincode,lat,lng)&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const booking = result.data?.[0];
  if (!booking) return errorResponse("NOT_FOUND", "Booking not found.", 404);
  const [eventsRes, paymentRes, reviewRes, locationRes, escrowRes, extraWorkReportRes] = await Promise.all([
    postgrest("BookingStatusEvent", `select=id,status,note,createdAt,actorId&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.asc`),
    postgrest("Payment", `select=id,status,amount,currency,provider,providerOrderId,providerPaymentId,createdAt,updatedAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.desc&limit=5`),
    postgrest("Review", `select=id,bookingId,userId,agentId,rating,comment,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`),
    postgrest("LiveLocation", `select=latitude,longitude,recordedAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`).catch(() => ({ data: [] })),
    postgrest("EscrowSplitLedger", `select=id,status,totalPaidPaise,serviceFeePaise,platformFeePaise,currency,paymentMethod,heldAt,splitAt,refundedAt,adminWalletNote&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`).catch(() => ({ data: [] })),
    postgrest("ExtraWorkReport", `select=id,bookingId,workDescription,extraPaidPaise,status,adminNote,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`).catch(() => ({ data: [] })),
  ]);
  const payments = (paymentRes.data ?? []) as Array<Record<string, unknown>>;
  const selectedPayment = payments.find((p) => p.status === "PAID") ?? payments[0] ?? null;
  const loc = locationRes.data?.[0] ?? null;
  const escrow = escrowRes.data?.[0] ?? null;
  const extraWorkReport = extraWorkReportRes.data?.[0] ?? null;
  return { booking, statusHistory: eventsRes.data ?? [], payment: selectedPayment, review: reviewRes.data?.[0] ?? null, location: loc, escrow, extraWorkReport };
}

async function wallet(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const pageSize = 1000;
  const transactions: Record<string, unknown>[] = [];
  let offset = 0;
  while (true) {
    const page = await postgrest("WalletTransaction", `select=id,amount,type,description,createdAt&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc&offset=${offset}&limit=${pageSize}`);
    transactions.push(...(page.data ?? []));
    if ((page.data ?? []).length < pageSize) break;
    offset += pageSize;
  }
  const balancePaise = transactions.reduce((sum, item) => sum + (String(item.type) === "DEBIT" ? -Number(item.amount ?? 0) : Number(item.amount ?? 0)), 0);
  return { balancePaise, transactions };
}

async function notifications(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const result = await postgrest("Notification", `select=id,title,body,isRead,createdAt&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc&limit=50`);
  return { notifications: result.data ?? [], unreadCount: (result.data ?? []).filter((item: Record<string, unknown>) => item.isRead === false).length };
}

async function markNotificationRead(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, notificationId: string) {
  const result = await postgrest("Notification", `id=eq.${encodeURIComponent(notificationId)}&userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { isRead: true });
  if (!result.data?.length) return errorResponse("NOT_FOUND", "Notification not found.", 404);
  return { updated: true };
}

async function agentJobs(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id;
  const { page, limit, offset } = pagination(request.url);
  if (!agentId) return { jobs: [], pagination: { page, limit, total: 0 } };
  const result = await postgrest("Booking", `select=id,status,totalAmount,scheduledAt,durationMins,agentId,serviceId,service:Service(id,name,basePrice)&agentId=eq.${encodeURIComponent(agentId)}&order=scheduledAt.desc&offset=${offset}&limit=${limit}`);
  return { jobs: result.data ?? [], pagination: { page, limit, total: result.count } };
}

async function agentEarnings(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  const { page, limit, offset } = pagination(request.url);
  const result = await postgrest("Payout", `select=id,amount,status,reference,createdAt,updatedAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&offset=${offset}&limit=${limit}`);
  const all = await postgrest("Payout", `select=amount,status&agentId=eq.${encodeURIComponent(agentId)}&limit=1000`);
  const allRows = (all.data ?? []) as Array<Record<string, unknown>>;
  const totalPaise = allRows.reduce((sum, item) => sum + Number(item.amount ?? 0), 0);
  const paidPaise = allRows.filter((item) => item.status === "PAID").reduce((sum, item) => sum + Number(item.amount ?? 0), 0);
  const pendingPaise = allRows.filter((item) => item.status === "PENDING" || item.status === "PROCESSING").reduce((sum, item) => sum + Number(item.amount ?? 0), 0);
  return {
    totals: { payoutCount: allRows.length, totalAmount: totalPaise, totalPaise, paidPaise, pendingPaise },
    payouts: result.data ?? [],
    pagination: { page, limit, total: result.count },
  };
}

async function agentPayoutDetail(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, payoutId: string) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  const result = await postgrest("Payout", `select=id,amount,status,reference,createdAt,updatedAt&agentId=eq.${encodeURIComponent(agentId)}&id=eq.${encodeURIComponent(payoutId)}&limit=1`);
  if (!result.data?.[0]) return errorResponse("NOT_FOUND", "Payout not found.", 404);
  return { payout: result.data[0] };
}

async function agentAvailability(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  const result = await postgrest("Availability", `select=id,date,startTime,endTime,isBooked,active&agentId=eq.${encodeURIComponent(agentId)}&active=eq.true&order=date.asc,startTime.asc&limit=100`);
  return { availability: result.data ?? [] };
}

async function deleteAgentBreak(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, breakId: string) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id as string | undefined;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  const brRes = await postgrest("AgentBreak", `select=id,dayOfWeek&id=eq.${encodeURIComponent(breakId)}&agentId=eq.${encodeURIComponent(agentId)}&limit=1`);
  const br = brRes.data?.[0] as { id?: string; dayOfWeek?: number } | undefined;
  if (!br) return errorResponse("NOT_FOUND", "Break entry not found.", 404);
  const nowIst = new Date(Date.now() + 330 * 60_000);
  if (Number(br.dayOfWeek) === nowIst.getUTCDay()) {
    return errorResponse("SCHEDULE_LOCKED_24H", "Today's breaks cannot be removed inside the 24-hour advance window. Changes apply from tomorrow onwards.", 409);
  }
  await postgrest("AgentBreak", `id=eq.${encodeURIComponent(breakId)}&agentId=eq.${encodeURIComponent(agentId)}`, "DELETE");
  return { deleted: true };
}

async function copyAgentSchedule(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const profile = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const agentId = profile.data?.[0]?.id;
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const sourceDay = body?.sourceDay;
  const targetDays = body?.targetDays;
  if (!agentId || !Number.isInteger(sourceDay) || !Array.isArray(targetDays) || !targetDays.every((item) => Number.isInteger(item))) return errorResponse("VALIDATION_ERROR", "Source and target days are required.", 400);
  const todayIstDow = new Date(Date.now() + 330 * 60_000).getUTCDay();
  if ((targetDays as number[]).includes(todayIstDow)) {
    return errorResponse("SCHEDULE_LOCKED_24H", "Today's schedule cannot be modified inside the 24-hour advance window. Copy to tomorrow onwards.", 409);
  }
  try {
    return { result: await rpc("bookamigo_copy_schedule", { p_agent_id: agentId, p_source_day: sourceDay, p_target_days: targetDays }) };
  } catch (error) {
    const message = error instanceof Error ? error.message : "";
    if (message.includes("SOURCE_SCHEDULE_NOT_FOUND")) return errorResponse("NOT_FOUND", "Source schedule not found.", 404);
    return errorResponse("SCHEDULE_FAILED", "We couldn't copy the schedule.", 409);
  }
}

async function bookingReview(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const booking = await postgrest("Booking", `select=id,customerId,agentId&id=eq.${encodeURIComponent(bookingId)}&limit=1`);
  const item = booking.data?.[0];
  if (!item || item.customerId !== claims.userId) return errorResponse("FORBIDDEN", "This review is not available for your account.", 403);
  const result = await postgrest("Review", `select=id,bookingId,userId,agentId,rating,comment,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`);
  return { review: result.data?.[0] ?? null };
}

async function submitReview(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const rating = Number(body?.rating);
  const comment = typeof body?.comment === "string" ? body.comment.trim().slice(0, 1000) : "";
  if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
    return errorResponse("VALIDATION_ERROR", "Rating must be a whole number from 1 to 5.", 400);
  }
  try {
    const review = await rpc("bookamigo_submit_review", {
      p_user_id: claims.userId,
      p_booking_id: bookingId,
      p_rating: rating,
      p_comment: comment || null,
    });
    return { review };
  } catch (error) {
    const msg = error instanceof Error ? error.message : "";
    if (msg.includes("BOOKING_NOT_OWNED")) return errorResponse("FORBIDDEN", "Booking not found for this account.", 403);
    if (msg.includes("BOOKING_NOT_COMPLETED")) return errorResponse("CONFLICT", "Reviews can be submitted once service is completed.", 409);
    if (msg.includes("INVALID_RATING")) return errorResponse("VALIDATION_ERROR", "Rating must be between 1 and 5.", 400);
    return errorResponse("REVIEW_FAILED", "Unable to save your review right now.", 409);
  }
}

async function favorites(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const result = await postgrest(
    "Favorite",
    `select=id,agentId,createdAt,agent:AgentProfile(id,name,bio,experienceYears,verificationStatus)&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc`,
  );
  return { favorites: result.data ?? [] };
}

async function toggleFavorite(_request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, agentId: string, favorite: boolean) {
  try {
    const result = await rpc("bookamigo_toggle_favorite", { p_user_id: claims.userId, p_agent_id: agentId, p_favorite: favorite }) as Record<string, unknown>;
    return { saved: favorite, favorite: result?.favorite === true };
  } catch (error) {
    if ((error instanceof Error ? error.message : "").includes("AGENT_NOT_APPROVED")) return errorResponse("NOT_FOUND", "Approved professional not found.", 404);
    return errorResponse("FAVORITE_FAILED", "We couldn't update favourites.", 409);
  }
}

function parseHhmm(value: string) {
  const [hours, minutes] = value.split(":").map(Number);
  return Number.isInteger(hours) && Number.isInteger(minutes) && hours >= 0 && hours < 24 && minutes >= 0 && minutes < 60 ? hours * 60 + minutes : null;
}

async function slots(request: Request) {
  const params = new URL(request.url).searchParams;
  const rawAgentId = params.get("agentId")?.trim() || "";
  const agentId = rawAgentId && rawAgentId !== "ANY" ? rawAgentId : null;
  const serviceId = params.get("serviceId");
  const date = params.get("date");
  const duration = Number(params.get("durationMins") ?? "60");
  const quantity = parsePositiveInt(params.get("quantity"), 1, 1, 20);
  const extraUnits = parsePositiveInt(params.get("extraUnits"), 0, 0, 20);
  const switchCount = parsePositiveInt(params.get("switchCount"), 0, 0, 50);
  const socketCount = parsePositiveInt(params.get("socketCount"), 0, 0, 50);
  const boardCount = parsePositiveInt(params.get("boardCount"), 1, 1, 20);
  const switchVariant = normalizeSwitchVariant(params.get("switchVariant"));
  const excludeBookingId = params.get("excludeBookingId")?.trim() || null;
  if (!serviceId || !date || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !Number.isInteger(duration) || duration < 30 || duration > 480) {
    return errorResponse("VALIDATION_ERROR", "serviceId, date and a valid duration are required.", 400);
  }
  const serviceResult = await postgrest("Service", `select=id,isActive,basePrice&id=eq.${encodeURIComponent(serviceId)}&limit=1`);
  const service = serviceResult.data?.[0] as { id: string; isActive: boolean; basePrice: number } | undefined;
  if (!service || service.isActive !== true) return errorResponse("NOT_FOUND", "Active service not found.", 404);

  const nowMs = Date.now();
  const istOffsetMs = 330 * 60_000;
  const nowIst = new Date(nowMs + istOffsetMs);
  const todayIstDate = nowIst.toISOString().slice(0, 10);
  const isTodayIst = date === todayIstDate;
  const nowIstMins = nowIst.getUTCHours() * 60 + nowIst.getUTCMinutes();
  const leadTimeMins = 60;
  const day = new Date(`${date}T12:00:00+05:30`).getUTCDay();

  let effectiveUnitPrice = service.basePrice;
  const isCustomSwitchboard = serviceId === "svc_el_switchboard" && (switchCount > 0 || socketCount > 0);
  const switchboardSubtotal = isCustomSwitchboard
    ? await resolveSwitchboardSubtotalPaise(switchCount, socketCount, boardCount, switchVariant)
    : 0;
  const quotationPayload = () => buildCustomerQuotation(
    isCustomSwitchboard ? switchboardSubtotal : computeFixedSubtotalPaise(serviceId, effectiveUnitPrice, quantity, extraUnits),
    duration,
  );

  if (date < todayIstDate) {
    return { date, timezone: "Asia/Kolkata", durationMins: duration, leadTimeMins, slots: [], quotation: quotationPayload() };
  }

  type CandidateAgent = {
    agentId: string;
    isClosed: boolean;
    openMin: number;
    closeMin: number;
  };
  const candidates: CandidateAgent[] = [];

  if (agentId) {
    const agentResult = await postgrest(
      "AgentProfile",
      `select=id,status,verificationStatus,weeklyHours:AgentWeeklyHour(dayOfWeek,startTime,endTime,isClosed),services:AgentService(serviceId,price,isActive)&id=eq.${encodeURIComponent(agentId)}&limit=1`,
    );
    const agent = agentResult.data?.[0] as {
      id: string;
      status?: string;
      verificationStatus: string;
      weeklyHours?: Array<Record<string, unknown>>;
      services?: Array<{ serviceId?: string; price?: number; isActive?: boolean }>;
    } | undefined;
    if (!agent || agent.verificationStatus !== "APPROVED") return errorResponse("NOT_FOUND", "Approved professional not found.", 404);
    const offeredServices = Array.isArray(agent.services) ? agent.services : [];
    const matchedService = offeredServices.find((s) => s.serviceId === serviceId && s.isActive === true);
    if (!matchedService) {
      return {
        date,
        timezone: "Asia/Kolkata",
        durationMins: duration,
        leadTimeMins,
        slots: [],
        quotation: quotationPayload(),
        unavailableReason: "SERVICE_INACTIVE",
      };
    }
    if (!isCustomSwitchboard && typeof matchedService.price === "number" && matchedService.price > 0) {
      effectiveUnitPrice = matchedService.price;
    }
    const weeklyRows = Array.isArray(agent.weeklyHours) ? agent.weeklyHours : [];
    const weekly = weeklyRows.find((item) => Number(item.dayOfWeek) === day) ?? null;
    if (weeklyRows.length === 0) {
      candidates.push({ agentId: agent.id, isClosed: false, openMin: 9 * 60, closeMin: 21 * 60 });
    } else if (!weekly || weekly.isClosed === true) {
      candidates.push({ agentId: agent.id, isClosed: true, openMin: 9 * 60, closeMin: 20 * 60 });
    } else {
      const parsedStart = parseHhmm(typeof weekly.startTime === "string" ? weekly.startTime : "09:00") ?? 9 * 60;
      const parsedEnd = parseHhmm(typeof weekly.endTime === "string" ? weekly.endTime : "20:00") ?? 20 * 60;
      candidates.push({
        agentId: agent.id,
        isClosed: parsedEnd <= parsedStart,
        openMin: parsedStart,
        closeMin: parsedEnd,
      });
    }
  } else {
    const agentSvcRes = await postgrest(
      "AgentService",
      `select=agentId,price,isActive,agent:AgentProfile!inner(id,status,verificationStatus,weeklyHours:AgentWeeklyHour(dayOfWeek,startTime,endTime,isClosed),user:User!inner(isDeleted,isSuspended))&serviceId=eq.${encodeURIComponent(serviceId)}&isActive=eq.true`,
    );
    for (const row of (agentSvcRes.data ?? []) as Array<Record<string, unknown>>) {
      const agent = row.agent as Record<string, unknown> | undefined;
      const usr = agent?.user as Record<string, unknown> | undefined;
      if (!agent || agent.verificationStatus !== "APPROVED" || agent.status !== "APPROVED") continue;
      if (usr?.isDeleted === true || usr?.isSuspended === true) continue;
      const weeklyRows = Array.isArray(agent.weeklyHours) ? (agent.weeklyHours as Array<Record<string, unknown>>) : [];
      const weekly = weeklyRows.find((item) => Number(item.dayOfWeek) === day) ?? null;
      if (weeklyRows.length === 0) {
        candidates.push({ agentId: String(agent.id), isClosed: false, openMin: 9 * 60, closeMin: 21 * 60 });
      } else if (!weekly || weekly.isClosed === true) {
        candidates.push({ agentId: String(agent.id), isClosed: true, openMin: 9 * 60, closeMin: 20 * 60 });
      } else {
        const parsedStart = parseHhmm(typeof weekly.startTime === "string" ? weekly.startTime : "09:00") ?? 9 * 60;
        const parsedEnd = parseHhmm(typeof weekly.endTime === "string" ? weekly.endTime : "20:00") ?? 20 * 60;
        candidates.push({
          agentId: String(agent.id),
          isClosed: parsedEnd <= parsedStart,
          openMin: parsedStart,
          closeMin: parsedEnd,
        });
      }
    }
  }

  const dayStartMs = new Date(`${date}T00:00:00+05:30`).getTime();
  const dayEndMs = new Date(`${date}T23:59:59+05:30`).getTime();
  const queryStartIso = new Date(dayStartMs - 8 * 3600_000).toISOString();
  const queryEndIso = new Date(dayEndMs).toISOString();

  const blockedByAgent = new Map<string, Array<{ start: number; end: number; reason: string }>>();
  if (candidates.length > 0) {
    const inList = candidates.map((c) => c.agentId).join(",");
    const [bookingsResult, timeOffResult, breaksResult] = await Promise.all([
      postgrest(
        "Booking",
        `select=id,agentId,scheduledAt,durationMins&agentId=in.(${inList})&status=in.(PENDING_PAYMENT,AWAITING_AGENT,ACCEPTED,CONFIRMED,ASSIGNED,ON_THE_WAY,ARRIVED,IN_PROGRESS)&scheduledAt=gte.${encodeURIComponent(queryStartIso)}&scheduledAt=lte.${encodeURIComponent(queryEndIso)}`,
      ),
      postgrest(
        "AgentTimeOff",
        `select=agentId,startAt,endAt&agentId=in.(${inList})&startAt=lte.${encodeURIComponent(queryEndIso)}&endAt=gte.${encodeURIComponent(queryStartIso)}`,
      ),
      postgrest(
        "AgentBreak",
        `select=agentId,startTime,endTime&agentId=in.(${inList})&dayOfWeek=eq.${day}`,
      ).catch(() => ({ data: [] })),
    ]);

    const pushBlock = (aid: string, start: number, end: number, reason: string) => {
      const list = blockedByAgent.get(aid) ?? [];
      list.push({ start, end, reason });
      blockedByAgent.set(aid, list);
    };

    for (const item of (bookingsResult.data ?? []) as Array<Record<string, unknown>>) {
      if (excludeBookingId && item.id === excludeBookingId) continue;
      const aid = String(item.agentId ?? "");
      const startAt = new Date(String(item.scheduledAt)).getTime();
      if (aid && Number.isFinite(startAt)) {
        pushBlock(aid, startAt, startAt + Number(item.durationMins ?? 60) * 60_000, "BOOKED");
      }
    }
    for (const item of (timeOffResult.data ?? []) as Array<Record<string, unknown>>) {
      const aid = String(item.agentId ?? "");
      if (aid) {
        pushBlock(aid, new Date(String(item.startAt)).getTime(), new Date(String(item.endAt)).getTime(), "HOLIDAY");
      }
    }
    for (const item of (breaksResult.data ?? []) as Array<Record<string, unknown>>) {
      const aid = String(item.agentId ?? "");
      if (aid) {
        pushBlock(
          aid,
          new Date(`${date}T${String(item.startTime)}:00+05:30`).getTime(),
          new Date(`${date}T${String(item.endTime)}:00+05:30`).getTime(),
          "ON_BREAK",
        );
      }
    }
  }

  const workingCandidates = candidates.filter((c) => !c.isClosed && c.closeMin > c.openMin);
  const baseOpenMin = workingCandidates.length > 0
    ? Math.min(9 * 60, ...workingCandidates.map((c) => c.openMin))
    : 9 * 60;
  const baseCloseMin = workingCandidates.length > 0
    ? Math.max(20 * 60, ...workingCandidates.map((c) => c.closeMin))
    : 20 * 60;

  const minLeadStartMin = isTodayIst ? nowIstMins + leadTimeMins : baseOpenMin;
  const gridStartMin = isTodayIst ? Math.max(baseOpenMin, minLeadStartMin) : baseOpenMin;
  const gridEndMin = baseCloseMin;

  const slotsList: Array<{
    startIso: string;
    endIso: string;
    available: boolean;
    availableAgentsCount: number;
    unavailableReason: string | null;
  }> = [];

  for (let startMin = gridStartMin; startMin + duration <= gridEndMin; startMin += 60) {
    const endMin = startMin + duration;
    const slotStartMs = dayStartMs + startMin * 60_000;
    const slotEndMs = dayStartMs + endMin * 60_000;

    let freeCount = 0;
    let sawBooked = false;
    let sawHoliday = false;
    let sawBreak = false;

    for (const cand of candidates) {
      if (cand.isClosed || startMin < cand.openMin || endMin > cand.closeMin) {
        continue;
      }
      const blocks = blockedByAgent.get(cand.agentId) ?? [];
      const hit = blocks.find((b) => slotStartMs < b.end && slotEndMs > b.start);
      if (!hit) {
        freeCount += 1;
      } else if (hit.reason === "BOOKED") {
        sawBooked = true;
      } else if (hit.reason === "HOLIDAY") {
        sawHoliday = true;
      } else if (hit.reason === "ON_BREAK") {
        sawBreak = true;
      }
    }

    const reason = freeCount > 0
      ? null
      : candidates.length === 0
      ? "NO_AGENT_AVAILABLE"
      : sawBooked
      ? "BOOKED"
      : sawHoliday
      ? "HOLIDAY"
      : sawBreak
      ? "ON_BREAK"
      : "NO_AGENT_WORKING";

    slotsList.push({
      startIso: new Date(slotStartMs).toISOString(),
      endIso: new Date(slotEndMs).toISOString(),
      available: freeCount > 0,
      availableAgentsCount: freeCount,
      unavailableReason: reason,
    });
  }

  return {
    date,
    timezone: "Asia/Kolkata",
    durationMins: duration,
    leadTimeMins,
    slots: slotsList,
    quotation: quotationPayload(),
  };
}

function computeCouponDiscountPaise(couponRow: Record<string, unknown>, orderPaise: number): number {
  const minOrder = Number(couponRow.minOrder ?? 0);
  if (orderPaise < minOrder) return 0;
  const rawValue = Number(couponRow.discount ?? couponRow.value ?? 0);
  const isPercent = couponRow.isPercent === true || String(couponRow.type).toUpperCase() === "PERCENT";
  let discount = isPercent ? Math.round((orderPaise * rawValue) / 100) : rawValue * 100;
  if (typeof couponRow.maxDiscount === "number" && couponRow.maxDiscount > 0) discount = Math.min(discount, couponRow.maxDiscount);
  return Math.max(0, Math.min(discount, orderPaise));
}

async function coupon(request: Request, _claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const code = typeof body?.code === "string" ? body.code.trim().toUpperCase() : "";
  const amountPaise = Number(body?.amountPaise ?? "0") || 0;
  if (!code || code.length > 32) return errorResponse("VALIDATION_ERROR", "Coupon code is required.", 400);
  const result = await postgrest("Coupon", `select=id,code,type,value,discount,isPercent,minOrder,maxDiscount,active,isActive,validFrom,validTo,expiresAt&code=eq.${encodeURIComponent(code)}&limit=1`);
  const item = result.data?.[0] as Record<string, unknown> | undefined;
  const isEnabled = item && item.active !== false && item.isActive !== false;
  const expiry = item?.expiresAt ?? item?.validTo;
  const expired = typeof expiry === "string" && new Date(expiry).getTime() < Date.now();
  if (!item || !isEnabled || expired) return errorResponse("NOT_FOUND", "Coupon is invalid or expired.", 404);
  const discountPaise = amountPaise > 0 ? computeCouponDiscountPaise(item, amountPaise) : 0;
  const finalAmountPaise = Math.max(0, amountPaise - discountPaise);
  return { valid: true, code: String(item.code), discountPaise, finalAmountPaise };
}

async function chatMessages(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  return await bookingChatListHandler(claims, bookingId);
}

async function sendChatMessage(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  return await bookingChatSendHandler(request, claims, bookingId);
}

async function createBooking(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const serviceId = body?.serviceId;
  const addressId = body?.addressId;
  const scheduledAt = body?.scheduledAt;
  const durationMins = body?.durationMins ?? 60;
  const rawAgent = typeof body?.agentId === "string" && body.agentId.trim() && body.agentId !== "ANY" ? body.agentId.trim() : null;
  const notes = typeof body?.notes === "string" && body.notes.trim() ? body.notes.trim().slice(0, 500) : null;
  const couponCode = typeof body?.couponCode === "string" && body.couponCode.trim() ? body.couponCode.trim().toUpperCase() : null;
  const quantity = parsePositiveInt(body?.quantity, 1, 1, 20);
  const extraUnits = parsePositiveInt(body?.extraUnits, 0, 0, 20);
  const switchCount = parsePositiveInt(body?.switchCount, 0, 0, 50);
  const socketCount = parsePositiveInt(body?.socketCount, 0, 0, 50);
  const boardCount = parsePositiveInt(body?.boardCount, 1, 1, 20);
  const switchVariant = normalizeSwitchVariant(body?.switchVariant);
  const headerKey = request.headers.get("idempotency-key")?.trim();
  const bodyKey = typeof body?.idempotencyKey === "string" ? body.idempotencyKey.trim() : "";
  const key = headerKey || bodyKey || `bk_${claims.userId.slice(0, 8)}_${newId().slice(0, 16)}`;

  if (typeof serviceId !== "string" || typeof addressId !== "string" || typeof scheduledAt !== "string" || !Number.isInteger(durationMins)) {
    return errorResponse("VALIDATION_ERROR", "Service, address, schedule time, and duration are required.", 400);
  }
  const scheduledAtMs = new Date(scheduledAt).getTime();
  if (!Number.isFinite(scheduledAtMs) || scheduledAtMs < Date.now() + 55 * 60_000) {
    return errorResponse("VALIDATION_ERROR", "Selected booking time must be at least 1 hour from the current time.", 400);
  }
  const requestedPaymentMode = typeof body?.paymentMode === "string" ? body.paymentMode.trim().toUpperCase() : "PREPAID_ONLINE";
  if (requestedPaymentMode === "COD" || requestedPaymentMode === "CASH" || requestedPaymentMode === "CASH_ON_DELIVERY") {
    return errorResponse("VALIDATION_ERROR", "Cash on Delivery is not available. Please complete online payment via Razorpay to confirm your booking.", 400);
  }
  if (rawAgent) {
    const [agentCheckRes, svcCheckRes] = await Promise.all([
      postgrest(
        "AgentProfile",
        `select=id,status,verificationStatus,isOnline,user:User!inner(isDeleted,isSuspended)&id=eq.${encodeURIComponent(rawAgent)}&limit=1`,
      ),
      postgrest(
        "AgentService",
        `select=id,isActive&agentId=eq.${encodeURIComponent(rawAgent)}&serviceId=eq.${encodeURIComponent(serviceId)}&isActive=eq.true&limit=1`,
      ),
    ]);
    const agentRow = agentCheckRes.data?.[0] as { status?: string; verificationStatus?: string; isOnline?: boolean; user?: { isDeleted?: boolean; isSuspended?: boolean } } | undefined;
    if (
      !agentRow ||
      agentRow.status !== "APPROVED" ||
      agentRow.verificationStatus !== "APPROVED" ||
      agentRow.isOnline !== true ||
      agentRow.user?.isDeleted === true ||
      agentRow.user?.isSuspended === true ||
      !(svcCheckRes.data ?? []).length
    ) {
      return errorResponse(
        "AGENT_UNAVAILABLE",
        "The selected professional is currently offline or unavailable for this service. Please choose another professional or use Order Now for automatic assignment.",
        409,
      );
    }
  }
  try {
    let booking = await rpc("bookamigo_create_booking_with_options", {
      p_customer_id: claims.userId,
      p_service_id: serviceId,
      p_agent_id: rawAgent,
      p_address_id: addressId,
      p_scheduled_at: scheduledAt,
      p_duration_mins: durationMins,
      p_notes: notes,
      p_idempotency_key: key,
      p_quantity: quantity,
      p_extra_units: extraUnits,
      p_switch_count: switchCount,
      p_socket_count: socketCount,
      p_board_count: boardCount,
      p_switch_variant: switchVariant,
    }) as Record<string, unknown>;

    if (couponCode && booking?.id && !booking.couponId) {
      const cRes = await postgrest("Coupon", `select=id,code,type,value,discount,isPercent,minOrder,maxDiscount,active,isActive&code=eq.${encodeURIComponent(couponCode)}&limit=1`);
      const couponRow = cRes.data?.[0] as Record<string, unknown> | undefined;
      if (couponRow && couponRow.active !== false && couponRow.isActive !== false) {
        const discount = computeCouponDiscountPaise(couponRow, Number(booking.totalAmount ?? 0));
        if (discount > 0) {
          const discounted = Math.max(100, Number(booking.totalAmount ?? 0) - discount);
          const updated = await postgrest("Booking", `id=eq.${encodeURIComponent(String(booking.id))}`, "PATCH", {
            couponId: String(couponRow.id),
            totalAmount: discounted,
            updatedAt: new Date().toISOString(),
          });
          if (updated.data?.[0]) booking = updated.data[0] as Record<string, unknown>;
        }
      }
    }

    let serviceSubtotalPaise = Number(booking?.totalAmount ?? 0);
    let platformFeePaise = Math.round(serviceSubtotalPaise * CUSTOMER_PLATFORM_FEE_RATE);
    let totalWithFeePaise = serviceSubtotalPaise + platformFeePaise;
    if (booking?.id) {
      const existingEvents = await postgrest("BookingStatusEvent", `select=id&bookingId=eq.${encodeURIComponent(String(booking.id))}&limit=1`);
      if (!existingEvents.data?.length) {
        // Apply Customer Terms §4.2: 15% customer-facing platform fee on service price only.
        // Booking stays in PENDING_PAYMENT — agents are NOT notified until prepaid online payment succeeds.
        serviceSubtotalPaise = Number(booking.totalAmount ?? 0);
        platformFeePaise = Math.round(serviceSubtotalPaise * CUSTOMER_PLATFORM_FEE_RATE);
        totalWithFeePaise = serviceSubtotalPaise + platformFeePaise;
        if (platformFeePaise > 0) {
          const feeUpdated = await postgrest("Booking", `id=eq.${encodeURIComponent(String(booking.id))}`, "PATCH", {
            totalAmount: totalWithFeePaise,
            updatedAt: new Date().toISOString(),
          });
          if (feeUpdated.data?.[0]) booking = feeUpdated.data[0] as Record<string, unknown>;
        }
        // Best-effort update of additive escrow columns if migration 20261231 is applied.
        await postgrest("Booking", `id=eq.${encodeURIComponent(String(booking.id))}`, "PATCH", {
          serviceAmountPaise: serviceSubtotalPaise,
          platformFeePaise,
          escrowStatus: "NOT_PAID",
          paymentMode: "PREPAID_ONLINE",
        }).catch(() => null);
        await logStatusEvent(
          String(booking.id),
          claims.userId,
          "PENDING_PAYMENT",
          "Order placed (Prepaid online payment required — no Cash on Delivery). Complete Razorpay payment to dispatch professionals.",
        );
      }
    }
    return {
      booking,
      dispatch: null,
      paymentRequired: booking?.status === "PENDING_PAYMENT",
      paymentMode: "PREPAID_ONLINE",
      escrow: {
        status: "NOT_PAID",
        totalPaidPaise: totalWithFeePaise,
        serviceFeePaise: serviceSubtotalPaise,
        platformFeePaise,
        currency: "INR",
        paymentMethod: "RAZORPAY_ONLINE",
      },
    };
  } catch (error) {
    const message = error instanceof Error ? error.message : "";
    if (message.includes("BOOKING_SCHEMA_DEPENDENCY_MISSING")) return errorResponse("FEATURE_DEPENDENCY_MISSING", "Transactional booking creation is temporarily unavailable.", 503);
    if (message.includes("BOOKING_IN_PAST")) return errorResponse("VALIDATION_ERROR", "Selected booking time must be in the future.", 400);
    if (message.includes("SLOT_UNAVAILABLE") || message.includes("OUTSIDE_WORKING_HOURS") || message.includes("TIME_OFF_CONFLICT") || message.includes("BREAK_CONFLICT")) return errorResponse("CONFLICT", "The selected time slot is not available.", 409);
    if (message.includes("ADDRESS_NOT_OWNED")) return errorResponse("FORBIDDEN", "Invalid service address.", 403);
    if (message.includes("OUTSIDE_SERVICE_RADIUS")) return errorResponse("CONFLICT", "The selected professional does not cover this service address.", 409);
    if (message.includes("PRICE_PENDING_CONSULTATION")) return errorResponse("VALIDATION_ERROR", "This service requires a consultation quote first. Please book the Consultation service.", 400);
    if (message.includes("AGENT_NOT_APPROVED") || message.includes("SERVICE_NOT_FOUND") || message.includes("CATEGORY_DISABLED") || message.includes("SERVICE_NOT_ELIGIBLE")) return errorResponse("NOT_FOUND", "The selected service or professional is currently unavailable.", 404);
    if (message.includes("IDEMPOTENCY_PAYLOAD_CONFLICT")) return errorResponse("CONFLICT", "This booking request key was already used.", 409);
    return errorResponse("BOOKING_FAILED", "We couldn't create this booking right now.", 409);
  }
}

async function lifecycle(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, action: string, bookingId: string) {
  try {
    if (action === "cancel") {
      const result = await rpc("bookamigo_cancel_booking", { p_actor_id: claims.userId, p_booking_id: bookingId }) as Record<string, unknown> | null;
      await rpc("bookamigo_refund_held_escrow", { p_booking_id: bookingId }).catch(() => null);
      const notifyIds = Array.isArray(result?.notifiedUserIds) ? (result.notifiedUserIds as string[]) : [];
      if (notifyIds.length > 0) {
        await Promise.all([
          ...notifyIds.map((uid) => broadcastRealtime(`agent:${uid}`, "booking.cancelled", { bookingId })),
          sendFcmToUsers(notifyIds, "Booking Cancelled", "A customer cancelled a booking request.", { bookingId, type: "BOOKING_CANCELLED" }),
        ]);
      }
      await sendFcmToUser(claims.userId, "BOOKING", "Booking Cancelled", "Your BookAmigo booking has been cancelled.", { bookingId, type: "booking_cancelled" });
      return { booking: result ?? { id: bookingId, status: "CANCELLED" } };
    }
    const body = await request.json().catch(() => null) as Record<string, unknown> | null;
    if (action === "reschedule") {
      const scheduledAt = typeof body?.scheduledAt === "string" ? body.scheduledAt : "";
      if (!scheduledAt) return errorResponse("VALIDATION_ERROR", "New scheduledAt timestamp is required.", 400);
      const result = await rpc("bookamigo_reschedule_booking", { p_actor_id: claims.userId, p_booking_id: bookingId, p_scheduled_at: scheduledAt });
      return { booking: result };
    }
    const nextStatus = typeof body?.status === "string" ? body.status.trim().toUpperCase() : "";
    const note = typeof body?.note === "string" ? body.note.trim().slice(0, 200) : null;
    if (!nextStatus) return errorResponse("VALIDATION_ERROR", "Next booking status is required.", 400);
    const result = await rpc("bookamigo_agent_transition", { p_agent_user_id: claims.userId, p_booking_id: bookingId, p_next_status: nextStatus, p_note: note }) as {
      id?: string;
      status?: string;
      customerId?: string;
      serviceName?: string;
    } | null;
    const bookingRes = await postgrest("Booking", `select=customerId&id=eq.${encodeURIComponent(bookingId)}&limit=1`);
    const customerId = result?.customerId ?? (bookingRes.data?.[0]?.customerId as string | undefined);
    await customerLifecycleNotify(customerId, bookingId, result?.status ?? nextStatus, result?.serviceName, claims.userId, true);
    if ((result?.status ?? nextStatus) === "COMPLETED") {
      // Split held escrow atomically: 15% platform fee retained in Admin account, 100% service fee credited to Agent payout.
      await rpc("bookamigo_split_completed_booking_escrow", { p_booking_id: bookingId }).catch(() => null);
      await evaluateRewardsForCompletedBooking(bookingId).catch(() => null);
    }
    if (customerId) {
      const titleMap: Record<string, string> = {
        ACCEPTED: "Agent Accepted Your Request",
        ASSIGNED: "Agent Assigned & Visiting",
        ON_THE_WAY: "Agent Is On The Way",
        ARRIVED: "Agent Has Arrived",
        IN_PROGRESS: "Service Started",
        COMPLETED: "Work Completed — Extra Work Check & Rate",
      };
      await sendFcmToUser(customerId, "BOOKING", titleMap[nextStatus] ?? "Booking Update", `Booking status updated to ${nextStatus.replaceAll("_", " ")}.`, { bookingId, status: nextStatus, type: "booking_status" });
    }
    return { job: result, booking: result };
  } catch (error) {
    const msg = error instanceof Error ? error.message : "";
    if (msg.includes("BOOKING_NOT_OWNED") || msg.includes("JOB_NOT_ASSIGNED")) return errorResponse("FORBIDDEN", "You do not have permission for this booking.", 403);
    if (msg.includes("BOOKING_IN_PAST")) return errorResponse("VALIDATION_ERROR", "Scheduled time must be in the future.", 400);
    if (msg.includes("SLOT_UNAVAILABLE")) return errorResponse("CONFLICT", "The requested time slot is unavailable.", 409);
    if (msg.includes("INVALID_TRANSITION")) return errorResponse("CONFLICT", "This status change is not allowed in the current booking state.", 409);
    return errorResponse("LIFECYCLE_FAILED", "Unable to update booking status right now.", 409);
  }
}

async function paymentStatus(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const booking = await postgrest("Booking", `select=id,customerId,status,totalAmount&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (!booking.data?.[0]) return errorResponse("NOT_FOUND", "Booking not found.", 404);
  const paymentRes = await postgrest("Payment", `select=id,status,amount,currency,provider,providerOrderId,providerPaymentId,createdAt,updatedAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.desc&limit=10`);
  const list = (paymentRes.data ?? []) as Array<Record<string, unknown>>;
  const selected = list.find((p) => p.status === "PAID") ?? list[0] ?? null;
  const configured = Boolean(rzpKeyId() && rzpKeySecret());
  return {
    payment: selected,
    retryable: Boolean(configured && (!selected || selected.status !== "PAID")),
    providerConfigured: configured,
  };
}

async function createRazorpayOrderForBooking(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const keyId = rzpKeyId();
  const keySecret = rzpKeySecret();
  if (!keyId || !keySecret) return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);

  const bookingRes = await postgrest("Booking", `select=id,customerId,status,totalAmount&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const booking = bookingRes.data?.[0] as { id: string; customerId: string; status: string; totalAmount: number } | undefined;
  if (!booking) return errorResponse("NOT_FOUND", "Booking not found.", 404);
  if (["CANCELLED", "REJECTED", "DISPUTED"].includes(booking.status)) {
    return errorResponse("CONFLICT", "Payments cannot be initiated for cancelled bookings.", 409);
  }
  const amount = Math.max(100, Number(booking.totalAmount ?? 0));

  const existingRes = await postgrest("Payment", `select=id,status,amount,currency,providerOrderId,providerPaymentId,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.desc&limit=10`);
  const existing = (existingRes.data ?? []) as Array<Record<string, unknown>>;
  const paid = existing.find((p) => p.status === "PAID");
  if (paid) {
    return { alreadyPaid: true, keyId, orderId: String(paid.providerOrderId ?? ""), amount: Number(paid.amount ?? amount), currency: String(paid.currency ?? "INR"), bookingId, payment: paid };
  }
  const pending = existing.find((p) => p.status === "PENDING" && typeof p.providerOrderId === "string" && Number(p.amount) === amount);
  if (pending) {
    return { alreadyPaid: false, keyId, orderId: String(pending.providerOrderId), amount, currency: String(pending.currency ?? "INR"), bookingId, payment: pending };
  }

  const basicAuth = btoa(`${keyId}:${keySecret}`);
  const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
    method: "POST",
    headers: { Authorization: `Basic ${basicAuth}`, "content-type": "application/json" },
    body: JSON.stringify({
      amount,
      currency: "INR",
      receipt: `bk_${bookingId.slice(-18)}_${Date.now().toString(36)}`.slice(0, 40),
      notes: { bookingId, customerId: claims.userId },
    }),
  });
  if (!rzpRes.ok) {
    const detail = await rzpRes.text().catch(() => "");
    console.error("Razorpay order creation failed:", rzpRes.status, detail);
    return errorResponse("PAYMENT_ORDER_FAILED", "Unable to initialize Razorpay checkout right now.", 502);
  }
  const order = await rzpRes.json() as { id?: string; amount?: number; currency?: string };
  if (!order.id) return errorResponse("PAYMENT_ORDER_FAILED", "Invalid order response from Razorpay.", 502);

  const now = new Date().toISOString();
  const inserted = await postgrest("Payment", "select=id,status,amount,currency,providerOrderId,createdAt", "POST", {
    id: newId(),
    bookingId,
    provider: "RAZORPAY",
    method: "RAZORPAY",
    providerOrderId: order.id,
    amount,
    currency: order.currency ?? "INR",
    status: "PENDING",
    updatedAt: now,
  });
  return { alreadyPaid: false, keyId, orderId: order.id, amount, currency: order.currency ?? "INR", bookingId, payment: inserted.data?.[0] ?? null };
}

async function verifyRazorpayPaymentForBooking(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const keySecret = rzpKeySecret();
  if (!keySecret) return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);

  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const orderId = String(body?.razorpay_order_id ?? body?.orderId ?? "").trim();
  const paymentId = String(body?.razorpay_payment_id ?? body?.paymentId ?? "").trim();
  const signature = String(body?.razorpay_signature ?? body?.signature ?? "").trim();
  if (!orderId || !paymentId || !signature) return errorResponse("VALIDATION_ERROR", "Razorpay orderId, paymentId, and signature are required.", 400);

  const bookingRes = await postgrest("Booking", `select=id,customerId,status&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  const booking = bookingRes.data?.[0] as { id: string; customerId: string; status: string } | undefined;
  if (!booking) return errorResponse("NOT_FOUND", "Booking not found.", 404);

  const valid = await verifyHmacSha256Hex(keySecret, `${orderId}|${paymentId}`, signature);
  if (!valid) return errorResponse("INVALID_SIGNATURE", "Payment signature verification failed.", 400);

  const paymentLookup = await postgrest("Payment", `select=id,status,amount,currency,providerOrderId&bookingId=eq.${encodeURIComponent(bookingId)}&providerOrderId=eq.${encodeURIComponent(orderId)}&limit=1`);
  const existing = paymentLookup.data?.[0] as { id: string; status: string } | undefined;
  if (!existing) return errorResponse("NOT_FOUND", "Payment order not found for this booking.", 404);

  const now = new Date().toISOString();
  let updatedPayment = existing;
  if (existing.status !== "PAID") {
    const pRes = await postgrest("Payment", `id=eq.${encodeURIComponent(existing.id)}`, "PATCH", {
      status: "PAID",
      providerPaymentId: paymentId,
      updatedAt: now,
    });
    if (pRes.data?.[0]) updatedPayment = pRes.data[0] as { id: string; status: string };
  }

  // Hold verified online payment inside Admin Escrow Wallet before dispatching to agents.
  let escrow: unknown = null;
  try {
    escrow = await rpc("bookamigo_hold_payment_in_admin_escrow", {
      p_booking_id: bookingId,
      p_payment_id: String(updatedPayment.id),
      p_actor_id: claims.userId,
    });
  } catch {
    escrow = null;
  }

  let nextBookingStatus = booking.status;
  let dispatch: unknown = null;
  if (booking.status === "PENDING_PAYMENT" || booking.status === "PENDING") {
    nextBookingStatus = "AWAITING_AGENT";
    await postgrest("Booking", `id=eq.${encodeURIComponent(bookingId)}`, "PATCH", { status: "AWAITING_AGENT", updatedAt: now });
    await logStatusEvent(bookingId, claims.userId, "AWAITING_AGENT", "Prepaid Razorpay payment verified · Held in Admin escrow wallet · Dispatched to professionals");
    dispatch = await dispatchOffersForBooking(bookingId).catch(() => null);
  } else {
    const note = booking.status === "COMPLETED" ? "Completion payment verified via Razorpay" : "Online payment verified via Razorpay (held in Admin escrow wallet)";
    await logStatusEvent(bookingId, claims.userId, booking.status, note);
  }

  await sendFcmToUser(claims.userId, "BOOKING", "Payment Confirmed · Searching for Pro", "Your payment is safely held in the BookAmigo Admin wallet and your request has been sent to nearby professionals.", { bookingId, type: "payment" });
  return { verified: true, payment: updatedPayment, bookingStatus: nextBookingStatus, escrow, dispatch };
}

async function markRazorpayPaymentFailed(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const orderId = typeof body?.orderId === "string" ? body.orderId.trim() : "";
  const bookingRes = await postgrest("Booking", `select=id&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (!bookingRes.data?.[0]) return errorResponse("NOT_FOUND", "Booking not found.", 404);
  const filter = orderId
    ? `bookingId=eq.${encodeURIComponent(bookingId)}&providerOrderId=eq.${encodeURIComponent(orderId)}&status=eq.PENDING`
    : `bookingId=eq.${encodeURIComponent(bookingId)}&status=eq.PENDING`;
  await postgrest("Payment", filter, "PATCH", { status: "FAILED", updatedAt: new Date().toISOString() });
  return { recorded: true };
}

async function bookingLocation(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  const bookingRes = await postgrest("Booking", `select=id,status,customerId,agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`);
  const booking = bookingRes.data?.[0] as { id: string; status: string; customerId: string; agent?: { userId?: string } } | undefined;
  if (!booking || (booking.customerId !== claims.userId && booking.agent?.userId !== claims.userId)) {
    return errorResponse("FORBIDDEN", "Live location is not available for this account.", 403);
  }
  const active = ["ACCEPTED", "CONFIRMED", "ASSIGNED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"].includes(booking.status);
  const locRes = await postgrest("LiveLocation", `select=latitude,longitude,recordedAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`).catch(() => ({ data: [] }));
  const loc = (locRes.data?.[0] as { latitude: number; longitude: number; recordedAt: string } | undefined) ?? null;
  return { location: loc, lastUpdated: loc?.recordedAt ?? null, available: Boolean(loc), active };
}

async function preferences(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  if (request.method === "GET") {
    const res = await postgrest("NotificationPreference", `select=bookingUpdates,chatMessages,marketing&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
    return { preferences: res.data?.[0] ?? { bookingUpdates: true, chatMessages: true, marketing: false } };
  }
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const bookingUpdates = body?.bookingUpdates !== false;
  const chatMessagesPref = body?.chatMessages !== false;
  const marketing = body?.marketing === true;
  const now = new Date().toISOString();
  const existing = await postgrest("NotificationPreference", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (existing.data?.length) {
    await postgrest("NotificationPreference", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { bookingUpdates, chatMessages: chatMessagesPref, marketing, updatedAt: now });
  } else {
    await postgrest("NotificationPreference", "select=id", "POST", { id: newId(), userId: claims.userId, bookingUpdates, chatMessages: chatMessagesPref, marketing, updatedAt: now });
  }
  return { preferences: { bookingUpdates, chatMessages: chatMessagesPref, marketing } };
}

async function supportTickets(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  if (request.method === "GET") {
    const res = await postgrest("SupportTicket", `select=id,subject,message,status,bookingId,createdAt&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc&limit=50`);
    return { tickets: res.data ?? [] };
  }
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const subject = typeof body?.subject === "string" ? body.subject.trim().slice(0, 120) : "";
  const message = typeof body?.message === "string" ? body.message.trim().slice(0, 2000) : "";
  const bookingId = typeof body?.bookingId === "string" && body.bookingId.trim() ? body.bookingId.trim() : null;
  if (!subject || !message) return errorResponse("VALIDATION_ERROR", "Subject and message are required.", 400);
  const now = new Date().toISOString();
  const res = await postgrest("SupportTicket", "select=id,subject,message,status,bookingId,createdAt", "POST", {
    id: newId(),
    userId: claims.userId,
    bookingId,
    subject,
    message,
    status: "OPEN",
    createdAt: now,
    updatedAt: now,
  });
  return { ticket: res.data?.[0] ?? null };
}

async function payoutMethod(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const profile = await postgrest("AgentProfile", `select=payoutAccount&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
  if (request.method === "GET") return { payoutMethod: profile.data?.[0]?.payoutAccount ? `****${String(profile.data[0].payoutAccount).slice(-4)}` : null };
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (body?.type !== "UPI" || typeof body.upiId !== "string" || !/^[\w.-]+@[\w.-]+$/.test(body.upiId)) return errorResponse("PAYOUT_PROVIDER_UNAVAILABLE", "Only approved UPI payout setup is currently available.", 503);
  const result = await postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { payoutAccount: `UPI:${body.upiId.trim()}` });
  return { updated: result.data?.length === 1, payoutMethod: `****${body.upiId.slice(-4)}` };
}

async function publishLocation(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string) {
  if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  if (typeof body?.latitude !== "number" || typeof body.longitude !== "number" || typeof body.recordedAt !== "string") {
    return errorResponse("VALIDATION_ERROR", "Location coordinates and timestamp are required.", 400);
  }
  try {
    return { location: await rpc("bookamigo_publish_live_location", { p_agent_user_id: claims.userId, p_booking_id: bookingId, p_latitude: body.latitude, p_longitude: body.longitude, p_recorded_at: body.recordedAt }) };
  } catch (error) {
    const message = error instanceof Error ? error.message : "";
    if (message.includes("STALE")) return { accepted: false, reason: "STALE_UPDATE" };
    if (message.includes("NOT_ELIGIBLE")) return errorResponse("CONFLICT", "Location sharing is not active for this booking.", 409);
    return errorResponse("LOCATION_FAILED", "Location update was rejected.", 409);
  }
}

async function deleteAccount(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  try {
    return await rpc("bookamigo_delete_account", { p_user_id: claims.userId });
  } catch (error) {
    const message = error instanceof Error ? error.message : "";
    if (message.includes("ACTIVE_BOOKINGS")) return errorResponse("CONFLICT", "Complete or resolve active bookings before deleting your account.", 409);
    return errorResponse("DELETE_FAILED", "We couldn't delete your account right now.", 409);
  }
}

async function registerDeviceToken(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) {
  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const token = typeof body?.token === "string" ? body.token.trim() : "";
  const platform = typeof body?.platform === "string" ? body.platform.trim() : "";
  if (token.length < 10 || !platform) return errorResponse("VALIDATION_ERROR", "Valid device token and platform are required.", 400);
  const now = new Date().toISOString();
  const existing = await postgrest("DeviceToken", `select=id&token=eq.${encodeURIComponent(token)}&limit=1`);
  if (existing.data?.length) {
    await postgrest("DeviceToken", `token=eq.${encodeURIComponent(token)}`, "PATCH", { userId: claims.userId, platform, updatedAt: now });
  } else {
    await postgrest("DeviceToken", "select=id", "POST", { id: newId(), userId: claims.userId, token, platform, updatedAt: now });
  }
  return { registered: true };
}

async function agentOfferAction(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, bookingId: string, accept: boolean) {
  if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  const body = await request.json().catch(() => ({})) as Record<string, unknown>;
  try {
    return { result: await handleAgentOfferActionAndNotify(claims, bookingId, accept, typeof body.reason === "string" ? body.reason : null) };
  } catch (error) {
    const message = error instanceof Error ? error.message : "";
    if (message.includes("AGENT_NOT_APPROVED")) return errorResponse("FORBIDDEN", "Your professional profile must be approved first.", 403);
    if (message.includes("SLOT_UNAVAILABLE")) return errorResponse("CONFLICT", "You already have another confirmed booking at this time.", 409);
    if (message.includes("OFFER_EXPIRED")) return errorResponse("CONFLICT", "This professional offer has expired.", 409);
    if (message.includes("JOB_NOT_AVAILABLE")) return errorResponse("CONFLICT", "This job is no longer available.", 409);
    return errorResponse("JOB_UPDATE_FAILED", "The job response was not completed.", 409);
  }
}

async function verifyHmacSha256Hex(secret: string, payload: string, signatureHex: string): Promise<boolean> {
  if (!secret || !payload || !signatureHex) return false;
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(payload)));
  const expected = Array.from(sig).map((b) => b.toString(16).padStart(2, "0")).join("");
  const norm = signatureHex.trim().toLowerCase();
  if (expected.length !== norm.length) return false;
  let diff = 0;
  for (let i = 0; i < expected.length; i++) diff |= expected.charCodeAt(i) ^ norm.charCodeAt(i);
  return diff === 0;
}

async function razorpayWebhook(request: Request) {
  const signature = request.headers.get("x-razorpay-signature");
  if (!signature) return errorResponse("UNAUTHORIZED", "Missing Razorpay webhook signature.", 401);
  const rawBody = await request.text();
  if (!rawBody) return errorResponse("VALIDATION_ERROR", "Empty webhook payload.", 400);
  const secret = Deno.env.get("RAZORPAY_WEBHOOK_SECRET");
  if (!secret) return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay webhook secret is not configured.", 503);
  if (!(await verifyHmacSha256Hex(secret, rawBody, signature))) return errorResponse("UNAUTHORIZED", "Invalid Razorpay webhook signature.", 401);
  const event = JSON.parse(rawBody) as {
    event?: string;
    payload?: { payment?: { entity?: { id?: string; order_id?: string } } };
  };
  const paymentEntity = event.payload?.payment?.entity;
  const orderId = paymentEntity?.order_id;
  const paymentId = paymentEntity?.id;
  if (!orderId || !paymentId) return { ignored: true };
  const found = await postgrest("Payment", `select=id,bookingId,additionalWorkId,status&providerOrderId=eq.${encodeURIComponent(orderId)}&limit=1`);
  const existing = found.data?.[0] as { id: string; bookingId: string; additionalWorkId?: string | null; status: string } | undefined;
  if (!existing) return { ignored: true };
  if (existing.status === "PAID" && event.event === "payment.captured") return { idempotent: true, paymentId: existing.id };
  const now = new Date().toISOString();
  if (event.event === "payment.captured") {
    await postgrest("Payment", `id=eq.${encodeURIComponent(existing.id)}`, "PATCH", { status: "PAID", providerPaymentId: paymentId, updatedAt: now });
    if (existing.additionalWorkId) {
      await postgrest("AdditionalWorkItem", `id=eq.${encodeURIComponent(existing.additionalWorkId)}`, "PATCH", {
        paymentStatus: "PAID",
        paymentId,
        updatedAt: now,
      });
    } else {
      await rpc("bookamigo_hold_payment_in_admin_escrow", {
        p_booking_id: existing.bookingId,
        p_payment_id: existing.id,
        p_actor_id: null,
      }).catch(() => null);
      const promoted = await postgrest("Booking", `id=eq.${encodeURIComponent(existing.bookingId)}&status=eq.PENDING_PAYMENT`, "PATCH", { status: "AWAITING_AGENT", updatedAt: now });
      if (promoted.data?.length) {
        await logStatusEvent(existing.bookingId, null, "AWAITING_AGENT", "Prepaid Razorpay payment captured (webhook) · Held in Admin escrow wallet · Dispatched to professionals");
        await dispatchOffersForBooking(existing.bookingId).catch(() => null);
      }
    }
    const bookingRes = await postgrest("Booking", `select=customerId&id=eq.${encodeURIComponent(existing.bookingId)}&limit=1`);
    const customerId = bookingRes.data?.[0]?.customerId;
    if (typeof customerId === "string" && customerId) {
      await sendFcmToUser(customerId, "BOOKING", "Payment Confirmed", "Your booking payment succeeded on BookAmigo.", { bookingId: existing.bookingId, type: "payment" });
    }
  } else if (event.event === "payment.failed") {
    await postgrest("Payment", `id=eq.${encodeURIComponent(existing.id)}`, "PATCH", { status: "FAILED", providerPaymentId: paymentId, updatedAt: now });
    if (existing.additionalWorkId) {
      await postgrest("AdditionalWorkItem", `id=eq.${encodeURIComponent(existing.additionalWorkId)}`, "PATCH", { paymentStatus: "FAILED", updatedAt: now });
    }
  } else if (event.event === "refund.processed") {
    await postgrest("Payment", `id=eq.${encodeURIComponent(existing.id)}`, "PATCH", { status: "REFUNDED", updatedAt: now });
  }
  return { processed: true, event: event.event ?? "unknown" };
}

export async function handleRequest(request: Request) {
  try {
    const path = routePath(request.url, "marketplace");
    console.info(JSON.stringify({ event: "marketplace_request", method: request.method, path, buildId: MARKETPLACE_BUILD_ID }));
    if (path === "health" && request.method === "GET") return json(withMeta({ ok: true, data: { service: "bookamigo-marketplace-edge" } }));
    if (path === "webhooks/razorpay" && request.method === "POST") { const data = await razorpayWebhook(request); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "categories" && request.method === "GET") return json(withMeta({ ok: true, data: await categories() }));
    if (path === "services" && request.method === "GET") return json(withMeta({ ok: true, data: await services(request) }));
    if (path === "providers" && request.method === "GET") return json(withMeta({ ok: true, data: await providers(request) }));
    if (path === "slots" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = await slots(request); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "customer/coupons/validate" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = await coupon(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const messagesMatch = path.match(/^customer\/bookings\/([^/]+)\/messages$/);
    if (messagesMatch && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER" && claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Booking access is required.", 403); const data = request.method === "GET" ? await chatMessages(claims, messagesMatch[1]) : await sendChatMessage(request, claims, messagesMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    const reviewMatch = path.match(/^customer\/bookings\/([^/]+)\/review$/);
    if (reviewMatch && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = request.method === "GET" ? await bookingReview(claims, reviewMatch[1]) : await submitReview(request, claims, reviewMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    if (path === "customer/favorites" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); return json(withMeta({ ok: true, data: await favorites(claims) })); }
    const favoriteMatch = path.match(/^customer\/favorites\/([^/]+)$/);
    if (favoriteMatch && (request.method === "POST" || request.method === "DELETE")) { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = await toggleFavorite(request, claims, favoriteMatch[1], request.method === "POST"); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }

    // Agent Onboarding routes (preserved from v10)
    if (path === "agent/onboarding/status" && request.method === "GET") {
      const claims = await verifyAgentOnboardingJwt(request);
      const onboarding = await computeAgentOnboarding(claims.userId);
      if (!onboarding) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
      return json(withMeta({ ok: true, data: onboarding }));
    }
    if (path === "agent/legal/documents" && request.method === "GET") {
      const claims = await verifyAgentOnboardingJwt(request);
      return json(withMeta({ ok: true, data: await agentLegalDocuments(claims) }));
    }
    if (path === "agent/legal/acceptance" && request.method === "POST") {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = await acceptAgentLegal(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/profile/photo-upload-url" && request.method === "POST") {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = await createProfilePhotoUploadUrl(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/profile/verification-doc-upload-url" && request.method === "POST") {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = await createVerificationDocUploadUrl(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/profile/bio-audio-upload-url" && request.method === "POST") {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = await createBioAudioUploadUrl(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/profile" && (request.method === "GET" || request.method === "PATCH")) {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = request.method === "GET" ? await getAgentOnboardingProfile(claims) : await patchAgentOnboardingProfile(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/services" && (request.method === "GET" || request.method === "PUT")) {
      const claims = await verifyAgentOnboardingJwt(request);
      const data = request.method === "GET" ? await getAgentServicesConfig(claims) : await putAgentServicesConfig(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }

    if (path === "customer/profile" && (request.method === "GET" || request.method === "PATCH")) {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "This profile is not available for your role.", 403);
      const data = request.method === "GET" ? await profile(request, claims) : await updateProfile(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "customer/places/search" && request.method === "GET") {
      await verifyBookAmigoJwt(request);
      const q = new URL(request.url).searchParams.get("q") ?? "";
      return json(withMeta({ ok: true, data: await searchCustomerPlaces(q) }));
    }
    if (path === "customer/places/reverse" && request.method === "GET") {
      await verifyBookAmigoJwt(request);
      const sp = new URL(request.url).searchParams;
      const lat = Number(sp.get("lat"));
      const lng = Number(sp.get("lng"));
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
        return errorResponse("VALIDATION_ERROR", "Valid latitude and longitude are required.", 400);
      }
      return json(withMeta({ ok: true, data: await reverseCustomerPlace(lat, lng) }));
    }
    if (path === "customer/addresses" && (request.method === "GET" || request.method === "POST")) {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = request.method === "GET" ? await addresses(request, claims) : await createAddress(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200);
    }
    if (path === "customer/bucket" && (request.method === "GET" || request.method === "POST" || request.method === "DELETE")) {
      const hasAuthHeader = Boolean(request.headers.get("authorization")?.trim());
      const claims = hasAuthHeader ? await verifyBookAmigoJwt(request).catch(() => null) : null;
      if (hasAuthHeader && !claims) return errorResponse("UNAUTHORIZED", "Authentication is required.", 401);
      const data = request.method === "GET"
        ? await bucketGetHandler(request, claims)
        : request.method === "POST"
          ? await bucketAddOrUpdateHandler(request, claims)
          : await bucketDeleteItemHandler(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200);
    }
    if (path === "customer/bucket/checkout" && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await bucketCheckoutCreateHandler(request, claims, rzpKeyId, rzpKeySecret, logStatusEvent);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201);
    }
    if (path === "customer/bucket/checkout/verify" && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await bucketCheckoutVerifyHandler(
        request,
        claims,
        verifyHmacSha256Hex,
        rzpKeySecret,
        logStatusEvent,
        dispatchOffersForBooking,
        sendFcmToUser,
      );
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    const bucketItemMatch = path.match(/^customer\/bucket\/([^/]+)$/);
    if (bucketItemMatch && (request.method === "PATCH" || request.method === "DELETE")) {
      const hasAuthHeader = Boolean(request.headers.get("authorization")?.trim());
      const claims = hasAuthHeader ? await verifyBookAmigoJwt(request).catch(() => null) : null;
      if (hasAuthHeader && !claims) return errorResponse("UNAUTHORIZED", "Authentication is required.", 401);
      const data = request.method === "PATCH"
        ? await bucketPatchItemHandler(request, claims, bucketItemMatch[1])
        : await bucketDeleteItemHandler(request, claims, bucketItemMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "customer/bookings" && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = request.method === "GET" ? await bookings(claims, request) : await createBooking(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    if (path === "customer/wallet" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); return json(withMeta({ ok: true, data: await wallet(claims) })); }
    const paymentMatch = path.match(/^customer\/bookings\/([^/]+)\/payment$/);
    if (paymentMatch && (request.method === "GET" || request.method === "POST")) {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = request.method === "GET" ? await paymentStatus(claims, paymentMatch[1]) : await createRazorpayOrderForBooking(claims, paymentMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200);
    }
    const paymentVerifyMatch = path.match(/^customer\/bookings\/([^/]+)\/payment\/verify$/);
    if (paymentVerifyMatch && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = await verifyRazorpayPaymentForBooking(request, claims, paymentVerifyMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    const paymentFailMatch = path.match(/^customer\/bookings\/([^/]+)\/payment\/fail$/);
    if (paymentFailMatch && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = await markRazorpayPaymentFailed(request, claims, paymentFailMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    const locationMatch = path.match(/^customer\/bookings\/([^/]+)\/location$/);
    if (locationMatch && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await bookingLocation(claims, locationMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "notifications/preferences" && (request.method === "GET" || request.method === "PATCH")) { const claims = await verifyBookAmigoJwt(request); const data = await notificationPreferencesExtendedHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if ((path === "support/tickets" || path === "agent/payment-support") && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); const data = await paymentSupportHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    if (path === "agent/payment-support/evidence-upload-url" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createSupportEvidenceUploadUrlHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/settings" && (request.method === "GET" || request.method === "PATCH")) { const claims = await verifyBookAmigoJwt(request); const data = await agentProfileSettingsHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const publishLocationMatch = path.match(/^agent\/bookings\/([^/]+)\/location$/);
    if (publishLocationMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await publishLocation(request, claims, publishLocationMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/payout-method" && (request.method === "GET" || request.method === "PUT")) { const claims = await verifyBookAmigoJwt(request); const data = await agentPayoutMethodEnhancedHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const offerAcceptMatch = path.match(/^agent\/jobs\/([^/]+)\/(accept|reject)$/);
    if (offerAcceptMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await agentOfferAction(request, claims, offerAcceptMatch[1], offerAcceptMatch[2] === "accept"); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "account/delete" && request.method === "DELETE") { const claims = await verifyBookAmigoJwt(request); const data = await deleteAccount(claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "device-tokens" && (request.method === "POST" || request.method === "DELETE")) { const claims = await verifyBookAmigoJwt(request); const data = await deviceTokensHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "realtime/config" && request.method === "GET") { await verifyBookAmigoJwt(request); return json(withMeta({ ok: true, data: realtimeConfigHandler() })); }
    if (path === "realtime/auth" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await realtimeAuthHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "customer/choose-best-agents" && request.method === "GET") {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      return json(withMeta({ ok: true, data: await chooseBestAgentsHandler(request, claims, signStorageObject) }));
    }
    if (path === "agent/work-type" && request.method === "GET") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await getAgentWorkTypeStateHandler(claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/work-type/change-requests" && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await requestAgentWorkTypeChangeHandler(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201);
    }
    const cancelWorkTypeMatch = path.match(/^agent\/work-type\/change-requests\/([^/]+)\/cancel$/);
    if (cancelWorkTypeMatch && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await cancelAgentWorkTypeRequestHandler(claims, cancelWorkTypeMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/reviews" && request.method === "GET") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await getAgentReviewsSummaryHandler(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    const agentBookingReviewMatch = path.match(/^agent\/bookings\/([^/]+)\/review$/);
    if (agentBookingReviewMatch && request.method === "GET") {
      const claims = await verifyBookAmigoJwt(request);
      const data = await getAgentBookingReviewHandler(claims, agentBookingReviewMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "agent/dashboard" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentDashboardHandler(claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/online-status" && request.method === "PUT") { const claims = await verifyBookAmigoJwt(request); const data = await updateAgentOnlineStatusHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/requests" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentRequestsListHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "notifications" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await notificationsCenterListHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "notifications/read-all" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await markAllNotificationsReadHandler(claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/jobs" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); return json(withMeta({ ok: true, data: await agentJobs(request, claims) })); }
    const agentJobDetailMatch = path.match(/^agent\/jobs\/([^/]+)$/);
    if (agentJobDetailMatch && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentJobDetailHandler(claims, agentJobDetailMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/earnings" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentEarningsOverviewHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/rewards" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentRewardsHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/additional-work" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentAdditionalWorkListHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/additional-work" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createAgentAdditionalWorkProposalHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201); }
    if (path === "agent/additional-work/evidence-upload-url" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createEvidenceUploadUrlHandler(request, claims, signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const agentQuoteAwMatch = path.match(/^agent\/additional-work\/([^/]+)\/quote$/);
    if (agentQuoteAwMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await agentQuoteAdditionalWorkHandler(request, claims, agentQuoteAwMatch[1], signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const extraWorkReportMatch = path.match(/^customer\/bookings\/([^/]+)\/extra-work-report$/);
    if (extraWorkReportMatch && request.method === "POST") {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = await reportExtraWorkDone(request, claims, extraWorkReportMatch[1]);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201);
    }
    const custBookingAwMatch = path.match(/^customer\/bookings\/([^/]+)\/additional-work$/);
    if (custBookingAwMatch && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); const data = await customerBookingAdditionalWorkHandler(request, claims, custBookingAwMatch[1], signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    const custDecideAwMatch = path.match(/^customer\/additional-work\/([^/]+)\/decision$/);
    if (custDecideAwMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await customerDecideAdditionalWorkHandler(request, claims, custDecideAwMatch[1], signStorageObject); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const custPayAwMatch = path.match(/^customer\/additional-work\/([^/]+)\/payment$/);
    if (custPayAwMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createAdditionalWorkRazorpayOrderHandler(claims, custPayAwMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201); }
    const custVerifyAwMatch = path.match(/^customer\/additional-work\/([^/]+)\/payment\/verify$/);
    if (custVerifyAwMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await verifyAdditionalWorkRazorpayPaymentHandler(request, claims, custVerifyAwMatch[1], verifyHmacSha256Hex); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const payoutMatch = path.match(/^agent\/earnings\/([^/]+)$/);
    if (payoutMatch && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); const data = await agentPayoutDetail(claims, payoutMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/availability" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); const data = await agentAvailability(claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/schedule" && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); const data = await agentScheduleHandler(claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/schedule/weekly" && request.method === "PUT") { const claims = await verifyBookAmigoJwt(request); const data = await updateAgentWeeklyScheduleHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/schedule/breaks" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createAgentBreakValidatedHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201); }
    if (path === "agent/schedule/copy" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); const data = await copyAgentSchedule(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const breakMatch = path.match(/^agent\/schedule\/breaks\/([^/]+)$/);
    if (breakMatch && request.method === "DELETE") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); const data = await deleteAgentBreak(claims, breakMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    if (path === "agent/schedule/time-off" && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await createAgentTimeOffHandler(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data }), 201); }
    const timeOffMatch = path.match(/^agent\/schedule\/time-off\/([^/]+)$/);
    if (timeOffMatch && request.method === "DELETE") { const claims = await verifyBookAmigoJwt(request); const data = await deleteAgentTimeOffHandler(claims, timeOffMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const notificationReadMatch = path.match(/^notifications\/([^/]+)\/read$/);
    if (notificationReadMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); const data = await markNotificationRead(claims, notificationReadMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const bookingDetailMatch = path.match(/^customer\/bookings\/([^/]+)$/);
    if (bookingDetailMatch && request.method === "GET") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = await bookingDetails(claims, bookingDetailMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const cancelMatch = path.match(/^customer\/bookings\/([^/]+)\/cancel$/);
    const rescheduleMatch = path.match(/^customer\/bookings\/([^/]+)\/reschedule$/);
    const transitionMatch = path.match(/^agent\/jobs\/([^/]+)\/status$/);
    if ((cancelMatch || rescheduleMatch || transitionMatch) && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); if (transitionMatch && claims.role !== "AGENT") return errorResponse("FORBIDDEN", "Professional access is required.", 403); if (!transitionMatch && claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const action = transitionMatch ? "transition" : cancelMatch ? "cancel" : "reschedule"; const data = await lifecycle(request, claims, action, (cancelMatch ?? rescheduleMatch ?? transitionMatch)![1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const defaultMatch = path.match(/^customer\/addresses\/([^/]+)\/default$/);
    if (defaultMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = await setDefaultAddress(claims, defaultMatch[1]); return data instanceof Response ? data : json(withMeta({ ok: true, data })); }
    const addressMatch = path.match(/^customer\/addresses\/([^/]+)$/);
    if (addressMatch && (request.method === "PATCH" || request.method === "DELETE")) {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = await mutateAddress(request, claims, addressMatch[1], request.method);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (["health", "categories", "services", "providers", "customer/profile", "agent/profile", "customer/addresses"].includes(path) || addressMatch) return errorResponse("METHOD_NOT_ALLOWED", "Method not allowed.", 405);
    return errorResponse("NOT_FOUND", "Marketplace route not found.", 404);
  } catch (error) {
    console.error("Marketplace error:", error);
    const message = error instanceof Error ? error.message : "";
    if (message === "FORBIDDEN_ROLE") return errorResponse("FORBIDDEN", "Professional access is required.", 403);
    const code = message === "UNAUTHORIZED" || message === "SUSPENDED" ? "UNAUTHORIZED" : "INTERNAL_ERROR";
    return errorResponse(code, code === "UNAUTHORIZED" ? "Authentication is required." : "Marketplace service is temporarily unavailable.", code === "UNAUTHORIZED" ? 401 : 500);
  }
}
if (import.meta.main) Deno.serve(handleRequest);
