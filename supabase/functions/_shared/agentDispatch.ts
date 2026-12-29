import { importPKCS8, SignJWT } from "https://esm.sh/jose@6.2.4";
import {
  formatPrivacySafeCustomerLabel,
  normalizeWorkType,
  workTypeDisplayLabel,
} from "./fourFeatures.ts";
import { errorResponse, pagination } from "./http.ts";
import type { BookAmigoClaims } from "./security.ts";

const env = (name: string) => {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing ${name}`);
  return value;
};

async function postgrest(
  table: string,
  query: string,
  method = "GET",
  body?: unknown,
  prefer = "count=exact,return=representation",
) {
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/${table}?${query}`, {
    method,
    headers: {
      apikey: key,
      Authorization: `Bearer ${key}`,
      Prefer: prefer,
      "content-type": "application/json",
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok) {
    const detail = (await response.text().catch(() => "")).slice(0, 300);
    throw new Error(`PostgREST ${response.status}: ${detail}`);
  }
  const text = await response.text();
  return {
    data: text ? JSON.parse(text) : [],
    count: Number(response.headers.get("content-range")?.split("/")[1] ?? 0),
  };
}

async function rpc(name: string, body: Record<string, unknown>) {
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/rpc/${name}`, {
    method: "POST",
    headers: {
      apikey: key,
      Authorization: `Bearer ${key}`,
      "content-type": "application/json",
    },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    const detail = (await response.text()).slice(0, 500);
    throw new Error(`RPC_${response.status}:${detail}`);
  }
  return response.status === 204 ? null : await response.json();
}

export async function broadcastRealtime(
  topic: string,
  event: string,
  payload: Record<string, unknown>,
) {
  try {
    const key = env("SUPABASE_SERVICE_ROLE_KEY");
    await fetch(`${env("SUPABASE_URL")}/realtime/v1/api/broadcast`, {
      method: "POST",
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        messages: [{ topic, event, payload }],
      }),
    });
  } catch {
    // Best-effort realtime wakeup; DB transaction remains authoritative.
  }
}

async function getFcmAccessToken(): Promise<{ projectId: string; accessToken: string } | null> {
  const projectId = Deno.env.get("FIREBASE_PROJECT_ID");
  const clientEmail = Deno.env.get("FIREBASE_ADMIN_CLIENT_EMAIL");
  const rawKey = Deno.env.get("FIREBASE_ADMIN_PRIVATE_KEY");
  if (!projectId || !clientEmail || !rawKey) return null;

  const pem = rawKey.replace(/\\n/g, "\n");
  const key = await importPKCS8(pem, "RS256");
  const now = Math.floor(Date.now() / 1000);
  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(clientEmail)
    .setSubject(clientEmail)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!tokenRes.ok) return null;
  const payload = (await tokenRes.json()) as { access_token?: string };
  if (!payload.access_token) return null;
  return { projectId, accessToken: payload.access_token };
}

export async function sendFcmToUsers(
  userIds: string[],
  title: string,
  body: string,
  data: Record<string, string>,
) {
  const uniqueIds = Array.from(new Set(userIds.filter(Boolean)));
  if (uniqueIds.length === 0) return;
  try {
    const auth = await getFcmAccessToken();
    if (!auth) return;
    const inClause = uniqueIds.map((id) => encodeURIComponent(id)).join(",");
    const tokenRes = await postgrest(
      "DeviceToken",
      `select=token,userId&userId=in.(${inClause})&limit=50`,
    );
    const tokens = ((tokenRes.data ?? []) as Array<{ token?: string }>)
      .map((r) => r.token)
      .filter((t): t is string => Boolean(t));
    await Promise.all(
      tokens.map(async (deviceToken) => {
        try {
          const res = await fetch(`https://fcm.googleapis.com/v1/projects/${auth.projectId}/messages:send`, {
            method: "POST",
            headers: {
              Authorization: `Bearer ${auth.accessToken}`,
              "content-type": "application/json",
            },
            body: JSON.stringify({
              message: {
                token: deviceToken,
                notification: { title, body },
                data,
                android: {
                  priority: "HIGH",
                  notification: {
                    channel_id: "bookamigo_jobs",
                    sound: "default",
                  },
                },
                apns: {
                  payload: {
                    aps: { sound: "default" },
                  },
                },
              },
            }),
          });
          if (res.status === 404 || res.status === 410) {
            await postgrest("DeviceToken", `token=eq.${encodeURIComponent(deviceToken)}`, "DELETE", undefined, "return=minimal").catch(() => null);
          } else if (!res.ok) {
            const errText = await res.text().catch(() => "");
            if (errText.includes("UNREGISTERED") || errText.includes("NotRegistered")) {
              await postgrest("DeviceToken", `token=eq.${encodeURIComponent(deviceToken)}`, "DELETE", undefined, "return=minimal").catch(() => null);
            }
          }
        } catch {
          // Ignore individual token push errors.
        }
      }),
    );
  } catch {
    // Notification push failures never roll back authoritative DB state.
  }
}

function getIstDayBounds(now = new Date()) {
  const istOffsetMs = 330 * 60 * 1000;
  const istNow = new Date(now.getTime() + istOffsetMs);
  const y = istNow.getUTCFullYear();
  const m = String(istNow.getUTCMonth() + 1).padStart(2, "0");
  const d = String(istNow.getUTCDate()).padStart(2, "0");
  const startUtc = new Date(`${y}-${m}-${d}T00:00:00+05:30`);
  const endUtc = new Date(startUtc.getTime() + 24 * 60 * 60 * 1000);
  return {
    startMs: startUtc.getTime(),
    endMs: endUtc.getTime(),
    dateLabel: `${y}-${m}-${d}`,
  };
}

function displayCustomerFirstName(fullName: string | null | undefined): string {
  const clean = (fullName ?? "").trim();
  if (!clean) return "BookAmigo Customer";
  return clean.split(/\s+/)[0] || "BookAmigo Customer";
}

function isValidCoordPair(lat: unknown, lng: unknown): boolean {
  if (typeof lat !== "number" || typeof lng !== "number") return false;
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return false;
  if (lat < -90 || lat > 90 || lng < -180 || lng > 180) return false;
  if (lat === 0 && lng === 0) return false;
  return true;
}

function resolveBookingAddress(b: Record<string, unknown>): Record<string, unknown> | null {
  const joined = (b.address as Record<string, unknown> | null) ?? null;
  const hasSnapshot = typeof b.serviceAddressLine1 === "string" || typeof b.serviceAddressCity === "string";
  if (!hasSnapshot) return joined;
  return {
    label: (b.serviceAddressLabel as string | null) ?? (joined?.label as string | null) ?? null,
    line1: (b.serviceAddressLine1 as string | null) ?? (joined?.line1 as string | null) ?? null,
    landmark: (b.serviceAddressLandmark as string | null) ?? (joined?.landmark as string | null) ?? null,
    city: (b.serviceAddressCity as string | null) ?? (joined?.city as string | null) ?? null,
    pincode: (b.serviceAddressPincode as string | null) ?? (joined?.pincode as string | null) ?? null,
    lat: typeof b.serviceAddressLat === "number" ? b.serviceAddressLat : joined?.lat ?? null,
    lng: typeof b.serviceAddressLng === "number" ? b.serviceAddressLng : joined?.lng ?? null,
  };
}

function formatMaskedArea(address: Record<string, unknown> | null | undefined, includeStreet: boolean): string {
  if (!address) return "Service area shared upon confirmation";
  const city = typeof address.city === "string" ? address.city.trim() : "";
  const pincode = typeof address.pincode === "string" ? address.pincode.trim() : "";
  const line1 = typeof address.line1 === "string" ? address.line1.trim() : "";
  if (includeStreet && line1) {
    return [line1, city, pincode].filter(Boolean).join(", ");
  }
  const maskedPin = pincode.length >= 3 ? `${pincode.slice(0, 3)}***` : pincode;
  return [city, maskedPin].filter(Boolean).join(" · ") || "Approximate area confirmed";
}

