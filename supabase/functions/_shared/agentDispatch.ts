import { importPKCS8, SignJWT } from "https://esm.sh/jose@6.2.4";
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
      tokens.map((deviceToken) =>
        fetch(`https://fcm.googleapis.com/v1/projects/${auth.projectId}/messages:send`, {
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
        }).catch(() => null)
      ),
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
  const addr = (b.address as Record<string, unknown> | null) ?? null;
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
      `select=id,userId,name,status,verificationStatus,profilePhotoPath,isOnline,availabilityUpdatedAt,coverageRadius,hourlyRateInr&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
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

  // Expire elapsed pending offers cleanly before counting
  await postgrest(
    "BookingOffer",
    `agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&expiresAt=lte.${encodeURIComponent(now.toISOString())}`,
    "PATCH",
    { status: "EXPIRED", updatedAt: now.toISOString() },
    "return=minimal",
  ).catch(() => null);

  const [svcRes, offersRes, bookingsRes, payoutsRes, notifRes] = await Promise.all([
    postgrest("AgentService", `select=id&agentId=eq.${encodeURIComponent(agentId)}&isActive=eq.true`),
    postgrest(
      "BookingOffer",
      `select=id,bookingId,status,distanceKm,estimatedEarningPaise,expiresAt,createdAt,booking:Booking!inner(id,status,totalAmount,scheduledAt,durationMins,notes,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,pincode))&agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&booking.status=eq.AWAITING_AGENT&order=createdAt.desc&limit=10`,
    ),
    postgrest(
      "Booking",
      `select=id,status,totalAmount,scheduledAt,durationMins,notes,updatedAt,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,line1,pincode)&agentId=eq.${encodeURIComponent(agentId)}&order=scheduledAt.asc&limit=100`,
    ),
    postgrest("Payout", `select=id,amount,status,createdAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=200`),
    postgrest("Notification", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&isRead=eq.false`),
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
  };
}

export async function agentRequestsListHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const profRes = await postgrest(
    "AgentProfile",
    `select=id,status,verificationStatus&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!prof) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);

  const agentId = String(prof.id);
  const params = new URL(request.url).searchParams;
  const tab = (params.get("tab") ?? "NEW").trim().toUpperCase();
  const { page, limit, offset } = pagination(request.url);
  const now = new Date();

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
      `select=id,bookingId,status,distanceKm,estimatedEarningPaise,expiresAt,createdAt,booking:Booking!inner(id,status,totalAmount,scheduledAt,durationMins,notes,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,pincode))&agentId=eq.${encodeURIComponent(agentId)}&${statusFilter}&order=createdAt.desc&offset=${offset}&limit=${limit}`,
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
    `select=id,status,totalAmount,scheduledAt,durationMins,notes,updatedAt,service:Service(id,name,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(city,line1,pincode)&agentId=eq.${encodeURIComponent(agentId)}&status=${bookingStatuses}&order=scheduledAt.asc&offset=${offset}&limit=${limit}`,
  );
  const rows = (res.data ?? []) as Array<Record<string, unknown>>;
  const items = rows.map((b) => mapJobRequestCard({ booking: b }, true));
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

  const [bookingRes, offerRes, eventsRes, paymentRes] = await Promise.all([
    postgrest(
      "Booking",
      `select=id,agentId,customerId,status,totalAmount,hourlyRate,scheduledAt,durationMins,notes,createdAt,updatedAt,service:Service(id,name,description,basePrice,category:ServiceCategory(name)),customer:User!Booking_customerId_fkey(name),address:Address(label,line1,landmark,city,pincode,lat,lng)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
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
  const addr = (b.address as Record<string, unknown> | null) ?? null;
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
      latitude: includeExactAddress && typeof addr?.lat === "number" ? addr.lat : null,
      longitude: includeExactAddress && typeof addr?.lng === "number" ? addr.lng : null,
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
    },
  };
}

export async function customerLifecycleNotify(
  customerId: string | null | undefined,
  bookingId: string,
  status: string,
  serviceName: string | null | undefined,
  agentUserId: string,
) {
  const tasks: Promise<unknown>[] = [
    broadcastRealtime(`booking:${bookingId}`, "booking.status_changed", { bookingId, status }),
    broadcastRealtime(`agent:${agentUserId}`, "booking.status_changed", { bookingId, status }),
  ];
  if (customerId) {
    tasks.push(broadcastRealtime(`customer:${customerId}`, "booking.status_changed", { bookingId, status }));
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
  await Promise.all(tasks);
}
