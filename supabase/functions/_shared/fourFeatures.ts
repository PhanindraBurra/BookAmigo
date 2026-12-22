import { errorResponse, pagination } from "./http.ts";
import type { BookAmigoClaims } from "./security.ts";

export const VALID_AGENT_WORK_TYPES = [
  "SERVICE_TO_SERVICE",
  "HOURLY",
  "WEEKLY",
  "MONTHLY",
] as const;

export type AgentWorkTypeCode = (typeof VALID_AGENT_WORK_TYPES)[number];

export function normalizeWorkType(raw: unknown): AgentWorkTypeCode | null {
  if (typeof raw !== "string") return null;
  const upper = raw.trim().toUpperCase().replace(/[\s-]+/g, "_");
  if ((VALID_AGENT_WORK_TYPES as readonly string[]).includes(upper)) {
    return upper as AgentWorkTypeCode;
  }
  return null;
}

export function workTypeDisplayLabel(workType: string | null | undefined): string {
  switch (normalizeWorkType(workType)) {
    case "HOURLY":
      return "Hourly Based";
    case "WEEKLY":
      return "Weekly Based";
    case "MONTHLY":
      return "Monthly Based";
    case "SERVICE_TO_SERVICE":
    default:
      return "Service-to-Service";
  }
}

export function formatPrivacySafeCustomerLabel(name: unknown): string {
  const clean = typeof name === "string" ? name.trim() : "";
  if (!clean) return "Verified Customer";
  const first = clean.split(/\s+/)[0] ?? "";
  return first.length > 0 ? first : "Verified Customer";
}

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
    const detail = (await response.text().catch(() => "")).slice(0, 350);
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

async function resolveActiveAgentForUser(userId: string) {
  const [userRes, profRes] = await Promise.all([
    postgrest("User", `select=id,role,isDeleted,isSuspended&id=eq.${encodeURIComponent(userId)}&limit=1`),
    postgrest(
      "AgentProfile",
      `select=id,userId,name,status,verificationStatus,workType,workTypeUpdatedAt&userId=eq.${encodeURIComponent(userId)}&limit=1`,
    ),
  ]);
  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof || user.isDeleted === true) return { error: errorResponse("NOT_FOUND", "Professional profile not found.", 404) };
  if (user.isSuspended === true) return { error: errorResponse("FORBIDDEN", "Your professional account is currently suspended.", 403) };
  return { user, prof };
}

function mapWorkTypeChangeRequestRow(row: Record<string, unknown>) {
  const cur = String(row.currentWorkType ?? "SERVICE_TO_SERVICE");
  const req = String(row.requestedWorkType ?? "SERVICE_TO_SERVICE");
  return {
    id: String(row.id),
    referenceCode: String(row.referenceCode ?? `WT-${String(row.id).slice(-6).toUpperCase()}`),
    agentId: String(row.agentId),
    currentWorkType: cur,
    currentWorkTypeLabel: workTypeDisplayLabel(cur),
    requestedWorkType: req,
    requestedWorkTypeLabel: workTypeDisplayLabel(req),
    reason: typeof row.reason === "string" ? row.reason : null,
    status: String(row.status ?? "PENDING"),
    rejectionReason: typeof row.rejectionReason === "string" ? row.rejectionReason : null,
    decidedAt: typeof row.decidedAt === "string" ? row.decidedAt : null,
    createdAt: String(row.createdAt ?? ""),
    updatedAt: String(row.updatedAt ?? row.createdAt ?? ""),
  };
}