function mapJobRequestCard(
  row: {
    booking: Record<string, unknown>;
    offer?: Record<string, unknown> | null;
  },
  includeExactAddress: boolean,
) {
  const b = row.booking;
  const offer = row.offer ?? null;
  const svc = (b.service as Record<string, unknown> | null) ?? null;
  const cat = (svc?.category as Record<string, unknown> | null) ?? null;
  const cust = (b.customer as Record<string, unknown> | null) ?? null;
  const addr = resolveBookingAddress(b);
  const bookingId = String(b.id ?? offer?.bookingId ?? "");
  const totalAmount = Number(b.totalAmount ?? 0);
  const estPaise = Number(offer?.estimatedEarningPaise ?? totalAmount);

  return {
    bookingId,
    offerId: offer?.id ? String(offer.id) : null,
    reference: `BA-${bookingId.slice(-6).toUpperCase()}`,
    categoryName: String(cat?.name ?? "Home Services"),
    serviceName: String(svc?.name ?? "BookAmigo Service"),
    customerDisplayName: displayCustomerFirstName(cust?.name as string | null),
    areaSummary: formatMaskedArea(addr, includeExactAddress),
    distanceKm: typeof offer?.distanceKm === "number" ? offer.distanceKm : null,
    scheduledAt: String(b.scheduledAt ?? ""),
    durationMins: Number(b.durationMins ?? 60),
    totalAmountPaise: totalAmount,
    estimatedEarningPaise: estPaise > 0 ? estPaise : totalAmount,
    status: String(b.status ?? "AWAITING_AGENT"),
    offerStatus: offer?.status ? String(offer.status) : null,
    expiresAt: (offer?.expiresAt as string | null) ?? null,
    notes: includeExactAddress && typeof b.notes === "string" ? b.notes : null,
  };
}

