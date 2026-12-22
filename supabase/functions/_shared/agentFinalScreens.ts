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
    const detail = (await response.text().catch(() => "")).slice(0, 350);
    throw new Error(`PostgREST ${response.status}: ${detail}`);
  }
  const text = await response.text();
  return {
    data: text ? JSON.parse(text) : [],
    count: Number(response.headers.get("content-range")?.split("/")[1] ?? 0),
  };
}

export const PAYMENT_SUPPORT_CATEGORIES = [
  { id: "PAYMENT_CONFIRMATION", title: "Payment Confirmation", description: "Verify whether a customer payment succeeded." },
  { id: "FAILED_TRANSACTION", title: "Failed Transaction", description: "Report failed payment or gateway error." },
  { id: "PENDING_PAYMENT", title: "Pending Payment", description: "Track a payment stuck in pending state." },
  { id: "PAYMENT_ERROR", title: "Payment Error", description: "Other Razorpay or billing error." },
  { id: "AGENT_EARNINGS_QUERY", title: "Agent Earnings Query", description: "Questions on completed job totals or ledger." },
  { id: "AGENT_PAYOUT_QUERY", title: "Agent Payout Query", description: "Bank disbursement or tenure status query." },
  { id: "OTHER_PAYMENT_ISSUE", title: "Other Payment Issue", description: "Any other payment-related issue." },
] as const;

const VALID_SUPPORT_CATEGORY_IDS = new Set<string>(PAYMENT_SUPPORT_CATEGORIES.map((c) => c.id));

function maskPhone(phone: unknown): string | null {
  if (typeof phone !== "string" || !phone.trim()) return null;
  const trimmed = phone.trim();
  if (trimmed.length <= 4) return "****";
  return `${trimmed.slice(0, Math.max(0, trimmed.length - 6)).replace(/\d/g, "*").slice(0, 3) ? trimmed.slice(0, 3) : ""}${"*".repeat(Math.max(4, trimmed.length - 7))}${trimmed.slice(-4)}`;
}

function maskEmail(email: unknown): string | null {
  if (typeof email !== "string" || !email.includes("@")) return null;
  const [local, domain] = email.trim().split("@");
  if (!local || !domain) return null;
  const head = local.slice(0, 2);
  return `${head}***@${domain}`;
}

async function signEvidencePaths(
  paths: unknown,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  const list = Array.isArray(paths) ? paths.filter((p): p is string => typeof p === "string" && p.trim().length > 0) : [];
  return await Promise.all(
    list.map(async (path) => {
      try {
        const signed = await signStorageObject("sign", "verification-docs", path.trim(), 600);
        return { path: path.trim(), url: signed.signedUrl };
      } catch {
        return { path: path.trim(), url: null };
      }
    }),
  );
}

// ---------------------------------------------------------------------------
// Screen 21: WhatsApp Admin Escalation (Env-driven, non-blocking, scrubbed)
// ---------------------------------------------------------------------------
async function attemptAdminWhatsAppEscalation(params: {
  caseReference: string;
  userRole: string;
  bookingReference: string | null;
  category: string;
  summary: string;
  createdAt: string;
}): Promise<{ status: "SENT" | "FAILED" | "NOT_CONFIGURED"; messageId: string | null; error: string | null }> {
  const token = Deno.env.get("WHATSAPP_BUSINESS_ACCESS_TOKEN")?.trim() ?? "";
  const phoneId = Deno.env.get("WHATSAPP_PHONE_NUMBER_ID")?.trim() ?? "";
  const adminPhone = Deno.env.get("WHATSAPP_ADMIN_PHONE")?.trim() ?? "";
  if (!token || !phoneId || !adminPhone) {
    return { status: "NOT_CONFIGURED", messageId: null, error: "WhatsApp Business credentials are not configured." };
  }

  // Strictly redact any accidental long digit sequences (cards/bank acct/OTPs) from escalation summary
  const sanitizedSummary = params.summary.replace(/\b\d{6,19}\b/g, "[REDACTED]").slice(0, 240);
  const textBody = [
    `BookAmigo Support Case ${params.caseReference}`,
    `Role: ${params.userRole}`,
    `Category: ${params.category.replaceAll("_", " ")}`,
    params.bookingReference ? `Booking: ${params.bookingReference}` : "Booking: N/A",
    `Summary: ${sanitizedSummary}`,
    `Time: ${params.createdAt}`,
  ].join("\n");

  try {
    const res = await fetch(`https://graph.facebook.com/v20.0/${encodeURIComponent(phoneId)}/messages`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        messaging_product: "whatsapp",
        to: adminPhone.replace(/[^\d]/g, ""),
        type: "text",
        text: { body: textBody },
      }),
    });
    const payload = (await res.json().catch(() => ({}))) as {
      messages?: Array<{ id?: string }>;
      error?: { message?: string };
    };
    if (!res.ok) {
      return {
        status: "FAILED",
        messageId: null,
        error: String(payload?.error?.message ?? `WhatsApp API HTTP ${res.status}`).slice(0, 200),
      };
    }
    return { status: "SENT", messageId: payload?.messages?.[0]?.id ?? null, error: null };
  } catch (err) {
    return {
      status: "FAILED",
      messageId: null,
      error: (err instanceof Error ? err.message : "WhatsApp delivery failed").slice(0, 200),
    };
  }
}

export async function createSupportEvidenceUploadUrlHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const fileName = typeof body?.fileName === "string" ? body.fileName.trim() : "";
  const mimeType = typeof body?.mimeType === "string" ? body.mimeType.trim().toLowerCase() : "";
  const sizeBytes = typeof body?.sizeBytes === "number" ? body.sizeBytes : 0;

  if (!fileName || fileName.length > 128 || !/^[a-zA-Z0-9._-]+$/.test(fileName)) {
    return errorResponse("VALIDATION_ERROR", "Valid file name is required.", 400);
  }
  if (!["image/jpeg", "image/png", "image/webp", "application/pdf"].includes(mimeType)) {
    return errorResponse("VALIDATION_ERROR", "Evidence must be JPEG, PNG, WEBP, or PDF.", 400);
  }
  if (!Number.isInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > 5 * 1024 * 1024) {
    return errorResponse("VALIDATION_ERROR", "Evidence file must be between 1 byte and 5 MB.", 400);
  }

  const objectPath = `support-evidence/${claims.userId}/${Date.now()}-${fileName}`;
  return await signStorageObject("upload/sign", "verification-docs", objectPath, 300);
}

export async function paymentSupportHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (request.method === "GET") {
    const url = new URL(request.url);
    const categoryFilter = url.searchParams.get("category")?.trim().toUpperCase();
    const filters = [
      `select=id,caseReference,userId,userRole,bookingId,category,paymentReference,transactionReference,subject,message,evidencePaths,adminNote,whatsappEscalationStatus,whatsappError,whatsappAttemptedAt,status,createdAt,updatedAt`,
      `userId=eq.${encodeURIComponent(claims.userId)}`,
      `order=createdAt.desc`,
      `limit=50`,
    ];
    if (categoryFilter && VALID_SUPPORT_CATEGORY_IDS.has(categoryFilter)) {
      filters.push(`category=eq.${encodeURIComponent(categoryFilter)}`);
    }

    const ticketsRes = await postgrest("SupportTicket", filters.join("&"));
    let agentRef = `BA-USR-${claims.userId.slice(-6).toUpperCase()}`;
    let bookingsList: Array<Record<string, unknown>> = [];

    if (claims.role === "AGENT") {
      const profRes = await postgrest("AgentProfile", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
      const agentId = profRes.data?.[0]?.id as string | undefined;
      if (agentId) {
        agentRef = `BA-AG-${agentId.slice(-6).toUpperCase()}`;
        const bkRes = await postgrest(
          "Booking",
          `select=id,status,totalAmount,scheduledAt,service:Service(name)&agentId=eq.${encodeURIComponent(agentId)}&order=scheduledAt.desc&limit=30`,
        );
        bookingsList = ((bkRes.data ?? []) as Array<Record<string, unknown>>).map((b) => ({
          bookingId: String(b.id),
          reference: `BA-${String(b.id).slice(-6).toUpperCase()}`,
          serviceName: String(((b.service as Record<string, unknown> | null)?.name) ?? "Home Service"),
          status: String(b.status ?? ""),
          totalAmountPaise: Number(b.totalAmount ?? 0),
          scheduledAt: String(b.scheduledAt ?? ""),
        }));
      }
    } else {
      const bkRes = await postgrest(
        "Booking",
        `select=id,status,totalAmount,scheduledAt,service:Service(name)&customerId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc&limit=30`,
      );
      bookingsList = ((bkRes.data ?? []) as Array<Record<string, unknown>>).map((b) => ({
        bookingId: String(b.id),
        reference: `BA-${String(b.id).slice(-6).toUpperCase()}`,
        serviceName: String(((b.service as Record<string, unknown> | null)?.name) ?? "Home Service"),
        status: String(b.status ?? ""),
        totalAmountPaise: Number(b.totalAmount ?? 0),
        scheduledAt: String(b.scheduledAt ?? ""),
      }));
    }

    const tickets = await Promise.all(
      ((ticketsRes.data ?? []) as Array<Record<string, unknown>>).map(async (t) => ({
        ...t,
        caseReference: String(t.caseReference ?? `SUP-${String(t.id).slice(-6).toUpperCase()}`),
        bookingReference: t.bookingId ? `BA-${String(t.bookingId).slice(-6).toUpperCase()}` : null,
        evidence: await signEvidencePaths(t.evidencePaths, signStorageObject),
      })),
    );

    return {
      userRole: claims.role,
      agentReference: agentRef,
      categories: PAYMENT_SUPPORT_CATEGORIES,
      eligibleBookings: bookingsList,
      tickets,
      whatsappConfigured: Boolean(
        Deno.env.get("WHATSAPP_BUSINESS_ACCESS_TOKEN") &&
          Deno.env.get("WHATSAPP_PHONE_NUMBER_ID") &&
          Deno.env.get("WHATSAPP_ADMIN_PHONE"),
      ),
    };
  }

  // POST create support case
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const rawCategory = typeof body?.category === "string" ? body.category.trim().toUpperCase() : "OTHER_PAYMENT_ISSUE";
  const category = VALID_SUPPORT_CATEGORY_IDS.has(rawCategory) ? rawCategory : "OTHER_PAYMENT_ISSUE";
  const rawSubject = typeof body?.subject === "string" ? body.subject.trim().slice(0, 120) : "";
  const categoryTitle = PAYMENT_SUPPORT_CATEGORIES.find((c) => c.id === category)?.title ?? "Payment Issue";
  const subject = rawSubject || categoryTitle;
  const message = typeof body?.message === "string" ? body.message.trim().slice(0, 2000) : "";
  const bookingId = typeof body?.bookingId === "string" && body.bookingId.trim() ? body.bookingId.trim() : null;
  const paymentReference = typeof body?.paymentReference === "string" ? body.paymentReference.trim().slice(0, 100) || null : null;
  const transactionReference = typeof body?.transactionReference === "string" ? body.transactionReference.trim().slice(0, 100) || null : null;
  const idempotencyKey = typeof body?.idempotencyKey === "string" && body.idempotencyKey.trim()
    ? body.idempotencyKey.trim().slice(0, 80)
    : null;

  if (message.length < 10) {
    return errorResponse("VALIDATION_ERROR", "Please describe your payment issue in at least 10 characters.", 400);
  }

  if (idempotencyKey) {
    const existing = await postgrest(
      "SupportTicket",
      `select=*&userId=eq.${encodeURIComponent(claims.userId)}&idempotencyKey=eq.${encodeURIComponent(idempotencyKey)}&limit=1`,
    );
    if (existing.data?.[0]) {
      const row = existing.data[0] as Record<string, unknown>;
      return {
        ticket: {
          ...row,
          caseReference: String(row.caseReference ?? `SUP-${String(row.id).slice(-6).toUpperCase()}`),
          bookingReference: row.bookingId ? `BA-${String(row.bookingId).slice(-6).toUpperCase()}` : null,
          evidence: await signEvidencePaths(row.evidencePaths, signStorageObject),
        },
        duplicatePrevented: true,
      };
    }
  }

  if (bookingId) {
    const bRes = await postgrest(
      "Booking",
      `select=id,customerId,agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
    );
    const bk = bRes.data?.[0] as { id?: string; customerId?: string; agent?: { userId?: string } } | undefined;
    if (!bk || (bk.customerId !== claims.userId && bk.agent?.userId !== claims.userId)) {
      return errorResponse("FORBIDDEN", "You can only link bookings assigned to your account.", 403);
    }
  }

  const rawEvidence = Array.isArray(body?.evidencePaths) ? body.evidencePaths : [];
  const evidencePaths: string[] = [];
  for (const p of rawEvidence.slice(0, 5)) {
    if (typeof p !== "string") continue;
    const trimmed = p.trim();
    if (!trimmed) continue;
    if (!trimmed.startsWith(`support-evidence/${claims.userId}/`) || trimmed.includes("..")) {
      return errorResponse("FORBIDDEN", "Invalid support evidence attachment path.", 403);
    }
    evidencePaths.push(trimmed);
  }

  const id = crypto.randomUUID();
  const caseReference = `SUP-${id.replaceAll("-", "").slice(0, 6).toUpperCase()}`;
  const nowIso = new Date().toISOString();
  const bookingReference = bookingId ? `BA-${bookingId.slice(-6).toUpperCase()}` : null;

  const waResult = await attemptAdminWhatsAppEscalation({
    caseReference,
    userRole: claims.role,
    bookingReference,
    category,
    summary: message,
    createdAt: nowIso,
  });

  const inserted = await postgrest(
    "SupportTicket",
    "select=*",
    "POST",
    {
      id,
      caseReference,
      userId: claims.userId,
      userRole: claims.role,
      bookingId,
      category,
      paymentReference,
      transactionReference,
      subject,
      message,
      evidencePaths,
      whatsappEscalationStatus: waResult.status,
      whatsappMessageId: waResult.messageId,
      whatsappError: waResult.error,
      whatsappAttemptedAt: nowIso,
      idempotencyKey,
      status: "OPEN",
      createdAt: nowIso,
      updatedAt: nowIso,
    },
  );
  const stored = (inserted.data?.[0] ?? null) as Record<string, unknown> | null;

  await Promise.all([
    postgrest(
      "Notification",
      "select=id",
      "POST",
      {
        id: crypto.randomUUID(),
        userId: claims.userId,
        title: `Support Case Created • ${caseReference}`,
        body: `Your ${categoryTitle} case (${caseReference}) has been submitted for team review.`,
        category: "PAYMENT",
        deepLinkScreen: claims.role === "AGENT" ? "AGENT_PAYMENT_SUPPORT" : "SUPPORT",
        bookingId,
        referenceCode: caseReference,
        eventKey: `SUPPORT_CASE:${id}`,
        isRead: false,
      },
      "resolution=ignore-duplicates,return=minimal",
    ).catch(() => null),
    postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "PAYMENT_SUPPORT_CASE_CREATED",
      entity: "SupportTicket",
      targetType: "SupportTicket",
      targetId: id,
      metadata: {
        caseReference,
        userRole: claims.role,
        category,
        bookingId,
        whatsappEscalationStatus: waResult.status,
      },
    }).catch(() => null),
  ]);

  return {
    ticket: {
      ...(stored ?? {}),
      caseReference,
      bookingReference,
      evidence: await signEvidencePaths(evidencePaths, signStorageObject),
    },
    duplicatePrevented: false,
  };
}

// ---------------------------------------------------------------------------
// Screen 22: Centralized Notifications Centre Handlers
// ---------------------------------------------------------------------------
function inferCategory(row: Record<string, unknown>): string {
  const existing = typeof row.category === "string" && row.category.trim() ? row.category.trim().toUpperCase() : "";
  if (existing && ["BOOKING", "CHAT", "PAYMENT", "ADDITIONAL_WORK", "REWARDS", "ACCOUNT"].includes(existing)) {
    return existing;
  }
  const text = `${String(row.title ?? "")} ${String(row.body ?? "")}`.toLowerCase();
  if (text.includes("chat") || text.includes("message")) return "CHAT";
  if (text.includes("additional") || text.includes("proposal") || text.includes("quote")) return "ADDITIONAL_WORK";
  if (text.includes("reward") || text.includes("points")) return "REWARDS";
  if (text.includes("payment") || text.includes("payout") || text.includes("earning") || text.includes("support case")) return "PAYMENT";
  if (text.includes("profile") || text.includes("verification") || text.includes("account")) return "ACCOUNT";
  return "BOOKING";
}

function inferDeepLink(row: Record<string, unknown>, category: string): string {
  if (typeof row.deepLinkScreen === "string" && row.deepLinkScreen.trim()) {
    return row.deepLinkScreen.trim();
  }
  if (category === "CHAT" && row.bookingId) return "BOOKING_CHAT";
  if (category === "ADDITIONAL_WORK") return "AGENT_ADDITIONAL_WORK";
  if (category === "REWARDS") return "AGENT_REWARDS";
  if (category === "PAYMENT") {
    const t = String(row.title ?? "").toLowerCase();
    return t.includes("support") ? "AGENT_PAYMENT_SUPPORT" : "AGENT_EARNINGS";
  }
  if (category === "ACCOUNT") return "AGENT_PROFILE_SETTINGS";
  if (row.bookingId) return "AGENT_JOB_DETAILS";
  return "AGENT_JOB_REQUESTS";
}

export async function notificationsCenterListHandler(request: Request, claims: BookAmigoClaims) {
  const url = new URL(request.url);
  const filterParam = (url.searchParams.get("category") ?? "ALL").trim().toUpperCase();
  const { page, limit, offset } = pagination(request.url);

  const res = await postgrest(
    "Notification",
    `select=id,title,body,category,deepLinkScreen,bookingId,referenceCode,isRead,createdAt&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc&limit=200`,
  );
  const allRows = ((res.data ?? []) as Array<Record<string, unknown>>).map((row) => {
    const category = inferCategory(row);
    const deepLinkScreen = inferDeepLink(row, category);
    return {
      id: String(row.id),
      title: String(row.title ?? ""),
      body: String(row.body ?? ""),
      category,
      deepLinkScreen,
      bookingId: (row.bookingId as string | null) ?? null,
      referenceCode: (row.referenceCode as string | null) ?? (row.bookingId ? `BA-${String(row.bookingId).slice(-6).toUpperCase()}` : null),
      isRead: row.isRead === true,
      createdAt: String(row.createdAt ?? ""),
    };
  });

  const unreadCount = allRows.filter((n) => !n.isRead).length;
  const filtered = allRows.filter((n) => {
    if (filterParam === "UNREAD") return !n.isRead;
    if (filterParam === "PAYMENTS") return n.category === "PAYMENT";
    if (filterParam === "BOOKINGS") return n.category === "BOOKING";
    if (filterParam !== "ALL" && ["BOOKING", "CHAT", "PAYMENT", "ADDITIONAL_WORK", "REWARDS", "ACCOUNT"].includes(filterParam)) {
      return n.category === filterParam;
    }
    return true;
  });

  return {
    notifications: filtered.slice(offset, offset + limit),
    unreadCount,
    totalCount: allRows.length,
    pagination: { page, limit, total: filtered.length },
  };
}

export async function markAllNotificationsReadHandler(claims: BookAmigoClaims) {
  await postgrest(
    "Notification",
    `userId=eq.${encodeURIComponent(claims.userId)}&isRead=eq.false`,
    "PATCH",
    { isRead: true },
  );
  return { updated: true, unreadCount: 0 };
}

export async function notificationPreferencesExtendedHandler(request: Request, claims: BookAmigoClaims) {
  if (request.method === "GET") {
    const res = await postgrest(
      "NotificationPreference",
      `select=bookingUpdates,chatMessages,rewardUpdates,marketing,preferredLanguage&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    );
    const row = (res.data?.[0] as Record<string, unknown> | undefined) ?? {};
    return {
      preferences: {
        bookingUpdates: row.bookingUpdates !== false,
        chatMessages: row.chatMessages !== false,
        rewardUpdates: row.rewardUpdates !== false,
        marketing: row.marketing === true,
        preferredLanguage: row.preferredLanguage === "te" ? "te" : "en",
      },
    };
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const bookingUpdates = body?.bookingUpdates !== false;
  const chatMessages = body?.chatMessages !== false;
  const rewardUpdates = body?.rewardUpdates !== false;
  const marketing = body?.marketing === true;
  const preferredLanguage = body?.preferredLanguage === "te" ? "te" : "en";
  const now = new Date().toISOString();

  const existing = await postgrest(
    "NotificationPreference",
    `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
  );
  if (existing.data?.length) {
    await postgrest("NotificationPreference", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", {
      bookingUpdates,
      chatMessages,
      rewardUpdates,
      marketing,
      preferredLanguage,
      updatedAt: now,
    });
  } else {
    await postgrest("NotificationPreference", "select=id", "POST", {
      id: crypto.randomUUID(),
      userId: claims.userId,
      bookingUpdates,
      chatMessages,
      rewardUpdates,
      marketing,
      preferredLanguage,
      updatedAt: now,
    });
  }
  if (claims.role === "AGENT") {
    await postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", {
      preferredLanguage,
      updatedAt: now,
    }).catch(() => null);
  }
  return { preferences: { bookingUpdates, chatMessages, rewardUpdates, marketing, preferredLanguage } };
}

// ---------------------------------------------------------------------------
// Screen 23: Agent Profile & Settings Handlers
// ---------------------------------------------------------------------------
export async function agentProfileSettingsHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }

  if (request.method === "PATCH") {
    const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
    if (!body) return errorResponse("VALIDATION_ERROR", "Profile update payload is required.", 400);
    // Reject attempts to alter role, verification status, or contact identity without OTP verification
    const forbiddenFields = ["role", "status", "verificationStatus", "phone", "email", "userId", "id", "firebaseUid"];
    if (forbiddenFields.some((k) => k in body)) {
      return errorResponse("FORBIDDEN", "Role, verification status, and registered mobile/email require verified workflows.", 403);
    }

    const patchProf: Record<string, unknown> = { updatedAt: new Date().toISOString() };
    const patchUser: Record<string, unknown> = { updatedAt: new Date().toISOString() };
    let updateUser = false;

    if ("fullName" in body || "name" in body) {
      const fullName = String(body.fullName ?? body.name ?? "").trim();
      if (!fullName || fullName.length > 100) {
        return errorResponse("VALIDATION_ERROR", "Full name must be between 1 and 100 characters.", 400);
      }
      patchProf.name = fullName;
      patchUser.name = fullName;
      updateUser = true;
    }

    if ("bio" in body) {
      const bio = String(body.bio ?? "").trim();
      if (!bio || bio.length > 500) {
        return errorResponse("VALIDATION_ERROR", "Professional biography must be between 1 and 500 characters.", 400);
      }
      patchProf.bio = bio;
    }

    if ("languages" in body) {
      const langs = Array.isArray(body.languages)
        ? Array.from(new Set(body.languages.filter((x): x is string => typeof x === "string").map((x) => x.trim()).filter(Boolean)))
        : [];
      if (langs.length === 0) {
        return errorResponse("VALIDATION_ERROR", "Select at least one language you speak.", 400);
      }
      patchProf.languages = langs;
    }

    if ("preferredLanguage" in body) {
      const lang = body.preferredLanguage === "te" ? "te" : body.preferredLanguage === "en" ? "en" : null;
      if (!lang) return errorResponse("VALIDATION_ERROR", "Supported app languages are English (en) and Telugu (te).", 400);
      patchProf.preferredLanguage = lang;
      const prefExisting = await postgrest("NotificationPreference", `select=id&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`);
      if (prefExisting.data?.length) {
        await postgrest("NotificationPreference", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { preferredLanguage: lang, updatedAt: new Date().toISOString() });
      } else {
        await postgrest("NotificationPreference", "select=id", "POST", { id: crypto.randomUUID(), userId: claims.userId, preferredLanguage: lang, updatedAt: new Date().toISOString() });
      }
    }

    await Promise.all([
      postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", patchProf),
      updateUser ? postgrest("User", `id=eq.${encodeURIComponent(claims.userId)}`, "PATCH", patchUser) : Promise.resolve(),
      postgrest("AuditLog", "select=id", "POST", {
        id: crypto.randomUUID(),
        actorId: claims.userId,
        action: "AGENT_SETTINGS_UPDATED",
        entity: "AgentProfile",
        targetType: "AgentProfile",
        targetId: claims.userId,
      }).catch(() => null),
    ]);
  }

  const [userRes, profRes, prefRes, legalRes, svcRes] = await Promise.all([
    postgrest("User", `select=id,name,email,phone,firebaseUid,passwordHash,role&id=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest(
      "AgentProfile",
      `select=id,userId,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,coverageRadius,hourlyRateInr,status,verificationStatus,verificationReason,preferredLanguage,payoutVerificationStatus&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    ),
    postgrest("NotificationPreference", `select=bookingUpdates,chatMessages,rewardUpdates,marketing,preferredLanguage&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`),
    postgrest("AgentLegalAcceptance", `select=termsVersion,privacyVersion,acceptedAt&userId=eq.${encodeURIComponent(claims.userId)}&order=acceptedAt.desc&limit=1`),
    postgrest("AgentService", `select=id,isActive,agentId&isActive=eq.true&limit=200`),
  ]);

  const user = userRes.data?.[0] as Record<string, unknown> | undefined;
  const prof = profRes.data?.[0] as Record<string, unknown> | undefined;
  if (!user || !prof) return errorResponse("NOT_FOUND", "Professional profile not found.", 404);

  const agentId = String(prof.id);
  const activeServicesCount = ((svcRes.data ?? []) as Array<Record<string, unknown>>).filter(
    (s) => String(s.agentId ?? "") === agentId && s.isActive === true,
  ).length;

  let profilePhotoUrl: string | null = null;
  if (typeof prof.profilePhotoPath === "string" && prof.profilePhotoPath.trim()) {
    try {
      profilePhotoUrl = (await signStorageObject("sign", "profile-photos", prof.profilePhotoPath.trim(), 600)).signedUrl;
    } catch {
      profilePhotoUrl = null;
    }
  }

  const prefRow = (prefRes.data?.[0] as Record<string, unknown> | undefined) ?? {};
  const legalRow = (legalRes.data?.[0] as Record<string, unknown> | undefined) ?? null;
  const preferredLanguage = prof.preferredLanguage === "te" || prefRow.preferredLanguage === "te" ? "te" : "en";

  return {
    profile: {
      agentId,
      userId: claims.userId,
      agentReference: `BA-AG-${agentId.slice(-6).toUpperCase()}`,
      role: "AGENT",
      fullName: String(prof.name ?? user.name ?? ""),
      maskedPhone: maskPhone(user.phone),
      maskedEmail: maskEmail(user.email),
      mobileVerified: Boolean(user.firebaseUid && user.phone),
      emailVerified: false,
      bio: String(prof.bio ?? ""),
      experienceYears: typeof prof.experienceYears === "number" ? prof.experienceYears : null,
      experienceLabel: (prof.experienceLabel as string | null) ?? null,
      languages: Array.isArray(prof.languages) ? prof.languages : [],
      profilePhotoUrl,
      coverageRadiusKm: typeof prof.coverageRadius === "number" ? prof.coverageRadius : 10,
      activeServicesCount,
      verificationStatus: String(prof.verificationStatus ?? "PENDING"),
      accountStatus: String(prof.status ?? "PENDING"),
      verificationReason: (prof.verificationReason as string | null) ?? null,
      payoutVerificationStatus: String(prof.payoutVerificationStatus ?? "UNCONFIGURED"),
    },
    preferences: {
      preferredLanguage,
      supportedLanguages: [
        { code: "en", label: "English" },
        { code: "te", label: "తెలుగు (Telugu)" },
      ],
      bookingUpdates: prefRow.bookingUpdates !== false,
      chatMessages: prefRow.chatMessages !== false,
      rewardUpdates: prefRow.rewardUpdates !== false,
      marketing: prefRow.marketing === true,
    },
    security: {
      phoneOtpEnabled: Boolean(user.firebaseUid),
      passwordConfigured: Boolean(user.passwordHash),
      roleLockNote: "Role changes and mobile/email identity updates require server verification.",
    },
    legal: {
      termsVersion: (legalRow?.termsVersion as string | null) ?? null,
      privacyVersion: (legalRow?.privacyVersion as string | null) ?? null,
      acceptedAt: (legalRow?.acceptedAt as string | null) ?? null,
    },
    accountDeletion: {
      available: true,
      note: "Account deletion is blocked if active bookings exist and retains financial/audit records under BookAmigo compliance rules.",
    },
  };
}