// ---------------------------------------------------------------------------
// Feature 1: Agent Work Type State, Change Request & History
// ---------------------------------------------------------------------------
export async function getAgentWorkTypeStateHandler(claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const resolved = await resolveActiveAgentForUser(claims.userId);
  if ("error" in resolved) return resolved.error;
  const { prof } = resolved;
  const agentId = String(prof.id);
  const activeWorkType = normalizeWorkType(prof.workType) ?? "SERVICE_TO_SERVICE";

  const [reqsRes, historyRes, configRes] = await Promise.all([
    postgrest(
      "WorkTypeChangeRequest",
      `select=*&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=20`,
    ).catch(() => ({ data: [] })),
    postgrest(
      "WorkTypeHistory",
      `select=id,previousWorkType,newWorkType,source,note,createdAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=20`,
    ).catch(() => ({ data: [] })),
    postgrest(
      "WorkTypeCommissionConfig",
      `select=workType,settlementCadenceNote,isConfiguredByClient&order=workType.asc`,
    ).catch(() => ({ data: [] })),
  ]);

  const requests = ((reqsRes.data ?? []) as Array<Record<string, unknown>>).map(mapWorkTypeChangeRequestRow);
  const pendingRequest = requests.find((r) => r.status === "PENDING") ?? null;
  const latestDecision = requests.find((r) => r.status === "APPROVED" || r.status === "REJECTED") ?? null;

  return {
    activeWorkType,
    activeWorkTypeLabel: workTypeDisplayLabel(activeWorkType),
    workTypeUpdatedAt: typeof prof.workTypeUpdatedAt === "string" ? prof.workTypeUpdatedAt : null,
    pendingRequest,
    latestDecision,
    requests,
    history: ((historyRes.data ?? []) as Array<Record<string, unknown>>).map((h) => ({
      id: String(h.id),
      previousWorkType: h.previousWorkType ? String(h.previousWorkType) : null,
      previousWorkTypeLabel: h.previousWorkType ? workTypeDisplayLabel(String(h.previousWorkType)) : null,
      newWorkType: String(h.newWorkType ?? "SERVICE_TO_SERVICE"),
      newWorkTypeLabel: workTypeDisplayLabel(String(h.newWorkType ?? "SERVICE_TO_SERVICE")),
      source: String(h.source ?? "REGISTRATION"),
      note: typeof h.note === "string" ? h.note : null,
      createdAt: String(h.createdAt ?? ""),
    })),
    options: ((configRes.data ?? []) as Array<Record<string, unknown>>).length > 0
      ? ((configRes.data ?? []) as Array<Record<string, unknown>>).map((cfg) => {
          const wt = String(cfg.workType);
          return {
            code: wt,
            label: workTypeDisplayLabel(wt),
            description: typeof cfg.settlementCadenceNote === "string" ? cfg.settlementCadenceNote : "",
            commissionConfigured: Boolean(cfg.isConfiguredByClient),
          };
        })
      : VALID_AGENT_WORK_TYPES.map((wt) => ({
          code: wt,
          label: workTypeDisplayLabel(wt),
          description: "",
          commissionConfigured: false,
        })),
  };
}

export async function requestAgentWorkTypeChangeHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const resolved = await resolveActiveAgentForUser(claims.userId);
  if ("error" in resolved) return resolved.error;
  const { prof } = resolved;
  const agentId = String(prof.id);
  const currentWorkType = normalizeWorkType(prof.workType) ?? "SERVICE_TO_SERVICE";

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const requestedWorkType = normalizeWorkType(body?.requestedWorkType ?? body?.workType);
  if (!requestedWorkType) {
    return errorResponse(
      "VALIDATION_ERROR",
      "Please select a valid work type (Service-to-Service, Hourly Based, Weekly Based, or Monthly Based).",
      400,
    );
  }
  if (requestedWorkType === currentWorkType) {
    return errorResponse("VALIDATION_ERROR", `${workTypeDisplayLabel(requestedWorkType)} is already your active work type.`, 400);
  }
  const reason = typeof body?.reason === "string" && body.reason.trim() ? body.reason.trim().slice(0, 300) : null;

  // Enforce one active pending request at a time
  const existingPending = await postgrest(
    "WorkTypeChangeRequest",
    `select=id,referenceCode,requestedWorkType&agentId=eq.${encodeURIComponent(agentId)}&status=eq.PENDING&limit=1`,
  ).catch(() => ({ data: [] }));
  if ((existingPending.data ?? []).length > 0) {
    const pend = existingPending.data![0] as Record<string, unknown>;
    return errorResponse(
      "CONFLICT",
      `You already have a pending change request (${String(pend.referenceCode ?? "")}) awaiting Super Admin review.`,
      409,
    );
  }

  const nowIso = new Date().toISOString();
  const id = crypto.randomUUID();
  const referenceCode = `WT-${id.replace(/-/g, "").slice(0, 6).toUpperCase()}`;

  try {
    const insertRes = await postgrest(
      "WorkTypeChangeRequest",
      "select=*",
      "POST",
      {
        id,
        referenceCode,
        agentId,
        currentWorkType,
        requestedWorkType,
        reason,
        status: "PENDING",
        createdAt: nowIso,
        updatedAt: nowIso,
      },
    );
    const created = (insertRes.data?.[0] as Record<string, unknown>) ?? {
      id,
      referenceCode,
      agentId,
      currentWorkType,
      requestedWorkType,
      reason,
      status: "PENDING",
      createdAt: nowIso,
      updatedAt: nowIso,
    };

    await postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "AGENT_WORK_TYPE_CHANGE_REQUESTED",
      entity: "WorkTypeChangeRequest",
      entityId: id,
      targetType: "AgentProfile",
      targetId: agentId,
      reason,
      metadata: {
        referenceCode,
        currentWorkType,
        requestedWorkType,
      },
    }).catch(() => null);

    return {
      request: mapWorkTypeChangeRequestRow(created),
      activeWorkType: currentWorkType,
      activeWorkTypeLabel: workTypeDisplayLabel(currentWorkType),
      acknowledgement:
        "Your work type change request has been submitted for review. Your current approved work type will remain active until the request is approved.",
    };
  } catch (err) {
    const msg = err instanceof Error ? err.message : "";
    if (msg.includes("23505")) {
      return errorResponse(
        "CONFLICT",
        "A pending work type change request already exists and is awaiting Super Admin review.",
        409,
      );
    }
    throw err;
  }
}