export async function agentDashboardHandler(
  claims: BookAmigoClaims,
  signStorageObject: (method: "upload/sign" | "sign", bucket: string, path: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }

  const [userRes, profRes] = await Promise.all([
    postgrest("User", `select=id,name,isDeleted,isSuspended&id=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest(
      "AgentProfile",
      `select=id,userId,name,status,verificationStatus,profilePhotoPath,isOnline,availabilityUpdatedAt,coverageRadius,hourlyRateInr,workType,workTypeUpdatedAt&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    ),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof || user.isDeleted === true) {
    return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  }
  if (user.isSuspended === true) {
    return errorResponse("FORBIDDEN", "Your professional account is currently suspended.", 403);
  }

  const agentId = String(prof.id);
  const now = new Date();
  const { startMs, endMs, dateLabel } = getIstDayBounds(now);

  // Sweep any queued customer bookings into this online agent's offers before counting
  if (Boolean(prof.isOnline)) {
    await rpc("bookamigo_dispatch_queued_bookings_for_agent", { p_agent_id: agentId }).catch(() => null);
  }

  // Expire elapsed pending offers cleanly before counting
  await postgrest(
    "BookingOffer",
    `agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&expiresAt=lte.${encodeURIComponent(now.toISOString())}`,
    "PATCH",
    { status: "EXPIRED", updatedAt: now.toISOString() },
    "return=minimal",
  ).catch(() => null);

  const [svcRes, offersRes, bookingsRes, payoutsRes, notifRes, wtReqRes, revRes] = await Promise.all([
    postgrest("AgentService", `select=id&agentId=eq.${encodeURIComponent(agentId)}&isActive=eq.true`),
    postgrest(
      "BookingOffer",
      `select=id,bookingId,status,distanceKm,estimatedEarningPaise,expiresAt,createdAt,booking:Booking!inner(id,status,totalAmount,scheduledAt,durationMins,notes,serviceAddressLabel,serviceAddressLine1,serviceAddressCity,serviceAddressPincode,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,pincode))&agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&booking.status=eq.AWAITING_AGENT&order=createdAt.desc&limit=10`,
    ),
    postgrest(
      "Booking",
      `select=id,status,totalAmount,scheduledAt,durationMins,notes,updatedAt,serviceAddressLabel,serviceAddressLine1,serviceAddressLandmark,serviceAddressCity,serviceAddressPincode,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,line1,pincode)&agentId=eq.${encodeURIComponent(agentId)}&order=scheduledAt.asc&limit=100`,
    ),
    postgrest("Payout", `select=id,amount,status,createdAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=200`),
    postgrest("Notification", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&isRead=eq.false`),
    postgrest(
      "WorkTypeChangeRequest",
      `select=id,referenceCode,currentWorkType,requestedWorkType,status,reason,rejectionReason,createdAt,decidedAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=5`,
    ).catch(() => ({ data: [] as Array<Record<string, unknown>>, count: 0 })),
    postgrest(
      "Review",
      `select=id,rating&agentId=eq.${encodeURIComponent(agentId)}&limit=500`,
    ).catch(() => ({ data: [] as Array<Record<string, unknown>>, count: 0 })),
  ]);

  let profilePhotoUrl: string | null = null;
  if (typeof prof.profilePhotoPath === "string" && prof.profilePhotoPath.trim()) {
    try {
      const signed = await signStorageObject("sign", "profile-photos", prof.profilePhotoPath.trim(), 600);
      profilePhotoUrl = signed.signedUrl;
    } catch {
      profilePhotoUrl = null;
    }
  }

  const pendingOffers = ((offersRes.data ?? []) as Array<Record<string, unknown>>).filter((row) => {
    const exp = typeof row.expiresAt === "string" ? new Date(row.expiresAt).getTime() : null;
    return exp === null || exp > now.getTime();
  });

  const allBookings = (bookingsRes.data ?? []) as Array<Record<string, unknown>>;
  const acceptedList = allBookings.filter((b) => ["ACCEPTED", "CONFIRMED", "ASSIGNED"].includes(String(b.status)));
  const activeList = allBookings.filter((b) => ["ON_THE_WAY", "ARRIVED", "IN_PROGRESS"].includes(String(b.status)));
  const completedList = allBookings.filter((b) => String(b.status) === "COMPLETED");

  const todayBookingIds = new Set<string>();
  for (const b of [...acceptedList, ...activeList, ...completedList]) {
    const t = new Date(String(b.scheduledAt ?? "")).getTime();
    if (!Number.isNaN(t) && t >= startMs && t < endMs) {
      todayBookingIds.add(String(b.id));
    }
  }
  for (const o of pendingOffers) {
    const b = o.booking as Record<string, unknown> | undefined;
    const t = new Date(String(b?.scheduledAt ?? "")).getTime();
    if (!Number.isNaN(t) && t >= startMs && t < endMs) {
      todayBookingIds.add(String(o.bookingId));
    }
  }

  const payouts = (payoutsRes.data ?? []) as Array<Record<string, unknown>>;
  const totalPaidPaise = payouts
    .filter((p) => String(p.status) === "PAID")
    .reduce((sum, p) => sum + Number(p.amount ?? 0), 0);
  const pendingPayoutRowsPaise = payouts
    .filter((p) => ["PENDING", "PROCESSING"].includes(String(p.status)))
    .reduce((sum, p) => sum + Number(p.amount ?? 0), 0);
  const paidTodayPaise = payouts
    .filter((p) => {
      if (String(p.status) !== "PAID") return false;
      const t = new Date(String(p.createdAt ?? "")).getTime();
      return !Number.isNaN(t) && t >= startMs && t < endMs;
    })
    .reduce((sum, p) => sum + Number(p.amount ?? 0), 0);

  const completedTodayBookingsPaise = completedList
    .filter((b) => {
      const updatedMs = new Date(String(b.updatedAt ?? b.scheduledAt ?? "")).getTime();
      return !Number.isNaN(updatedMs) && updatedMs >= startMs && updatedMs < endMs;
    })
    .reduce((sum, b) => sum + Number(b.totalAmount ?? 0), 0);
  const completedAllBookingsPaise = completedList.reduce(
    (sum, b) => sum + Number(b.totalAmount ?? 0),
    0,
  );
  const todayPaise = paidTodayPaise > 0 ? paidTodayPaise : completedTodayBookingsPaise;
  const pendingPayoutPaise = Math.max(
    pendingPayoutRowsPaise,
    Math.max(0, completedAllBookingsPaise - totalPaidPaise),
  );

  const latestRequests = pendingOffers.slice(0, 5).map((offer) =>
    mapJobRequestCard({ booking: (offer.booking as Record<string, unknown>) ?? {}, offer }, false),
  );

  const primaryActiveRaw = activeList[0] ?? acceptedList[0] ?? null;
  const activeJob = primaryActiveRaw ? mapJobRequestCard({ booking: primaryActiveRaw }, true) : null;

  const activeWorkType = normalizeWorkType(prof.workType) ?? "SERVICE_TO_SERVICE";
  const wtRows = (wtReqRes.data ?? []) as Array<Record<string, unknown>>;
  const pendingWtRow = wtRows.find((r) => String(r.status ?? "") === "PENDING") ?? null;
  const latestWtDecisionRow = wtRows.find((r) => ["APPROVED", "REJECTED"].includes(String(r.status ?? ""))) ?? null;
  const revRows = (revRes.data ?? []) as Array<Record<string, unknown>>;
  const totalReviews = revRows.length;
  const ratingSum = revRows.reduce((acc, r) => acc + Number(r.rating ?? 0), 0);
  const averageRating = totalReviews > 0 ? Number((ratingSum / totalReviews).toFixed(1)) : null;

  const rawName = String(prof.name ?? user.name ?? "Partner").trim();
  const firstName = rawName.split(/\s+/)[0] || "Partner";

  return {
    agent: {
      id: agentId,
      userId: claims.userId,
      fullName: rawName,
      firstName,
      profilePhotoUrl,
      verificationStatus: String(prof.verificationStatus ?? "PENDING"),
      accountStatus: String(prof.status ?? "PENDING"),
      isOnline: Boolean(prof.isOnline),
      availabilityUpdatedAt: (prof.availabilityUpdatedAt as string | null) ?? null,
      coverageRadiusKm: typeof prof.coverageRadius === "number" ? prof.coverageRadius : 10,
      hourlyRateInr: typeof prof.hourlyRateInr === "number" ? prof.hourlyRateInr : null,
      activeServicesCount: svcRes.count ?? (svcRes.data?.length ?? 0),
      workType: activeWorkType,
      workTypeLabel: workTypeDisplayLabel(activeWorkType),
    },
    workType: {
      activeWorkType,
      activeWorkTypeLabel: workTypeDisplayLabel(activeWorkType),
      workTypeUpdatedAt: (prof.workTypeUpdatedAt as string | null) ?? null,
      pendingRequest: pendingWtRow
        ? {
            id: String(pendingWtRow.id),
            referenceCode: String(pendingWtRow.referenceCode ?? `WT-${String(pendingWtRow.id).slice(-6).toUpperCase()}`),
            currentWorkType: String(pendingWtRow.currentWorkType),
            currentWorkTypeLabel: workTypeDisplayLabel(String(pendingWtRow.currentWorkType)),
            requestedWorkType: String(pendingWtRow.requestedWorkType),
            requestedWorkTypeLabel: workTypeDisplayLabel(String(pendingWtRow.requestedWorkType)),
            status: String(pendingWtRow.status),
            reason: typeof pendingWtRow.reason === "string" ? pendingWtRow.reason : null,
            rejectionReason: typeof pendingWtRow.rejectionReason === "string" ? pendingWtRow.rejectionReason : null,
            createdAt: String(pendingWtRow.createdAt),
            decidedAt: (pendingWtRow.decidedAt as string | null) ?? null,
          }
        : null,
      latestDecision: latestWtDecisionRow
        ? {
            id: String(latestWtDecisionRow.id),
            referenceCode: String(latestWtDecisionRow.referenceCode ?? `WT-${String(latestWtDecisionRow.id).slice(-6).toUpperCase()}`),
            currentWorkType: String(latestWtDecisionRow.currentWorkType),
            currentWorkTypeLabel: workTypeDisplayLabel(String(latestWtDecisionRow.currentWorkType)),
            requestedWorkType: String(latestWtDecisionRow.requestedWorkType),
            requestedWorkTypeLabel: workTypeDisplayLabel(String(latestWtDecisionRow.requestedWorkType)),
            status: String(latestWtDecisionRow.status),
            reason: typeof latestWtDecisionRow.reason === "string" ? latestWtDecisionRow.reason : null,
            rejectionReason: typeof latestWtDecisionRow.rejectionReason === "string" ? latestWtDecisionRow.rejectionReason : null,
            createdAt: String(latestWtDecisionRow.createdAt),
            decidedAt: (latestWtDecisionRow.decidedAt as string | null) ?? null,
          }
        : null,
    },
    reviewsSummary: {
      averageRating,
      totalReviews,
    },
    earnings: {
      todayPaise,
      totalPaidPaise,
      pendingPayoutPaise,
      currency: "INR",
      dateLabel,
      note: "Your manager is reviewing your work and payment will be distributed to your bank account within your payout tenure.",
    },
    counts: {
      todaysBookings: todayBookingIds.size,
      newRequests: pendingOffers.length,
      acceptedJobs: acceptedList.length,
      activeJobs: activeList.length,
      completedJobs: completedList.length,
      unreadNotifications: notifRes.count ?? (notifRes.data?.length ?? 0),
    },
    latestRequests,
    activeJob,
    realtimeChannel: `agent:${claims.userId}`,
  };
}

export async function updateAgentOnlineStatusHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  if (!body || typeof body.isOnline !== "boolean") {
    return errorResponse("VALIDATION_ERROR", "isOnline boolean status is required.", 400);
  }

  const [userRes, profRes] = await Promise.all([
    postgrest("User", `select=id,isDeleted,isSuspended&id=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest("AgentProfile", `select=id,status,verificationStatus,isOnline&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof || user.isDeleted === true) {
    return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  }
  if (user.isSuspended === true || prof.status === "SUSPENDED" || prof.verificationStatus === "REJECTED") {
    return errorResponse("FORBIDDEN", "Your professional account is not permitted to go online.", 403);
  }
  if (body.isOnline && (prof.status !== "APPROVED" || prof.verificationStatus !== "APPROVED")) {
    return errorResponse("FORBIDDEN", "Your account must be verified and approved before going Online.", 403);
  }

  const agentId = String(prof.id);
  if (body.isOnline) {
    const svcRes = await postgrest("AgentService", `select=id&agentId=eq.${encodeURIComponent(agentId)}&isActive=eq.true&limit=1`);
    if (!svcRes.data?.length) {
      return errorResponse("CONFLICT", "Configure at least one active service before going Online.", 409);
    }
  }

  const nowIso = new Date().toISOString();
  await postgrest("AgentProfile", `id=eq.${encodeURIComponent(agentId)}`, "PATCH", {
    isOnline: body.isOnline,
    availabilityUpdatedAt: nowIso,
    updatedAt: nowIso,
  });

  let dispatchedCount = 0;
  if (body.isOnline) {
    const sweep = (await rpc("bookamigo_dispatch_queued_bookings_for_agent", {
      p_agent_id: agentId,
    }).catch(() => null)) as { dispatchedCount?: number } | null;
    dispatchedCount = Number(sweep?.dispatchedCount ?? 0);
  }

  await postgrest("AuditLog", "select=id", "POST", {
    id: crypto.randomUUID(),
    actorId: claims.userId,
    action: body.isOnline ? "AGENT_WENT_ONLINE" : "AGENT_WENT_OFFLINE",
    entity: "AgentProfile",
    targetType: "AgentProfile",
    targetId: agentId,
  }).catch(() => null);

  return {
    isOnline: body.isOnline,
    availabilityUpdatedAt: nowIso,
    dispatchedCount,
  };
}

export async function agentRequestsListHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id,status,verificationStatus,isOnline&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!prof) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);

  const agentId = String(prof.id);
  const params = new URL(request.url).searchParams;
  const tab = (params.get("tab") ?? "NEW").trim().toUpperCase();
  const { page, limit, offset } = pagination(request.url);
  const now = new Date();

  if (tab === "NEW") {
    if (Boolean(prof.isOnline)) {
      await rpc("bookamigo_dispatch_queued_bookings_for_agent", { p_agent_id: agentId }).catch(() => null);
    } else {
      await rpc("bookamigo_escalate_expired_queue_bookings").catch(() => null);
    }
  }

  await postgrest(
    "BookingOffer",
    `agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&expiresAt=lte.${encodeURIComponent(now.toISOString())}`,
    "PATCH",
    { status: "EXPIRED", updatedAt: now.toISOString() },
    "return=minimal",
  ).catch(() => null);

  if (tab === "NEW" || tab === "DECLINED") {
    const statusFilter = tab === "NEW"
      ? "status=eq.PENDING&booking.status=eq.AWAITING_AGENT"
      : "status=in.(DECLINED,EXPIRED,SUPERSEDED,CANCELLED)";
    const res = await postgrest(
      "BookingOffer",
      `select=id,bookingId,status,distanceKm,estimatedEarningPaise,expiresAt,createdAt,booking:Booking!inner(id,status,totalAmount,scheduledAt,durationMins,notes,serviceAddressLabel,serviceAddressLine1,serviceAddressCity,serviceAddressPincode,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,pincode))&agentId=eq.${encodeURIComponent(agentId)}&${statusFilter}&order=createdAt.desc&offset=${offset}&limit=${limit}`,
    );
    const rows = ((res.data ?? []) as Array<Record<string, unknown>>).filter((row) => {
      if (tab !== "NEW") return true;
      const exp = typeof row.expiresAt === "string" ? new Date(row.expiresAt).getTime() : null;
      return exp === null || exp > now.getTime();
    });
    const items = rows.map((row) =>
      mapJobRequestCard({ booking: (row.booking as Record<string, unknown>) ?? {}, offer: row }, false),
    );
    return { tab, requests: items, pagination: { page, limit, total: res.count ?? items.length } };
  }

  const bookingStatuses =
    tab === "ACCEPTED"
      ? "in.(ACCEPTED,CONFIRMED,ASSIGNED)"
      : tab === "ACTIVE"
      ? "in.(ON_THE_WAY,ARRIVED,IN_PROGRESS)"
      : tab === "COMPLETED"
      ? "eq.COMPLETED"
      : "in.(ACCEPTED,CONFIRMED,ASSIGNED,ON_THE_WAY,ARRIVED,IN_PROGRESS,COMPLETED)";

  const res = await postgrest(
    "Booking",
    `select=id,status,totalAmount,scheduledAt,durationMins,notes,updatedAt,serviceAddressLabel,serviceAddressLine1,serviceAddressLandmark,serviceAddressCity,serviceAddressPincode,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,line1,pincode)&agentId=eq.${encodeURIComponent(agentId)}&status=${bookingStatuses}&order=scheduledAt.asc&offset=${offset}&limit=${limit}`,
  );
  const rows = (res.data ?? []) as Array<Record<string, unknown>>;
  const reviewMap = new Map<string, number>();
  if (tab === "COMPLETED" && rows.length > 0) {
    const ids = rows.map((r) => String(r.id)).join(",");
    const revListRes = await postgrest(
      "Review",
      `select=bookingId,rating&bookingId=in.(${ids})`,
    ).catch(() => ({ data: [] as Array<Record<string, unknown>> }));
    for (const r of (revListRes.data ?? []) as Array<Record<string, unknown>>) {
      reviewMap.set(String(r.bookingId), Number(r.rating ?? 0));
    }
  }
  const items = rows.map((b) => {
    const card = mapJobRequestCard({ booking: b }, true);
    const revRating = reviewMap.get(String(b.id));
    return {
      ...card,
      hasCustomerReview: revRating !== undefined,
      customerReviewRating: revRating ?? null,
    };
  });
  return { tab, requests: items, pagination: { page, limit, total: res.count ?? items.length } };
}

export async function dispatchOffersForBooking(bookingId: string) {
  const dispatchResult = (await rpc("bookamigo_dispatch_booking_offers", {
    p_booking_id: bookingId,
  })) as {
    dispatched?: boolean;
    offerCount?: number;
    serviceName?: string;
    offeredAgents?: Array<{ agentId: string; userId: string; offerId: string }>;
  } | null;

  const offered = dispatchResult?.offeredAgents ?? [];
  if (offered.length > 0) {
    const userIds = offered.map((o) => o.userId);
    const serviceName = dispatchResult?.serviceName ?? "Home Service";
    await Promise.all([
      ...offered.map((o) =>
        broadcastRealtime(`agent:${o.userId}`, "booking.offer_created", {
          bookingId,
          offerId: o.offerId,
          agentId: o.agentId,
        })
      ),
      sendFcmToUsers(
        userIds,
        `New Job Request: ${serviceName}`,
        "A customer requested a service in your area. Tap to view & accept.",
        { bookingId, offerId: offered[0].offerId, type: "JOB_OFFER", openScreen: "AGENT_JOB_REQUESTS" },
      ),
    ]);
  }
  return dispatchResult;
}

export async function handleAgentOfferActionAndNotify(
  claims: BookAmigoClaims,
  bookingId: string,
  accept: boolean,
  reason: string | null,
) {
  const result = (await rpc("bookamigo_agent_offer_action", {
    p_agent_user_id: claims.userId,
    p_booking_id: bookingId,
    p_accept: accept,
    p_reason: reason,
  })) as {
    id?: string;
    status?: string;
    agentId?: string;
    customerId?: string;
    supersededUserIds?: string[];
    serviceName?: string;
  };

  const tasks: Promise<unknown>[] = [
    broadcastRealtime(`agent:${claims.userId}`, "booking.status_changed", {
      bookingId,
      status: result.status,
    }),
  ];
  if (result.customerId) {
    tasks.push(
      broadcastRealtime(`booking:${bookingId}`, "booking.status_changed", {
        bookingId,
        status: result.status,
      }),
      broadcastRealtime(`customer:${result.customerId}`, "booking.status_changed", {
        bookingId,
        status: result.status,
      }),
    );
    if (accept) {
      tasks.push(
        sendFcmToUsers(
          [result.customerId],
          "Booking Accepted",
          `Your ${result.serviceName ?? "service"} booking has been accepted by a professional.`,
          { bookingId, type: "BOOKING_ACCEPTED" },
        ),
      );
    }
  }
  if (Array.isArray(result.supersededUserIds)) {
    for (const uid of result.supersededUserIds) {
      tasks.push(
        broadcastRealtime(`agent:${uid}`, "booking.offer_superseded", {
          bookingId,
        }),
      );
    }
  }
  if (!accept) {
    tasks.push(dispatchOffersForBooking(bookingId).catch(() => null));
  }
  await Promise.all(tasks);
  return result;
}

export async function deviceTokensHandler(request: Request, claims: BookAmigoClaims) {
  if (request.method === "POST") {
    const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
    const token = typeof body?.token === "string" ? body.token.trim() : "";
    const platform = typeof body?.platform === "string" ? body.platform.trim().toUpperCase() : "ANDROID";
    if (token.length < 10 || token.length > 512 || !["ANDROID", "IOS", "WEB"].includes(platform)) {
      return errorResponse("VALIDATION_ERROR", "Valid device token and platform are required.", 400);
    }
    const existing = await postgrest("DeviceToken", `select=id&token=eq.${encodeURIComponent(token)}&limit=1`);
    const nowIso = new Date().toISOString();
    if (existing.data?.[0]?.id) {
      await postgrest("DeviceToken", `id=eq.${encodeURIComponent(String(existing.data[0].id))}`, "PATCH", {
        userId: claims.userId,
        platform,
        updatedAt: nowIso,
      });
    } else {
      await postgrest("DeviceToken", "select=id", "POST", {
        id: crypto.randomUUID(),
        userId: claims.userId,
        token,
        platform,
        createdAt: nowIso,
        updatedAt: nowIso,
      });
    }
    return { registered: true, platform };
  }

  await postgrest("DeviceToken", `userId=eq.${encodeURIComponent(claims.userId)}`, "DELETE", undefined, "return=minimal");
  return { removed: true };
}

export function realtimeConfigHandler() {
  return {
    url: env("SUPABASE_URL"),
    anonKey: env("SUPABASE_ANON_KEY"),
    realtimeToken: env("SUPABASE_ANON_KEY"),
  };
}

export async function realtimeAuthHandler(request: Request, claims: BookAmigoClaims) {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  if (typeof body?.bookingId === "string" && body.bookingId.trim()) {
    const bookingId = body.bookingId.trim();
    const res = await postgrest(
      "Booking",
      `select=id,customerId,agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
    );
    const booking = res.data?.[0] as { customerId?: string; agent?: { userId?: string } | null } | undefined;
    if (!booking || (booking.customerId !== claims.userId && booking.agent?.userId !== claims.userId)) {
      return errorResponse("FORBIDDEN", "Not a participant of this booking.", 403);
    }
    return { channel: `booking:${bookingId}`, authorized: true };
  }
  if (claims.role === "CUSTOMER") {
    return { channel: `customer:${claims.userId}`, authorized: true };
  }
  return { channel: `agent:${claims.userId}`, authorized: true };
}

function nextLifecycleTransition(status: string): string | null {
  switch (status.toUpperCase()) {
    case "ACCEPTED":
    case "ASSIGNED":
    case "CONFIRMED":
      return "ON_THE_WAY";
    case "ON_THE_WAY":
      return "ARRIVED";
    case "ARRIVED":
      return "IN_PROGRESS";
    case "IN_PROGRESS":
      return "COMPLETED";
    default:
      return null;
  }
}

export async function agentJobDetailHandler(claims: BookAmigoClaims, bookingId: string) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const [userRes, profRes] = await Promise.all([
    postgrest("User", `select=id,isDeleted,isSuspended&id=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest(
      "AgentProfile",
      `select=id,status,verificationStatus&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    ),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof || user.isDeleted === true) {
    return errorResponse("NOT_FOUND", "Professional profile not found.", 404);
  }
  if (user.isSuspended === true || prof.status === "SUSPENDED") {
    return errorResponse("FORBIDDEN", "Your professional account is currently suspended.", 403);
  }

  const agentId = String(prof.id);
  const now = new Date();
  await postgrest(
    "BookingOffer",
    `bookingId=eq.${encodeURIComponent(bookingId)}&agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&expiresAt=lte.${encodeURIComponent(now.toISOString())}`,
    "PATCH",
    { status: "EXPIRED", updatedAt: now.toISOString() },
    "return=minimal",
  ).catch(() => null);

  const [bookingRes, offerRes, eventsRes, paymentRes, reviewRes] = await Promise.all([
    postgrest(
      "Booking",
      `select=id,agentId,customerId,status,totalAmount,hourlyRate,scheduledAt,durationMins,notes,createdAt,updatedAt,serviceAddressLabel,serviceAddressLine1,serviceAddressLandmark,serviceAddressCity,serviceAddressPincode,serviceAddressLat,serviceAddressLng,service:Service(id,name,description,basePrice,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(label,line1,landmark,city,pincode,lat,lng)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
    ),
    postgrest(
      "BookingOffer",
      `select=id,bookingId,agentId,status,distanceKm,estimatedEarningPaise,expiresAt,respondedAt,declineReason,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&agentId=eq.${encodeURIComponent(agentId)}&limit=1`,
    ),
    postgrest(
      "BookingStatusEvent",
      `select=id,status,note,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.asc&limit=50`,
    ),
    postgrest(
      "Payment",
      `select=status,method,amount,currency,updatedAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.desc&limit=1`,
    ),
    postgrest(
      "Review",
      `select=id,rating,comment,createdAt,updatedAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`,
    ).catch(() => ({ data: [] as Array<Record<string, unknown>> })),
  ]);

  const b = bookingRes.data?.[0] as Record<string, unknown> | undefined;
  const offer = offerRes.data?.[0] as Record<string, unknown> | undefined;
  if (!b) {
    return errorResponse("NOT_FOUND", "Booking not found.", 404);
  }

  const assignedToMe = b.agentId === agentId;
  if (!assignedToMe && !offer) {
    return errorResponse("FORBIDDEN", "You are not authorized to access this booking.", 403);
  }

  const svc = (b.service as Record<string, unknown> | null) ?? null;
  const cat = (svc?.category as Record<string, unknown> | null) ?? null;
  const cust = (b.customer as Record<string, unknown> | null) ?? null;
  const addr = resolveBookingAddress(b);
  const pay = paymentRes.data?.[0] as Record<string, unknown> | undefined;

  const status = String(b.status ?? "AWAITING_AGENT");
  const offerStatus = offer?.status ? String(offer.status) : null;
  const expiresAt = (offer?.expiresAt as string | null) ?? null;
  const offerExpired =
    offerStatus === "EXPIRED" ||
    (offerStatus === "PENDING" && expiresAt !== null && new Date(expiresAt).getTime() <= now.getTime());

  const includeExactAddress = assignedToMe && [
    "ACCEPTED",
    "CONFIRMED",
    "ASSIGNED",
    "ON_THE_WAY",
    "ARRIVED",
    "IN_PROGRESS",
    "COMPLETED",
  ].includes(status);

  const isApproved = prof.status === "APPROVED" && prof.verificationStatus === "APPROVED";
  const isOfferPending = (offerStatus === "PENDING" && !offerExpired) || (assignedToMe && status === "AWAITING_AGENT");
  const canAccept = Boolean(isApproved && status === "AWAITING_AGENT" && isOfferPending && (!b.agentId || b.agentId === agentId));
  const canDecline = Boolean(isApproved && status === "AWAITING_AGENT" && isOfferPending);

  const nextTransition = assignedToMe ? nextLifecycleTransition(status) : null;
  const canStartLifecycle = Boolean(assignedToMe && nextTransition !== null);

  let unavailableReason: string | null = null;
  if (!isApproved) {
    unavailableReason = "Your Agent account verification is pending approval.";
  } else if (status === "CANCELLED") {
    unavailableReason = "This booking was cancelled by the customer.";
  } else if (b.agentId && !assignedToMe) {
    unavailableReason = "This booking has already been accepted by another BookAmigo professional.";
  } else if (offerExpired || offerStatus === "EXPIRED") {
    unavailableReason = "This booking request has expired.";
  } else if (offerStatus === "DECLINED") {
    unavailableReason = "You declined this booking request.";
  } else if (offerStatus === "SUPERSEDED") {
    unavailableReason = "This request was assigned to another professional.";
  }

  const timeline = ((eventsRes.data ?? []) as Array<Record<string, unknown>>).map((ev) => ({
    id: String(ev.id),
    status: String(ev.status),
    note: typeof ev.note === "string" ? ev.note : null,
    createdAt: String(ev.createdAt),
  }));

  const totalAmount = Number(b.totalAmount ?? 0);
  const serviceRatePaise = Number(b.hourlyRate ?? svc?.basePrice ?? totalAmount);
  const estPaise = Number(offer?.estimatedEarningPaise ?? totalAmount);

  const revRow = reviewRes.data?.[0] as Record<string, unknown> | undefined;
  const customerReview =
    assignedToMe && revRow
      ? {
          id: String(revRow.id),
          bookingId: String(b.id),
          referenceCode: `BA-${String(b.id).slice(-6).toUpperCase()}`,
          serviceName: String(svc?.name ?? "BookAmigo Service"),
          customerDisplayName: formatPrivacySafeCustomerLabel(cust?.name),
          rating: Number(revRow.rating ?? 0),
          comment: typeof revRow.comment === "string" && revRow.comment.trim() ? revRow.comment.trim() : null,
          createdAt: String(revRow.createdAt ?? ""),
          updatedAt: String(revRow.updatedAt ?? revRow.createdAt ?? ""),
        }
      : null;

  return {
    job: {
      bookingId: String(b.id),
      offerId: offer?.id ? String(offer.id) : null,
      reference: `BA-${String(b.id).slice(-6).toUpperCase()}`,
      categoryName: String(cat?.name ?? "Home Services"),
      categoryDescription: typeof cat?.description === "string" ? cat.description : null,
      serviceName: String(svc?.name ?? "BookAmigo Service"),
      serviceDescription: typeof svc?.description === "string" ? svc.description : null,
      customerDisplayName: displayCustomerFirstName(cust?.name as string | null),
      areaSummary: formatMaskedArea(addr, includeExactAddress),
      addressLabel: includeExactAddress && typeof addr?.label === "string" ? addr.label : null,
      city: typeof addr?.city === "string" ? addr.city : null,
      pincode: includeExactAddress && typeof addr?.pincode === "string" ? addr.pincode : null,
      landmark: includeExactAddress && typeof addr?.landmark === "string" ? addr.landmark : null,
      latitude: includeExactAddress && isValidCoordPair(addr?.lat, addr?.lng) ? (addr?.lat as number) : null,
      longitude: includeExactAddress && isValidCoordPair(addr?.lat, addr?.lng) ? (addr?.lng as number) : null,
      distanceKm: typeof offer?.distanceKm === "number" ? offer.distanceKm : null,
      scheduledAt: String(b.scheduledAt ?? ""),
      durationMins: Number(b.durationMins ?? 60),
      createdAt: String(b.createdAt ?? ""),
      updatedAt: String(b.updatedAt ?? ""),
      totalAmountPaise: totalAmount,
      serviceRatePaise,
      estimatedEarningPaise: estPaise > 0 ? estPaise : totalAmount,
      paymentStatus: pay?.status ? String(pay.status) : "NOT_STARTED",
      paymentMethod: pay?.method ? String(pay.method) : null,
      status,
      offerStatus: offerExpired ? "EXPIRED" : offerStatus,
      expiresAt,
      notes: typeof b.notes === "string" && b.notes.trim() ? b.notes.trim() : null,
      assignedToMe,
      canAccept,
      canDecline,
      canStartLifecycle,
      nextAllowedTransition: nextTransition,
      unavailableReason,
      timeline,
      customerReview,
    },
  };
}

export async function customerLifecycleNotify(
  customerId: string | null | undefined,
  bookingId: string,
  status: string,
  serviceName: string | null | undefined,
  agentUserId: string,
  skipFcm = false,
) {
  const tasks: Promise<unknown>[] = [
    broadcastRealtime(`booking:${bookingId}`, "booking.status_changed", { bookingId, status }),
    broadcastRealtime(`agent:${agentUserId}`, "booking.status_changed", { bookingId, status }),
  ];
  if (customerId) {
    tasks.push(broadcastRealtime(`customer:${customerId}`, "booking.status_changed", { bookingId, status }));
    if (!skipFcm) {
      const title =
        status === "ON_THE_WAY" ? "Professional On the Way"
        : status === "ARRIVED" ? "Professional Arrived"
        : status === "IN_PROGRESS" ? "Service Started"
        : status === "COMPLETED" ? "Service Completed"
        : "Booking Update";
      const body =
        status === "ON_THE_WAY" ? `Your partner is on the way for ${serviceName ?? "your booking"}.`
        : status === "ARRIVED" ? `Your partner has arrived for ${serviceName ?? "your booking"}.`
        : status === "IN_PROGRESS" ? `Your ${serviceName ?? "service"} is now in progress.`
        : status === "COMPLETED" ? `Your ${serviceName ?? "service"} has been completed.`
        : `Booking status updated to ${status}.`;
      tasks.push(
        sendFcmToUsers([customerId], title, body, {
          bookingId,
          status,
          type: "BOOKING_STATUS_CHANGED",
          openScreen: "CUSTOMER_BOOKINGS",
        }),
      );
    }
  }
  await Promise.all(tasks);
}

const CHAT_READABLE_STATUSES = [
  "ACCEPTED",
  "CONFIRMED",
  "ASSIGNED",
  "ON_THE_WAY",
  "ARRIVED",
  "IN_PROGRESS",
  "COMPLETED",
  "CANCELLED",
  "DISPUTED",
];

const CHAT_WRITABLE_STATUSES = [
  "ACCEPTED",
  "CONFIRMED",
  "ASSIGNED",
  "ON_THE_WAY",
  "ARRIVED",
  "IN_PROGRESS",
];

async function loadAuthorizedChatBooking(claims: BookAmigoClaims, bookingId: string) {
  const res = await postgrest(
    "Booking",
    `select=id,status,scheduledAt,customerId,agentId,service:Service(name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),agent:AgentProfile(id,userId,name)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const item = res.data?.[0] as Record<string, unknown> | undefined;
  if (!item) return { error: errorResponse("NOT_FOUND", "Booking not found.", 404) };
  const agentObj = (item.agent as Record<string, unknown> | null) ?? null;
  const agentUserId = typeof agentObj?.userId === "string" ? agentObj.userId : null;
  const isCustomer = item.customerId === claims.userId;
  const isAssignedAgent = Boolean(agentUserId && agentUserId === claims.userId);
  if (!isCustomer && !isAssignedAgent) {
    return { error: errorResponse("FORBIDDEN", "Not a participant of this booking conversation.", 403) };
  }
  const status = String(item.status ?? "PENDING").toUpperCase();
  if (!item.agentId || !CHAT_READABLE_STATUSES.includes(status)) {
    return {
      error: errorResponse(
        "CONFLICT",
        "Booking chat becomes available once a professional accepts the booking.",
        409,
      ),
    };
  }
  return { item, isCustomer, isAssignedAgent, agentUserId, agentObj, status };
}

export async function bookingChatListHandler(claims: BookAmigoClaims, bookingId: string) {
  const authz = await loadAuthorizedChatBooking(claims, bookingId);
  if ("error" in authz) return authz.error;
  const { item, isCustomer, agentObj, status } = authz;

  const messagesRes = await postgrest(
    "ChatMessage",
    `select=id,bookingId,senderId,body,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.asc&limit=100`,
  );
  const svc = (item.service as Record<string, unknown> | null) ?? null;
  const cat = (svc?.category as Record<string, unknown> | null) ?? null;
  const cust = (item.customer as Record<string, unknown> | null) ?? null;
  const customerName = displayCustomerFirstName(cust?.name as string | null);
  const agentName = displayCustomerFirstName(agentObj?.name as string | null);
  const counterpartName = isCustomer ? agentName : customerName;
  const canSend = CHAT_WRITABLE_STATUSES.includes(status);

  return {
    messages: messagesRes.data ?? [],
    conversation: {
      bookingId,
      reference: `BA-${bookingId.slice(-6).toUpperCase()}`,
      categoryName: String(cat?.name ?? "Home Services"),
      serviceName: String(svc?.name ?? "BookAmigo Service"),
      scheduledAt: String(item.scheduledAt ?? ""),
      status,
      counterpartName,
      currentUserId: claims.userId,
      canSend,
      disabledReason: canSend
        ? null
        : status === "CANCELLED"
        ? "This booking was cancelled. Chat history is read-only."
        : "This booking is completed. Chat history is read-only.",
    },
  };
}

export async function bookingChatSendHandler(
  request: Request,
  claims: BookAmigoClaims,
  bookingId: string,
) {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const text = typeof body?.body === "string" ? body.body.trim() : "";
  if (!text || text.length > 1000) {
    return errorResponse("VALIDATION_ERROR", "Message must be between 1 and 1000 characters.", 400);
  }
  const rawClientMsgId = typeof body?.clientMessageId === "string" ? body.clientMessageId.trim() : "";
  const clientMessageId = rawClientMsgId && /^[A-Za-z0-9_-]{8,64}$/.test(rawClientMsgId) ? rawClientMsgId : null;

  const authz = await loadAuthorizedChatBooking(claims, bookingId);
  if ("error" in authz) return authz.error;
  const { item, isCustomer, agentUserId, status } = authz;

  if (!CHAT_WRITABLE_STATUSES.includes(status)) {
    return errorResponse(
      "CONFLICT",
      status === "CANCELLED"
        ? "Cannot send messages to a cancelled booking."
        : "Chat is closed for completed bookings.",
      409,
    );
  }

  if (clientMessageId) {
    const existing = await postgrest(
      "ChatMessage",
      `select=id,bookingId,senderId,body,createdAt&bookingId=eq.${encodeURIComponent(bookingId)}&senderId=eq.${encodeURIComponent(claims.userId)}&clientMessageId=eq.${encodeURIComponent(clientMessageId)}&limit=1`,
    );
    if (existing.data?.[0]) {
      return { message: existing.data[0], notificationDispatched: false, duplicatePrevented: true };
    }
  }

  const insertPayload: Record<string, unknown> = {
    id: crypto.randomUUID(),
    bookingId,
    senderId: claims.userId,
    body: text,
  };
  if (clientMessageId) insertPayload.clientMessageId = clientMessageId;

  const inserted = await postgrest(
    "ChatMessage",
    "select=id,bookingId,senderId,body,createdAt",
    "POST",
    insertPayload,
  );
  const stored = inserted.data?.[0] as Record<string, unknown> | undefined;

  let notificationDispatched = false;
  try {
    await rpc("bookamigo_emit_chat_notification", { p_booking_id: bookingId, p_sender_id: claims.userId });
    notificationDispatched = true;
  } catch {
    notificationDispatched = false;
  }

  const recipientUserId = isCustomer ? agentUserId : String(item.customerId ?? "");
  const reference = `BA-${bookingId.slice(-6).toUpperCase()}`;
  const notifyTasks: Promise<unknown>[] = [
    broadcastRealtime(`booking:${bookingId}`, "chat.message", {
      bookingId,
      messageId: stored?.id ?? null,
      senderId: claims.userId,
    }),
  ];
  if (recipientUserId) {
    notifyTasks.push(
      broadcastRealtime(isCustomer ? `agent:${recipientUserId}` : `customer:${recipientUserId}`, "chat.message", {
        bookingId,
        messageId: stored?.id ?? null,
      }),
      sendFcmToUsers(
        [recipientUserId],
        `New message • ${reference}`,
        "You have a new message regarding your booking. Tap to reply.",
        {
          bookingId,
          type: "CHAT_MESSAGE",
          openScreen: "BOOKING_CHAT",
        },
      ),
    );
  }
  await Promise.all(notifyTasks);

  return { message: stored ?? null, notificationDispatched };
}

// ---------- Screen 16 & 17: Service Settings & Weekly Schedule Sync ----------

const DAY_NAMES_SHORT = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
const HHMM_RE = /^([01]\d|2[0-3]):([0-5]\d)$/;

function parseHhmmMins(value: string): number | null {
  const m = HHMM_RE.exec(value.trim());
  if (!m) return null;
  return Number(m[1]) * 60 + Number(m[2]);
}

function toIstParts(iso: string): { dayOfWeek: number; hhmm: string; dateIso: string } | null {
  const ms = new Date(iso).getTime();
  if (!Number.isFinite(ms)) return null;
  const ist = new Date(ms + 330 * 60_000);
  const yyyy = ist.getUTCFullYear();
  const mm = String(ist.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(ist.getUTCDate()).padStart(2, "0");
  const hh = String(ist.getUTCHours()).padStart(2, "0");
  const min = String(ist.getUTCMinutes()).padStart(2, "0");
  return {
    dayOfWeek: ist.getUTCDay(),
    hhmm: `${hh}:${min}`,
    dateIso: `${yyyy}-${mm}-${dd}`,
  };
}

export async function enrichAgentServicesWithBookings(
  agentId: string,
  responsePayload: Record<string, unknown>,
) {
  const bookingsRes = await postgrest(
    "Booking",
    `select=id,serviceId,status&agentId=eq.${encodeURIComponent(agentId)}&status=in.(ACCEPTED,CONFIRMED,ASSIGNED,ON_THE_WAY,ARRIVED,IN_PROGRESS)&limit=200`,
  ).catch(() => ({ data: [] }));
  const counts: Record<string, number> = {};
  for (const row of (bookingsRes.data ?? []) as Array<Record<string, unknown>>) {
    const sid = String(row.serviceId ?? "");
    if (!sid) continue;
    counts[sid] = (counts[sid] ?? 0) + 1;
  }
  const selected = Array.isArray(responsePayload.selectedServices)
    ? (responsePayload.selectedServices as Array<Record<string, unknown>>).map((s) => ({
        ...s,
        activeBookingsCount: counts[String(s.serviceId ?? "")] ?? 0,
      }))
    : [];
  const config = (responsePayload.configuration as Record<string, unknown> | undefined) ?? {};
  const totalActiveBookings = Object.values(counts).reduce((a, b) => a + b, 0);
  return {
    ...responsePayload,
    selectedServices: selected,
    configuration: {
      ...config,
      activeBookingsTotal: totalActiveBookings,
    },
  };
}

async function loadAgentUpcomingCommitments(agentId: string) {
  const cutoffIso = new Date(Date.now() - 2 * 60 * 60_000).toISOString();
  const res = await postgrest(
    "Booking",
    `select=id,status,scheduledAt,durationMins,service:Service(name)&agentId=eq.${encodeURIComponent(agentId)}&status=in.(ACCEPTED,CONFIRMED,ASSIGNED,ON_THE_WAY,ARRIVED,IN_PROGRESS)&scheduledAt=gte.${encodeURIComponent(cutoffIso)}&order=scheduledAt.asc&limit=50`,
  ).catch(() => ({ data: [] }));
  return (res.data ?? []) as Array<Record<string, unknown>>;
}

export async function agentScheduleHandler(claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id,isOnline,availabilityUpdatedAt,verificationStatus,weeklyHours:AgentWeeklyHour(id,dayOfWeek,startTime,endTime,isClosed)&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const agent = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!agent?.id) {
    return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  }
  const agentId = String(agent.id);
  const [breaksRes, timeOffRes, commitments] = await Promise.all([
    postgrest(
      "AgentBreak",
      `select=id,dayOfWeek,startTime,endTime&agentId=eq.${encodeURIComponent(agentId)}&order=dayOfWeek.asc,startTime.asc`,
    ),
    postgrest(
      "AgentTimeOff",
      `select=id,startAt,endAt,reason,kind&agentId=eq.${encodeURIComponent(agentId)}&order=startAt.asc&limit=100`,
    ),
    loadAgentUpcomingCommitments(agentId),
  ]);

  const weeklyHours = Array.isArray(agent.weeklyHours)
    ? [...(agent.weeklyHours as Array<Record<string, unknown>>)].sort(
        (a, b) => Number(a.dayOfWeek ?? 0) - Number(b.dayOfWeek ?? 0),
      )
    : [];

  return {
    schedule: {
      id: agentId,
      timezone: "Asia/Kolkata",
      isOnline: Boolean(agent.isOnline),
      availabilityUpdatedAt: (agent.availabilityUpdatedAt as string | null) ?? null,
      verificationStatus: String(agent.verificationStatus ?? "PENDING"),
      weeklyHours,
      breaks: breaksRes.data ?? [],
      timeOffs: (timeOffRes.data ?? []).map((t: Record<string, unknown>) => ({
        id: String(t.id),
        startAt: String(t.startAt),
        endAt: String(t.endAt),
        reason: (t.reason as string | null) ?? null,
        kind: typeof t.kind === "string" && t.kind ? t.kind : "TIME_OFF",
      })),
      upcomingBookingsCount: commitments.length,
    },
  };
}

export async function updateAgentWeeklyScheduleHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id,weeklyHours:AgentWeeklyHour(dayOfWeek,startTime,endTime,isClosed)&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const profRow = profRes.data?.[0] as { id?: string; weeklyHours?: Array<{ dayOfWeek?: number; startTime?: string; endTime?: string; isClosed?: boolean }> } | undefined;
  const agentId = profRow?.id;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const rawDays = Array.isArray(body?.days) ? body.days : [];
  if (rawDays.length === 0 || rawDays.length > 7) {
    return errorResponse("VALIDATION_ERROR", "Provide valid weekly schedule entries (1 to 7 days).", 400);
  }

  const seenDays = new Set<number>();
  const normalizedDays: Array<{ dayOfWeek: number; startTime: string; endTime: string; isClosed: boolean }> = [];
  for (const item of rawDays) {
    if (!item || typeof item !== "object") continue;
    const obj = item as Record<string, unknown>;
    const dayOfWeek = Number(obj.dayOfWeek);
    const isClosed = obj.isClosed === true;
    const startTime = typeof obj.startTime === "string" ? obj.startTime.trim() : "09:00";
    const endTime = typeof obj.endTime === "string" ? obj.endTime.trim() : "18:00";
    if (!Number.isInteger(dayOfWeek) || dayOfWeek < 0 || dayOfWeek > 6 || seenDays.has(dayOfWeek)) {
      return errorResponse("VALIDATION_ERROR", "Each dayOfWeek must be a unique integer from 0 to 6.", 400);
    }
    const startM = parseHhmmMins(startTime);
    const endM = parseHhmmMins(endTime);
    if (startM === null || endM === null) {
      return errorResponse("VALIDATION_ERROR", "Working hours must use 24-hour HH:mm format.", 400);
    }
    if (!isClosed && endM <= startM) {
      return errorResponse("VALIDATION_ERROR", `End time must be after start time on ${DAY_NAMES_SHORT[dayOfWeek]}.`, 400);
    }
    seenDays.add(dayOfWeek);
    normalizedDays.push({ dayOfWeek, startTime, endTime, isClosed });
  }

  // Enforce 24-hour advance notice lock: today's active day in Asia/Kolkata cannot be modified.
  const nowIst = new Date(Date.now() + 330 * 60_000);
  const todayIstDow = nowIst.getUTCDay();
  const submittedToday = normalizedDays.find((d) => d.dayOfWeek === todayIstDow);
  if (submittedToday) {
    const existingHours = Array.isArray(profRow?.weeklyHours) ? profRow!.weeklyHours! : [];
    const existingToday = existingHours.find((h) => Number(h.dayOfWeek) === todayIstDow);
    const exStart = existingToday?.startTime ?? "09:00";
    const exEnd = existingToday?.endTime ?? "18:00";
    const exClosed = existingToday ? existingToday.isClosed === true : false;
    if (
      submittedToday.isClosed !== exClosed ||
      (!exClosed && (submittedToday.startTime !== exStart || submittedToday.endTime !== exEnd))
    ) {
      return errorResponse(
        "SCHEDULE_LOCKED_24H",
        `Today's schedule (${DAY_NAMES_SHORT[todayIstDow]}) is locked within the 24-hour advance window. You can modify ${DAY_NAMES_SHORT[(todayIstDow + 1) % 7]} onwards.`,
        409,
      );
    }
  }

  try {
    await rpc("bookamigo_save_weekly_schedule", { p_agent_id: agentId, p_days: normalizedDays });
  } catch (err) {
    const msg = err instanceof Error ? err.message : "";
    if (msg.includes("SCHEDULE_BOOKING_CONFLICT:")) {
      const bookingId = msg.split("SCHEDULE_BOOKING_CONFLICT:")[1]?.split(/[\s"']/)[0] ?? "";
      const ref = bookingId ? `BA-${bookingId.slice(-6).toUpperCase()}` : "an accepted booking";
      return errorResponse(
        "SCHEDULE_CONFLICT",
        `Accepted booking ${ref} falls outside these working hours. Existing bookings cannot be cancelled automatically.`,
        409,
      );
    }
    if (msg.includes("BREAK_CONFLICT_CLOSED_DAY:") || msg.includes("BREAK_OUTSIDE_HOURS:")) {
      const dayIdx = Number((msg.split(":")[1] ?? "0").trim());
      const label = DAY_NAMES_SHORT[dayIdx] ?? "that day";
      return errorResponse(
        "BREAK_CONFLICT",
        `Adjust or remove your breaks on ${label} so they fit inside the updated working hours.`,
        409,
      );
    }
    return errorResponse("SCHEDULE_FAILED", "Could not update weekly working schedule right now.", 409);
  }

  await Promise.all([
    broadcastRealtime(`agent:${claims.userId}`, "agent.schedule_updated", { updatedDays: Array.from(seenDays) }),
    postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "AGENT_WEEKLY_SCHEDULE_UPDATED",
      entity: "AgentWeeklyHour",
      targetType: "AgentProfile",
      targetId: agentId,
    }).catch(() => null),
  ]);

  return await agentScheduleHandler(claims);
}

export async function createAgentBreakValidatedHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id,weeklyHours:AgentWeeklyHour(dayOfWeek,startTime,endTime,isClosed)&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  const agentId = prof?.id as string | undefined;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const dayOfWeek = Number(body?.dayOfWeek);
  const startTime = typeof body?.startTime === "string" ? body.startTime.trim() : "";
  const endTime = typeof body?.endTime === "string" ? body.endTime.trim() : "";
  const bStart = parseHhmmMins(startTime);
  const bEnd = parseHhmmMins(endTime);
  if (!Number.isInteger(dayOfWeek) || dayOfWeek < 0 || dayOfWeek > 6 || bStart === null || bEnd === null || bEnd <= bStart) {
    return errorResponse("VALIDATION_ERROR", "Valid dayOfWeek (0-6), startTime, and endTime (end after start) are required.", 400);
  }
  const todayIstDow = new Date(Date.now() + 330 * 60_000).getUTCDay();
  if (dayOfWeek === todayIstDow) {
    return errorResponse(
      "SCHEDULE_LOCKED_24H",
      `Breaks for today (${DAY_NAMES_SHORT[dayOfWeek]}) cannot be added within the 24-hour advance window. Schedule breaks from ${DAY_NAMES_SHORT[(dayOfWeek + 1) % 7]} onwards.`,
      409,
    );
  }

  const weekly = Array.isArray(prof?.weeklyHours)
    ? (prof!.weeklyHours as Array<Record<string, unknown>>).find((w) => Number(w.dayOfWeek) === dayOfWeek)
    : undefined;
  if (weekly?.isClosed === true) {
    return errorResponse("BREAK_CONFLICT", `${DAY_NAMES_SHORT[dayOfWeek]} is marked Not Working and cannot have breaks.`, 409);
  }
  if (weekly) {
    const wStart = parseHhmmMins(String(weekly.startTime ?? "00:00")) ?? 0;
    const wEnd = parseHhmmMins(String(weekly.endTime ?? "23:59")) ?? 1439;
    if (bStart < wStart || bEnd > wEnd) {
      return errorResponse(
        "VALIDATION_ERROR",
        `Break must stay within your ${DAY_NAMES_SHORT[dayOfWeek]} working hours (${weekly.startTime} - ${weekly.endTime}).`,
        400,
      );
    }
  }

  const [existingBreaksRes, commitments] = await Promise.all([
    postgrest(
      "AgentBreak",
      `select=id,startTime,endTime&agentId=eq.${encodeURIComponent(agentId)}&dayOfWeek=eq.${dayOfWeek}`,
    ),
    loadAgentUpcomingCommitments(agentId),
  ]);

  for (const br of (existingBreaksRes.data ?? []) as Array<Record<string, unknown>>) {
    const eStart = parseHhmmMins(String(br.startTime ?? ""));
    const eEnd = parseHhmmMins(String(br.endTime ?? ""));
    if (eStart !== null && eEnd !== null && bStart < eEnd && bEnd > eStart) {
      return errorResponse("BREAK_OVERLAP", "This break overlaps an existing break on that day.", 409);
    }
  }

  for (const c of commitments) {
    const sParts = toIstParts(String(c.scheduledAt ?? ""));
    const eIso = new Date(new Date(String(c.scheduledAt ?? "")).getTime() + Number(c.durationMins ?? 60) * 60_000).toISOString();
    const eParts = toIstParts(eIso);
    if (!sParts || !eParts) continue;
    if (sParts.dayOfWeek === dayOfWeek) {
      const cStart = parseHhmmMins(sParts.hhmm) ?? 0;
      const cEnd = eParts.dateIso === sParts.dateIso ? (parseHhmmMins(eParts.hhmm) ?? 1439) : 1439;
      if (bStart < cEnd && bEnd > cStart) {
        const ref = `BA-${String(c.id ?? "").slice(-6).toUpperCase()}`;
        return errorResponse(
          "SCHEDULE_CONFLICT",
          `Cannot add break overlapping accepted booking ${ref} (${sParts.dateIso} ${sParts.hhmm}).`,
          409,
        );
      }
    }
  }

  const nowIso = new Date().toISOString();
  const inserted = await postgrest(
    "AgentBreak",
    "select=id,dayOfWeek,startTime,endTime",
    "POST",
    { id: crypto.randomUUID(), agentId, dayOfWeek, startTime, endTime, updatedAt: nowIso },
  );
  const full = await agentScheduleHandler(claims);
  return {
    break: inserted.data?.[0] ?? null,
    ...(full instanceof Response ? {} : full),
  };
}

export async function createAgentTimeOffHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const agentId = profRes.data?.[0]?.id as string | undefined;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const rawKind = typeof body?.kind === "string" ? body.kind.trim().toUpperCase() : "TIME_OFF";
  const kind = rawKind === "HOLIDAY" ? "HOLIDAY" : "TIME_OFF";
  const reason = typeof body?.reason === "string" ? body.reason.trim().slice(0, 200) || null : null;

  let startAtIso = typeof body?.startAt === "string" ? body.startAt.trim() : "";
  let endAtIso = typeof body?.endAt === "string" ? body.endAt.trim() : "";
  const startDate = typeof body?.startDate === "string" ? body.startDate.trim() : "";
  const endDate = typeof body?.endDate === "string" ? body.endDate.trim() : startDate;

  if (startDate && /^\d{4}-\d{2}-\d{2}$/.test(startDate)) {
    const resolvedEnd = /^\d{4}-\d{2}-\d{2}$/.test(endDate) ? endDate : startDate;
    startAtIso = new Date(`${startDate}T00:00:00+05:30`).toISOString();
    endAtIso = new Date(`${resolvedEnd}T23:59:59+05:30`).toISOString();
  }

  const startMs = new Date(startAtIso).getTime();
  const endMs = new Date(endAtIso).getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(endMs) || endMs <= startMs) {
    return errorResponse("VALIDATION_ERROR", "Valid start and end date/time are required (end must be after start).", 400);
  }
  const todayIstDate = new Date(Date.now() + 330 * 60_000).toISOString().slice(0, 10);
  const startPartsIst = toIstParts(new Date(startMs).toISOString());
  if ((startDate && startDate <= todayIstDate) || (startPartsIst && startPartsIst.dateIso <= todayIstDate)) {
    return errorResponse(
      "SCHEDULE_LOCKED_24H",
      "Today's schedule cannot be modified inside the 24-hour advance window. Holidays and time off can be scheduled starting from tomorrow onwards.",
      409,
    );
  }

  const [existingRes, commitments] = await Promise.all([
    postgrest(
      "AgentTimeOff",
      `select=id,startAt,endAt&agentId=eq.${encodeURIComponent(agentId)}&startAt=lt.${encodeURIComponent(endAtIso)}&endAt=gt.${encodeURIComponent(startAtIso)}&limit=1`,
    ),
    loadAgentUpcomingCommitments(agentId),
  ]);
  if (existingRes.data?.length) {
    return errorResponse("TIME_OFF_OVERLAP", "This holiday or time-off period overlaps an existing entry.", 409);
  }

  for (const c of commitments) {
    const cStart = new Date(String(c.scheduledAt ?? "")).getTime();
    const cEnd = cStart + Number(c.durationMins ?? 60) * 60_000;
    if (Number.isFinite(cStart) && startMs < cEnd && endMs > cStart) {
      const ref = `BA-${String(c.id ?? "").slice(-6).toUpperCase()}`;
      const ist = toIstParts(String(c.scheduledAt ?? ""));
      return errorResponse(
        "SCHEDULE_CONFLICT",
        `Existing accepted booking ${ref}${ist ? ` (${ist.dateIso} ${ist.hhmm})` : ""} falls in this period. Accepted bookings cannot be cancelled automatically.`,
        409,
      );
    }
  }

  const inserted = await postgrest(
    "AgentTimeOff",
    "select=id,startAt,endAt,reason,kind",
    "POST",
    {
      id: crypto.randomUUID(),
      agentId,
      startAt: new Date(startMs).toISOString(),
      endAt: new Date(endMs).toISOString(),
      reason,
      kind,
      updatedAt: new Date().toISOString(),
    },
  );
  const full = await agentScheduleHandler(claims);
  return {
    timeOff: inserted.data?.[0] ?? null,
    ...(full instanceof Response ? {} : full),
  };
}

export async function deleteAgentTimeOffHandler(claims: BookAmigoClaims, timeOffId: string) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const agentId = profRes.data?.[0]?.id as string | undefined;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  await postgrest(
    "AgentTimeOff",
    `id=eq.${encodeURIComponent(timeOffId)}&agentId=eq.${encodeURIComponent(agentId)}`,
    "DELETE",
  );
  const full = await agentScheduleHandler(claims);
  return {
    deleted: true,
    ...(full instanceof Response ? {} : full),
  };
}