export async function cancelAgentWorkTypeRequestHandler(claims: BookAmigoClaims, requestId: string) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const resolved = await resolveActiveAgentForUser(claims.userId);
  if ("error" in resolved) return resolved.error;
  const agentId = String(resolved.prof.id);

  const reqRes = await postgrest(
    "WorkTypeChangeRequest",
    `select=*&id=eq.${encodeURIComponent(requestId)}&agentId=eq.${encodeURIComponent(agentId)}&limit=1`,
  );
  const existing = reqRes.data?.[0] as Record<string, unknown> | undefined;
  if (!existing) {
    return errorResponse("NOT_FOUND", "Work type change request not found.", 404);
  }
  if (existing.status !== "PENDING") {
    return errorResponse("CONFLICT", `Only pending requests can be cancelled (current status: ${String(existing.status)}).`, 409);
  }

  const nowIso = new Date().toISOString();
  const updated = await postgrest(
    "WorkTypeChangeRequest",
    `id=eq.${encodeURIComponent(requestId)}&status=eq.PENDING`,
    "PATCH",
    { status: "CANCELLED", updatedAt: nowIso },
  );
  const row = (updated.data?.[0] as Record<string, unknown>) ?? { ...existing, status: "CANCELLED", updatedAt: nowIso };
  return { request: mapWorkTypeChangeRequestRow(row) };
}

// ---------------------------------------------------------------------------
// Feature 3: Customer Choose Best Agent (Online + Eligible + Rating Descending)
// ---------------------------------------------------------------------------
export async function chooseBestAgentsHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (bucket: string, path: string, expiresIn?: number) => Promise<string | null>,
) {
  const params = new URL(request.url).searchParams;
  const categoryId = params.get("categoryId")?.trim() || null;
  const serviceId = params.get("serviceId")?.trim() || null;
  const addressId = params.get("addressId")?.trim() || null;
  const scheduledAtRaw = params.get("scheduledAt")?.trim() || null;
  const durationRaw = Number(params.get("durationMins") ?? "60");
  const durationMins = Number.isFinite(durationRaw) && durationRaw >= 15 ? Math.trunc(durationRaw) : 60;

  let lat: number | null = params.get("lat") !== null ? Number(params.get("lat")) : null;
  let lng: number | null = params.get("lng") !== null ? Number(params.get("lng")) : null;
  if ((lat !== null && !Number.isFinite(lat)) || (lng !== null && !Number.isFinite(lng))) {
    lat = null;
    lng = null;
  }

  // Server-side address coordinate resolution when addressId is supplied
  if (addressId && (lat === null || lng === null)) {
    const addrRes = await postgrest(
      "Address",
      `select=id,lat,lng&id=eq.${encodeURIComponent(addressId)}&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    ).catch(() => ({ data: [] }));
    const addr = addrRes.data?.[0] as { lat?: number | null; lng?: number | null } | undefined;
    if (addr && typeof addr.lat === "number" && typeof addr.lng === "number") {
      lat = addr.lat;
      lng = addr.lng;
    }
  }

  const scheduledAtIso = scheduledAtRaw && !Number.isNaN(new Date(scheduledAtRaw).getTime())
    ? new Date(scheduledAtRaw).toISOString()
    : null;

  const rpcRes = (await rpc("bookamigo_choose_best_agents", {
    p_category_id: categoryId,
    p_service_id: serviceId,
    p_customer_lat: lat,
    p_customer_lng: lng,
    p_scheduled_at: scheduledAtIso,
    p_duration_mins: durationMins,
  })) as { agents?: Array<Record<string, unknown>> } | null;

  const rawAgents = Array.isArray(rpcRes?.agents) ? rpcRes!.agents : [];
  const agents = await Promise.all(
    rawAgents.map(async (row) => {
      const photoPath = typeof row.profilePhotoPath === "string" && row.profilePhotoPath.trim() ? row.profilePhotoPath.trim() : null;
      const profilePhotoUrl = photoPath
        ? await signStorageObject("profile-photos", photoPath, 900).catch(() => null)
        : null;
      const svcs = Array.isArray(row.services) ? row.services : [];
      const ratingRounded = typeof row.rating === "number" ? Number(row.rating.toFixed(1)) : null;
      const pricePaise = typeof row.hourlyRatePaise === "number" ? row.hourlyRatePaise : null;
      return {
        id: String(row.id),
        name: String(row.name ?? "BookAmigo Professional"),
        profilePhotoUrl,
        bio: typeof row.bio === "string" ? row.bio : null,
        experienceYears: typeof row.experienceYears === "number" ? row.experienceYears : null,
        experienceLabel: typeof row.experienceLabel === "string" ? row.experienceLabel : null,
        languages: Array.isArray(row.languages) ? row.languages.map(String) : [],
        workType: String(row.workType ?? "SERVICE_TO_SERVICE"),
        workTypeLabel: workTypeDisplayLabel(String(row.workType ?? "SERVICE_TO_SERVICE")),
        coverageRadiusKm: typeof row.coverageRadiusKm === "number" ? row.coverageRadiusKm : 10,
        isOnline: Boolean(row.isOnline),
        services: svcs,
        hourlyRatePaise: pricePaise,
        startingPricePaise: pricePaise,
        rating: ratingRounded,
        averageRating: ratingRounded,
        reviewCount: Number(row.reviewCount ?? 0),
        distanceKm: typeof row.distanceKm === "number" ? row.distanceKm : null,
      };
    }),
  );

  return {
    agents,
    sortingPolicy: "rating_desc_review_count_desc_experience_desc_id_asc",
    noOnlineAgentsMessage: agents.length === 0 ? "No agents are online right now." : null,
    fallbackHint:
      agents.length === 0
        ? "You can still place your order. Your booking will be assigned to an eligible Agent when one becomes available."
        : null,
  };
}

// ---------------------------------------------------------------------------
// Feature 4: Agent Customer Reviews (Read-only, Ownership-verified, Privacy-safe)
// ---------------------------------------------------------------------------
export async function getAgentReviewsSummaryHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const resolved = await resolveActiveAgentForUser(claims.userId);
  if ("error" in resolved) return resolved.error;
  const agentId = String(resolved.prof.id);
  const { page, limit, offset } = pagination(request.url);

  // Pull reviews belonging strictly to completed bookings owned by this Agent
  const reviewsRes = await postgrest(
    "Review",
    `select=id,bookingId,rating,comment,createdAt,updatedAt,booking:Booking!inner(id,agentId,status,scheduledAt,service:Service(name)),customer:User!Review_userId_fkey(name)&agentId=eq.${encodeURIComponent(agentId)}&booking.agentId=eq.${encodeURIComponent(agentId)}&booking.status=eq.COMPLETED&order=createdAt.desc&limit=500`,
  );
  const allRows = ((reviewsRes.data ?? []) as Array<Record<string, unknown>>).filter((r) => {
    const rating = Number(r.rating ?? 0);
    return rating >= 1 && rating <= 5;
  });

  const breakdown = { fiveStar: 0, fourStar: 0, threeStar: 0, twoStar: 0, oneStar: 0 };
  let ratingSum = 0;
  for (const row of allRows) {
    const rating = Number(row.rating ?? 0);
    ratingSum += rating;
    if (rating === 5) breakdown.fiveStar += 1;
    else if (rating === 4) breakdown.fourStar += 1;
    else if (rating === 3) breakdown.threeStar += 1;
    else if (rating === 2) breakdown.twoStar += 1;
    else if (rating === 1) breakdown.oneStar += 1;
  }

  const totalReviews = allRows.length;
  const averageRating = totalReviews > 0 ? Number((ratingSum / totalReviews).toFixed(1)) : null;

  const paged = allRows.slice(offset, offset + limit).map((row) => {
    const booking = (row.booking as Record<string, unknown> | null) ?? null;
    const svc = (booking?.service as Record<string, unknown> | null) ?? null;
    const customer = (row.customer as Record<string, unknown> | null) ?? null;
    const bookingId = String(row.bookingId);
    return {
      id: String(row.id),
      bookingId,
      referenceCode: `BA-${bookingId.slice(-6).toUpperCase()}`,
      serviceName: String(svc?.name ?? "BookAmigo Service"),
      customerDisplayName: formatPrivacySafeCustomerLabel(customer?.name),
      rating: Number(row.rating ?? 0),
      comment: typeof row.comment === "string" && row.comment.trim() ? row.comment.trim() : null,
      createdAt: String(row.createdAt ?? ""),
      updatedAt: String(row.updatedAt ?? row.createdAt ?? ""),
    };
  });

  return {
    summary: {
      averageRating,
      totalReviews,
      breakdown,
    },
    reviews: paged,
    pagination: { page, limit, total: totalReviews },
  };
}

export async function getAgentBookingReviewHandler(claims: BookAmigoClaims, bookingId: string) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const resolved = await resolveActiveAgentForUser(claims.userId);
  if ("error" in resolved) return resolved.error;
  const agentId = String(resolved.prof.id);

  const bRes = await postgrest(
    "Booking",
    `select=id,agentId,status,scheduledAt,updatedAt,service:Service(name),customer:User!Booking_customerId_fkey(name)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const booking = bRes.data?.[0] as Record<string, unknown> | undefined;
  if (!booking) return errorResponse("NOT_FOUND", "Booking not found.", 404);
  if (String(booking.agentId ?? "") !== agentId) {
    return errorResponse("FORBIDDEN", "You can only view customer reviews for your own assigned bookings.", 403);
  }

  const rRes = await postgrest(
    "Review",
    `select=id,rating,comment,createdAt,updatedAt&bookingId=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const rev = rRes.data?.[0] as Record<string, unknown> | undefined;
  const svc = (booking.service as Record<string, unknown> | null) ?? null;
  const cust = (booking.customer as Record<string, unknown> | null) ?? null;

  return {
    bookingId,
    referenceCode: `BA-${bookingId.slice(-6).toUpperCase()}`,
    serviceName: String(svc?.name ?? "BookAmigo Service"),
    bookingStatus: String(booking.status ?? "COMPLETED"),
    customerDisplayName: formatPrivacySafeCustomerLabel(cust?.name),
    review: rev
      ? {
          id: String(rev.id),
          bookingId,
          referenceCode: `BA-${bookingId.slice(-6).toUpperCase()}`,
          serviceName: String(svc?.name ?? "BookAmigo Service"),
          customerDisplayName: formatPrivacySafeCustomerLabel(cust?.name),
          rating: Number(rev.rating ?? 0),
          comment: typeof rev.comment === "string" && rev.comment.trim() ? rev.comment.trim() : null,
          createdAt: String(rev.createdAt ?? ""),
          updatedAt: String(rev.updatedAt ?? rev.createdAt ?? ""),
        }
      : null,
  };
}
