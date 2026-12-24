import { errorResponse, pagination } from "./http.ts";
import type { BookAmigoClaims } from "./security.ts";
import { broadcastRealtime, sendFcmToUsers } from "./agentDispatch.ts";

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

function getIstNowDateParts(nowMs = Date.now()) {
  const ist = new Date(nowMs + 330 * 60_000);
  const year = ist.getUTCFullYear();
  const month = ist.getUTCMonth() + 1;
  const day = ist.getUTCDate();
  const dow = ist.getUTCDay(); // 0=Sun..6=Sat
  const iso = `${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
  return { year, month, day, dow, iso };
}

function istDateBoundsIso(startDateIso: string, endDateIso: string) {
  return {
    startIso: new Date(`${startDateIso}T00:00:00+05:30`).toISOString(),
    endExclusiveIso: new Date(new Date(`${endDateIso}T00:00:00+05:30`).getTime() + 86_400_000).toISOString(),
  };
}

function getIstPeriodBounds(periodRaw: string, fromParam: string | null, toParam: string | null) {
  const period = periodRaw.trim().toUpperCase() || "ALL";
  const now = getIstNowDateParts();
  const todayStart = new Date(`${now.iso}T00:00:00+05:30`).getTime();
  const mondayOffset = now.dow === 0 ? 6 : now.dow - 1;
  const weekStartDate = new Date(todayStart - mondayOffset * 86_400_000 + 330 * 60_000);
  const weekStartIso = `${weekStartDate.getUTCFullYear()}-${String(weekStartDate.getUTCMonth() + 1).padStart(2, "0")}-${String(weekStartDate.getUTCDate()).padStart(2, "0")}`;
  const monthStartIso = `${now.year}-${String(now.month).padStart(2, "0")}-01`;

  if (period === "TODAY") {
    const b = istDateBoundsIso(now.iso, now.iso);
    return { period: "TODAY", label: `Today (${now.iso})`, ...b };
  }
  if (period === "THIS_WEEK") {
    const b = istDateBoundsIso(weekStartIso, now.iso);
    return { period: "THIS_WEEK", label: `This Week (${weekStartIso} to ${now.iso})`, ...b };
  }
  if (period === "THIS_MONTH") {
    const b = istDateBoundsIso(monthStartIso, now.iso);
    return { period: "THIS_MONTH", label: `This Month (${monthStartIso} to ${now.iso})`, ...b };
  }
  if (period === "PREVIOUS_MONTH") {
    const prevYear = now.month === 1 ? now.year - 1 : now.year;
    const prevMonth = now.month === 1 ? 12 : now.month - 1;
    const lastDay = new Date(Date.UTC(now.year, now.month - 1, 0)).getUTCDate();
    const startDate = `${prevYear}-${String(prevMonth).padStart(2, "0")}-01`;
    const endDate = `${prevYear}-${String(prevMonth).padStart(2, "0")}-${String(lastDay).padStart(2, "0")}`;
    const b = istDateBoundsIso(startDate, endDate);
    return { period: "PREVIOUS_MONTH", label: `Previous Month (${startDate} to ${endDate})`, ...b };
  }
  if (period === "CUSTOM") {
    if (!fromParam || !toParam || !/^\d{4}-\d{2}-\d{2}$/.test(fromParam) || !/^\d{4}-\d{2}-\d{2}$/.test(toParam) || toParam < fromParam) {
      return null;
    }
    const b = istDateBoundsIso(fromParam, toParam);
    return { period: "CUSTOM", label: `${fromParam} to ${toParam}`, ...b };
  }
  return { period: "ALL", label: "All Time", startIso: null, endExclusiveIso: null };
}

function maskPayoutAccountDisplay(account: string | null | undefined, storedMask?: string | null): string | null {
  if (storedMask && storedMask.trim()) return storedMask.trim();
  if (!account || !account.trim()) return null;
  return `****${account.trim().slice(-4)}`;
}

async function resolveAgentForUser(userId: string) {
  const res = await postgrest(
    "AgentProfile",
    `select=id,userId,name,status,verificationStatus,payoutAccount,payoutAccountType,payoutAccountMask,payoutVerificationStatus&userId=eq.${encodeURIComponent(userId)}&limit=1`,
  );
  return (res.data?.[0] as Record<string, unknown> | undefined) ?? null;
}

// ---------------------------------------------------------------------------
// Screen 18: Earnings & Payouts Handlers
// ---------------------------------------------------------------------------
export async function agentEarningsOverviewHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const prof = await resolveAgentForUser(claims.userId);
  const agentId = prof?.id as string | undefined;
  if (!agentId) {
    return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  }

  const url = new URL(request.url);
  const periodParam = url.searchParams.get("period") ?? "ALL";
  const fromParam = url.searchParams.get("from");
  const toParam = url.searchParams.get("to");
  const bounds = getIstPeriodBounds(periodParam, fromParam, toParam);
  if (!bounds) {
    return errorResponse("VALIDATION_ERROR", "Custom date range requires valid YYYY-MM-DD from and to dates.", 400);
  }

  const { page, limit, offset } = pagination(request.url);

  const [ledgerRes, payoutsRes, completedBookingsRes] = await Promise.all([
    postgrest(
      "AgentEarningEntry",
      `select=id,bookingId,additionalWorkId,entryType,referenceCode,serviceName,customerDisplayName,grossAmountPaise,platformFeePaise,netEarningPaise,currency,status,note,eventKey,earnedAt&agentId=eq.${encodeURIComponent(agentId)}&order=earnedAt.desc&limit=500`,
    ),
    postgrest(
      "Payout",
      `select=id,amount,status,reference,method,maskedDestination,failureReason,initiatedAt,completedAt,createdAt,updatedAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=200`,
    ),
    postgrest(
      "Booking",
      `select=id,totalAmount,scheduledAt,updatedAt,service:Service(name),customer:User!Booking_customerId_fkey(name)&agentId=eq.${encodeURIComponent(agentId)}&status=eq.COMPLETED&order=updatedAt.desc&limit=200`,
    ),
  ]);

  const entries = (ledgerRes.data ?? []) as Array<Record<string, unknown>>;
  const existingKeys = new Set(entries.map((e) => String(e.eventKey ?? "")));

  // Idempotently ensure completed bookings are visible even if a booking completed prior to trigger setup
  for (const b of (completedBookingsRes.data ?? []) as Array<Record<string, unknown>>) {
    const bid = String(b.id ?? "");
    const eventKey = `BOOKING:${bid}`;
    if (!bid || existingKeys.has(eventKey)) continue;
    const svcName = String(((b.service as Record<string, unknown> | null)?.name) ?? "Home Service");
    const custName = String(((b.customer as Record<string, unknown> | null)?.name) ?? "Customer");
    const amt = Number(b.totalAmount ?? 0);
    const earnedAt = String(b.updatedAt ?? b.scheduledAt ?? new Date().toISOString());
    try {
      const inserted = await postgrest(
        "AgentEarningEntry",
        "select=id,bookingId,additionalWorkId,entryType,referenceCode,serviceName,customerDisplayName,grossAmountPaise,platformFeePaise,netEarningPaise,currency,status,note,eventKey,earnedAt",
        "POST",
        {
          id: crypto.randomUUID(),
          agentId,
          bookingId: bid,
          entryType: "BOOKING_EARNING",
          referenceCode: `BA-${bid.slice(-6).toUpperCase()}`,
          serviceName: svcName,
          customerDisplayName: custName,
          grossAmountPaise: amt,
          platformFeePaise: null,
          netEarningPaise: amt,
          currency: "INR",
          status: "PENDING_REVIEW",
          note: "Completed job recorded; awaiting manager review & bank payout",
          eventKey,
          earnedAt,
        },
      );
      if (inserted.data?.[0]) entries.unshift(inserted.data[0]);
      existingKeys.add(eventKey);
    } catch {
      // ignore race if trigger inserted concurrently
    }
  }

  entries.sort((a, b) => new Date(String(b.earnedAt ?? "")).getTime() - new Date(String(a.earnedAt ?? "")).getTime());

  const todayBounds = getIstPeriodBounds("TODAY", null, null)!;
  const weekBounds = getIstPeriodBounds("THIS_WEEK", null, null)!;
  const monthBounds = getIstPeriodBounds("THIS_MONTH", null, null)!;

  const inRange = (iso: string, startIso: string | null, endIso: string | null) => {
    if (!startIso || !endIso) return true;
    const ms = new Date(iso).getTime();
    return Number.isFinite(ms) && ms >= new Date(startIso).getTime() && ms < new Date(endIso).getTime();
  };

  const activeEntries = entries.filter((e) => String(e.status) !== "REVERSED");
  const totalEarningsPaise = activeEntries.reduce((s, e) => s + Number(e.netEarningPaise ?? 0), 0);
  const todayEarningsPaise = activeEntries
    .filter((e) => inRange(String(e.earnedAt ?? ""), todayBounds.startIso, todayBounds.endExclusiveIso))
    .reduce((s, e) => s + Number(e.netEarningPaise ?? 0), 0);
  const weekEarningsPaise = activeEntries
    .filter((e) => inRange(String(e.earnedAt ?? ""), weekBounds.startIso, weekBounds.endExclusiveIso))
    .reduce((s, e) => s + Number(e.netEarningPaise ?? 0), 0);
  const monthEarningsPaise = activeEntries
    .filter((e) => inRange(String(e.earnedAt ?? ""), monthBounds.startIso, monthBounds.endExclusiveIso))
    .reduce((s, e) => s + Number(e.netEarningPaise ?? 0), 0);

  const filteredTransactions = entries.filter((e) =>
    inRange(String(e.earnedAt ?? ""), bounds.startIso, bounds.endExclusiveIso)
  );
  const periodEarningsPaise = filteredTransactions
    .filter((e) => String(e.status) !== "REVERSED")
    .reduce((s, e) => s + Number(e.netEarningPaise ?? 0), 0);
  const periodCompletedJobsCount = filteredTransactions.filter(
    (e) => String(e.entryType) === "BOOKING_EARNING" && String(e.status) !== "REVERSED",
  ).length;
  const completedJobsCount = activeEntries.filter((e) => String(e.entryType) === "BOOKING_EARNING").length;

  const payouts = (payoutsRes.data ?? []) as Array<Record<string, unknown>>;
  const paidPaise = payouts
    .filter((p) => String(p.status) === "PAID")
    .reduce((s, p) => s + Number(p.amount ?? 0), 0);
  const processingPayoutPaise = payouts
    .filter((p) => ["PENDING", "PROCESSING"].includes(String(p.status)))
    .reduce((s, p) => s + Number(p.amount ?? 0), 0);
  const pendingReviewPaise = Math.max(processingPayoutPaise, Math.max(0, totalEarningsPaise - paidPaise));

  const pagedTransactions = filteredTransactions.slice(offset, offset + limit);

  const rawAcc = prof.payoutAccount as string | null | undefined;
  const accountType = typeof prof.payoutAccountType === "string" && prof.payoutAccountType
    ? prof.payoutAccountType
    : rawAcc?.startsWith("BANK:")
    ? "BANK"
    : rawAcc?.startsWith("UPI:")
    ? "UPI"
    : null;
  const maskedDest = maskPayoutAccountDisplay(rawAcc, prof.payoutAccountMask as string | null | undefined);

  return {
    summary: {
      totalEarningsPaise,
      todayEarningsPaise,
      weekEarningsPaise,
      monthEarningsPaise,
      periodEarningsPaise,
      periodCompletedJobsCount,
      completedJobsCount,
      pendingReviewPaise,
      processingPayoutPaise,
      paidOutPaise: paidPaise,
      currency: "INR",
      commissionConfigured: false,
      settlementMode: "MANAGER_REVIEW_TENURE_BANK",
      policyNote: "BookAmigo charges 0% commission on provider payouts (the 15% platform fee is charged to customers). Eligible completed bookings are settled every Saturday to your registered bank account or UPI.",
    },
    filter: {
      period: bounds.period,
      label: bounds.label,
      startIso: bounds.startIso,
      endExclusiveIso: bounds.endExclusiveIso,
    },
    totals: {
      payoutCount: payouts.length,
      totalAmount: paidPaise + processingPayoutPaise,
      totalPaise: totalEarningsPaise,
      paidPaise,
      pendingPaise: pendingReviewPaise,
    },
    transactions: pagedTransactions,
    payouts: payouts.map((p) => ({
      id: String(p.id),
      amount: Number(p.amount ?? 0),
      status: String(p.status ?? "PENDING"),
      reference: (p.reference as string | null) ?? null,
      method: (p.method as string | null) ?? accountType ?? "BANK",
      maskedDestination: maskPayoutAccountDisplay(null, p.maskedDestination as string | null) ?? maskedDest,
      failureReason: (p.failureReason as string | null) ?? null,
      initiatedAt: String(p.initiatedAt ?? p.createdAt ?? ""),
      completedAt: (p.completedAt as string | null) ?? (String(p.status) === "PAID" ? String(p.updatedAt ?? "") : null),
      createdAt: String(p.createdAt ?? ""),
      updatedAt: String(p.updatedAt ?? ""),
    })),
    payoutDetails: {
      configured: Boolean(maskedDest),
      type: accountType,
      maskedDisplay: maskedDest,
      verificationStatus: String(prof.payoutVerificationStatus ?? (maskedDest ? "PENDING_VERIFICATION" : "UNCONFIGURED")),
      providerNote: "Manager-verified disbursement. Automated bank verification requires payment-gateway payout credentials.",
    },
    pagination: {
      page,
      limit,
      total: filteredTransactions.length,
    },
  };
}

export async function agentPayoutMethodEnhancedHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const prof = await resolveAgentForUser(claims.userId);
  if (!prof) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);

  const existingRaw = prof.payoutAccount as string | null | undefined;
  const existingMask = maskPayoutAccountDisplay(existingRaw, prof.payoutAccountMask as string | null | undefined);
  const existingType = typeof prof.payoutAccountType === "string" && prof.payoutAccountType
    ? prof.payoutAccountType
    : existingRaw?.startsWith("BANK:")
    ? "BANK"
    : existingRaw?.startsWith("UPI:")
    ? "UPI"
    : null;

  if (request.method === "GET") {
    return {
      payoutMethod: existingMask,
      type: existingType,
      verificationStatus: String(prof.payoutVerificationStatus ?? (existingMask ? "PENDING_VERIFICATION" : "UNCONFIGURED")),
      providerNote: "Your manager reviews completed work before transferring earnings within your payout tenure.",
    };
  }

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const type = typeof body?.type === "string" ? body.type.trim().toUpperCase() : "";
  const nowIso = new Date().toISOString();

  if (type === "UPI") {
    const upiId = typeof body?.upiId === "string" ? body.upiId.trim() : "";
    if (!/^[\w.-]{2,64}@[a-zA-Z0-9.-]{2,64}$/.test(upiId)) {
      return errorResponse("VALIDATION_ERROR", "Enter a valid UPI ID (for example name@bank).", 400);
    }
    const mask = `****${upiId.slice(-4)}`;
    await postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", {
      payoutAccount: `UPI:${mask}`,
      payoutAccountType: "UPI",
      payoutAccountMask: mask,
      payoutVerificationStatus: "PENDING_VERIFICATION",
      updatedAt: nowIso,
    });
    await postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "AGENT_PAYOUT_METHOD_UPDATED",
      entity: "AgentProfile",
      targetType: "AgentProfile",
      targetId: String(prof.id),
      metadata: { type: "UPI", mask },
    }).catch(() => null);
    return {
      updated: true,
      payoutMethod: mask,
      type: "UPI",
      verificationStatus: "PENDING_VERIFICATION",
      providerNote: "Masked UPI destination saved for manager payout review.",
    };
  }

  if (type === "BANK") {
    const holderName = typeof body?.accountHolderName === "string" ? body.accountHolderName.trim() : "";
    const bankName = typeof body?.bankName === "string" ? body.bankName.trim() : "";
    const accountNumber = typeof body?.accountNumber === "string" ? body.accountNumber.replace(/\s+/g, "") : "";
    const ifsc = typeof body?.ifsc === "string" ? body.ifsc.trim().toUpperCase() : "";
    if (!holderName || holderName.length > 80) {
      return errorResponse("VALIDATION_ERROR", "Account holder name is required.", 400);
    }
    if (!bankName || bankName.length > 80) {
      return errorResponse("VALIDATION_ERROR", "Bank name is required.", 400);
    }
    if (!/^\d{9,18}$/.test(accountNumber)) {
      return errorResponse("VALIDATION_ERROR", "Bank account number must be 9 to 18 digits.", 400);
    }
    if (!/^[A-Z]{4}0[A-Z0-9]{6}$/.test(ifsc)) {
      return errorResponse("VALIDATION_ERROR", "Enter a valid 11-character IFSC code.", 400);
    }
    const last4 = accountNumber.slice(-4);
    const mask = `${bankName} • ****${last4} (${ifsc})`;
    // Never persist full plaintext bank account number in DB or logs
    await postgrest("AgentProfile", `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", {
      payoutAccount: `BANK:${bankName}:${ifsc}:****${last4}`,
      payoutAccountType: "BANK",
      payoutAccountMask: mask,
      payoutVerificationStatus: "PENDING_VERIFICATION",
      updatedAt: nowIso,
    });
    await postgrest("AuditLog", "select=id", "POST", {
      id: crypto.randomUUID(),
      actorId: claims.userId,
      action: "AGENT_PAYOUT_METHOD_UPDATED",
      entity: "AgentProfile",
      targetType: "AgentProfile",
      targetId: String(prof.id),
      metadata: { type: "BANK", ifsc, last4 },
    }).catch(() => null);
    return {
      updated: true,
      payoutMethod: mask,
      type: "BANK",
      verificationStatus: "PENDING_VERIFICATION",
      providerNote: "Bank details stored masked for manager verification. Automated verification requires payout-provider credentials.",
    };
  }

  return errorResponse("VALIDATION_ERROR", "Supported payout method types are UPI or BANK.", 400);
}

// ---------------------------------------------------------------------------
// Screen 19: Professional Rewards Handlers
// ---------------------------------------------------------------------------
export async function evaluateRewardsForCompletedBooking(bookingId: string) {
  const bRes = await postgrest(
    "Booking",
    `select=id,agentId,status,updatedAt&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const booking = bRes.data?.[0] as Record<string, unknown> | undefined;
  if (!booking?.agentId || booking.status !== "COMPLETED") return;

  const programsRes = await postgrest(
    "RewardProgram",
    `select=id,code,title,category,pointsValue,startsAt,endsAt,status&status=eq.ACTIVE&category=eq.COMPLETION`,
  ).catch(() => ({ data: [] }));
  const nowMs = Date.now();
  for (const prog of (programsRes.data ?? []) as Array<Record<string, unknown>>) {
    if (prog.startsAt && new Date(String(prog.startsAt)).getTime() > nowMs) continue;
    if (prog.endsAt && new Date(String(prog.endsAt)).getTime() < nowMs) continue;
    const pts = Number(prog.pointsValue ?? 0);
    if (pts <= 0) continue;
    const eventKey = `PROG:${String(prog.id)}:BOOKING:${bookingId}`;
    await postgrest(
      "AgentRewardEntry",
      "select=id",
      "POST",
      {
        id: crypto.randomUUID(),
        agentId: String(booking.agentId),
        programId: String(prog.id),
        bookingId,
        referenceCode: `RW-${bookingId.slice(-6).toUpperCase()}`,
        title: String(prog.title ?? "Completion Reward"),
        rewardType: "EARNED",
        pointsDelta: pts,
        status: "CREDITED",
        reason: `Completed booking BA-${bookingId.slice(-6).toUpperCase()}`,
        eventKey,
      },
      "resolution=ignore-duplicates,return=minimal",
    ).catch(() => null);
  }
}

export async function agentRewardsHandler(request: Request, claims: BookAmigoClaims) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const prof = await resolveAgentForUser(claims.userId);
  const agentId = prof?.id as string | undefined;
  if (!agentId) {
    return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);
  }

  const { page, limit, offset } = pagination(request.url);
  const [programsRes, ledgerRes] = await Promise.all([
    postgrest(
      "RewardProgram",
      `select=id,code,title,description,category,pointsValue,eligibilityCriteria,targetCount,startsAt,endsAt,status,isRedemptionEnabled&order=createdAt.desc&limit=100`,
    ),
    postgrest(
      "AgentRewardEntry",
      `select=id,programId,bookingId,referenceCode,title,rewardType,pointsDelta,status,reason,expiresAt,createdByAdminId,createdAt&agentId=eq.${encodeURIComponent(agentId)}&order=createdAt.desc&limit=500`,
    ),
  ]);

  const programs = (programsRes.data ?? []) as Array<Record<string, unknown>>;
  const entries = (ledgerRes.data ?? []) as Array<Record<string, unknown>>;

  let earnedPoints = 0;
  let redeemedPoints = 0;
  let expiredPoints = 0;
  let reversedPoints = 0;
  let availablePoints = 0;
  const countByProgram: Record<string, number> = {};

  for (const e of entries) {
    const delta = Number(e.pointsDelta ?? 0);
    const type = String(e.rewardType ?? "EARNED");
    const status = String(e.status ?? "CREDITED");
    if (e.programId && status === "CREDITED") {
      const pid = String(e.programId);
      countByProgram[pid] = (countByProgram[pid] ?? 0) + 1;
    }
    if (status === "EXPIRED" || type === "EXPIRED") {
      expiredPoints += Math.abs(delta);
    } else if (status === "REVERSED" || type === "REVERSAL") {
      reversedPoints += Math.abs(delta);
    } else if (type === "REDEEMED") {
      redeemedPoints += Math.abs(delta);
    } else if (delta > 0 && status === "CREDITED") {
      earnedPoints += delta;
    }
    availablePoints += delta;
  }
  availablePoints = Math.max(0, availablePoints);

  const enrichedPrograms = programs.map((p) => {
    const pid = String(p.id);
    const creditedCount = countByProgram[pid] ?? 0;
    const target = typeof p.targetCount === "number" ? p.targetCount : null;
    const completed = target !== null ? creditedCount >= target : creditedCount > 0;
    return {
      id: pid,
      code: String(p.code ?? ""),
      title: String(p.title ?? ""),
      description: String(p.description ?? ""),
      category: String(p.category ?? "PERFORMANCE"),
      pointsValue: Number(p.pointsValue ?? 0),
      eligibilityCriteria: String(p.eligibilityCriteria ?? ""),
      targetCount: target,
      currentCount: creditedCount > 0 ? creditedCount : null,
      startsAt: (p.startsAt as string | null) ?? null,
      endsAt: (p.endsAt as string | null) ?? null,
      status: completed ? "COMPLETED" : String(p.status ?? "ACTIVE"),
      isRedemptionEnabled: Boolean(p.isRedemptionEnabled),
    };
  });

  const activeProgramsCount = enrichedPrograms.filter((p) => p.status === "ACTIVE").length;
  const completedProgramsCount = enrichedPrograms.filter((p) => p.status === "COMPLETED").length;
  const redemptionAvailable = enrichedPrograms.some((p) => p.isRedemptionEnabled);

  return {
    summary: {
      totalEarnedPoints: earnedPoints,
      availablePoints,
      redeemedPoints,
      expiredPoints,
      reversedPoints,
      activeProgramsCount,
      completedProgramsCount,
      tier: null,
      redemptionAvailable,
      policyNote: redemptionAvailable
        ? "Redemption follows approved BookAmigo reward policy."
        : "Reward formulas & point redemption conversions await final client policy approval.",
    },
    programs: enrichedPrograms,
    ledger: entries.slice(offset, offset + limit),
    pagination: {
      page,
      limit,
      total: entries.length,
    },
  };
}

// ---------------------------------------------------------------------------
// Screen 20: Additional Work Management Handlers (Agent + Customer + Payment)
// ---------------------------------------------------------------------------
async function signEvidencePaths(
  paths: unknown,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  const list = Array.isArray(paths) ? paths.filter((p): p is string => typeof p === "string" && p.trim().length > 0) : [];
  const results = await Promise.all(
    list.map(async (path) => {
      try {
        const signed = await signStorageObject("sign", "verification-docs", path.trim(), 600);
        return { path: path.trim(), url: signed.signedUrl };
      } catch {
        return { path: path.trim(), url: null };
      }
    }),
  );
  return results;
}

function mapAdditionalWorkItem(
  row: Record<string, unknown>,
  evidence: Array<{ path: string; url: string | null }>,
) {
  const booking = (row.booking ?? null) as Record<string, unknown> | null;
  const service = (booking?.service ?? null) as Record<string, unknown> | null;
  const customer = (booking?.customer ?? null) as Record<string, unknown> | null;
  const bid = String(row.bookingId ?? "");
  return {
    id: String(row.id),
    bookingId: bid,
    bookingReference: `BA-${bid.slice(-6).toUpperCase()}`,
    bookingStatus: String(booking?.status ?? ""),
    serviceName: String(service?.name ?? "Home Service"),
    customerDisplayName: String(customer?.name ?? "Customer"),
    initiatedBy: String(row.initiatedBy ?? "AGENT"),
    title: String(row.title ?? "Additional Service Work"),
    description: String(row.description ?? ""),
    reason: (row.reason as string | null) ?? null,
    preferredTiming: (row.preferredTiming as string | null) ?? null,
    originalBookingAmountPaise: Number(row.originalBookingAmountPaise ?? 0),
    proposedPricePaise: typeof row.proposedPricePaise === "number" ? row.proposedPricePaise : null,
    proposedDurationMins: typeof row.proposedDurationMins === "number" ? row.proposedDurationMins : null,
    revisedTotalPaise: Number(row.revisedTotalPaise ?? 0),
    evidence,
    status: String(row.status ?? "SUBMITTED"),
    customerDecisionNote: (row.customerDecisionNote as string | null) ?? null,
    decidedAt: (row.decidedAt as string | null) ?? null,
    paymentStatus: String(row.paymentStatus ?? "NOT_REQUIRED"),
    paymentOrderId: (row.paymentOrderId as string | null) ?? null,
    paymentId: (row.paymentId as string | null) ?? null,
    createdAt: String(row.createdAt ?? ""),
    updatedAt: String(row.updatedAt ?? ""),
  };
}

export async function agentAdditionalWorkListHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const prof = await resolveAgentForUser(claims.userId);
  const agentId = prof?.id as string | undefined;
  if (!agentId) return errorResponse("FORBIDDEN", "Professional profile is unavailable.", 403);

  const url = new URL(request.url);
  const bookingIdFilter = url.searchParams.get("bookingId")?.trim();
  const statusFilter = url.searchParams.get("status")?.trim()?.toUpperCase();

  const filters = [
    `select=*,booking:Booking(id,status,totalAmount,scheduledAt,service:Service(name),customer:User!Booking_customerId_fkey(name))`,
    `agentId=eq.${encodeURIComponent(agentId)}`,
    `order=createdAt.desc`,
    `limit=100`,
  ];
  if (bookingIdFilter) filters.push(`bookingId=eq.${encodeURIComponent(bookingIdFilter)}`);
  if (statusFilter) filters.push(`status=eq.${encodeURIComponent(statusFilter)}`);

  const [itemsRes, activeBookingsRes] = await Promise.all([
    postgrest("AdditionalWorkItem", filters.join("&")),
    postgrest(
      "Booking",
      `select=id,status,totalAmount,scheduledAt,service:Service(name),customer:User!Booking_customerId_fkey(name)&agentId=eq.${encodeURIComponent(agentId)}&status=in.(ACCEPTED,CONFIRMED,ASSIGNED,ON_THE_WAY,ARRIVED,IN_PROGRESS)&order=scheduledAt.asc&limit=50`,
    ),
  ]);

  const rows = (itemsRes.data ?? []) as Array<Record<string, unknown>>;
  const mapped = await Promise.all(
    rows.map(async (row) => mapAdditionalWorkItem(row, await signEvidencePaths(row.evidencePaths, signStorageObject))),
  );

  const eligibleBookings = ((activeBookingsRes.data ?? []) as Array<Record<string, unknown>>).map((b) => ({
    bookingId: String(b.id),
    reference: `BA-${String(b.id).slice(-6).toUpperCase()}`,
    status: String(b.status),
    serviceName: String(((b.service as Record<string, unknown> | null)?.name) ?? "Home Service"),
    customerDisplayName: String(((b.customer as Record<string, unknown> | null)?.name) ?? "Customer"),
    originalAmountPaise: Number(b.totalAmount ?? 0),
    scheduledAt: String(b.scheduledAt ?? ""),
  }));

  return {
    customerRequests: mapped.filter((item) => item.initiatedBy === "CUSTOMER"),
    agentProposals: mapped.filter((item) => item.initiatedBy === "AGENT"),
    items: mapped,
    eligibleBookings,
  };
}

export async function createEvidenceUploadUrlHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const bookingId = typeof body?.bookingId === "string" ? body.bookingId.trim() : "";
  const fileName = typeof body?.fileName === "string" ? body.fileName.trim() : "";
  const mimeType = typeof body?.mimeType === "string" ? body.mimeType.trim().toLowerCase() : "";
  const sizeBytes = typeof body?.sizeBytes === "number" ? body.sizeBytes : 0;

  if (!bookingId) return errorResponse("VALIDATION_ERROR", "bookingId is required.", 400);
  if (!fileName || fileName.length > 128 || !/^[a-zA-Z0-9._-]+$/.test(fileName)) {
    return errorResponse("VALIDATION_ERROR", "Valid file name is required.", 400);
  }
  if (!["image/jpeg", "image/png", "image/webp"].includes(mimeType)) {
    return errorResponse("VALIDATION_ERROR", "Evidence photo must be JPEG, PNG, or WEBP.", 400);
  }
  if (!Number.isInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > 5 * 1024 * 1024) {
    return errorResponse("VALIDATION_ERROR", "Evidence photo must be between 1 byte and 5 MB.", 400);
  }

  const bookingRes = await postgrest(
    "Booking",
    `select=id,customerId,agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const b = bookingRes.data?.[0] as { id?: string; customerId?: string; agent?: { userId?: string } } | undefined;
  if (!b || (b.customerId !== claims.userId && b.agent?.userId !== claims.userId)) {
    return errorResponse("FORBIDDEN", "You do not have permission to upload evidence for this booking.", 403);
  }

  const objectPath = `additional-work/${bookingId}/${claims.userId}/${Date.now()}-${fileName}`;
  return await signStorageObject("upload/sign", "verification-docs", objectPath, 300);
}

function mapAdditionalWorkError(err: unknown) {
  const msg = err instanceof Error ? err.message : "";
  if (msg.includes("FORBIDDEN_")) return errorResponse("FORBIDDEN", "You do not have permission for this booking.", 403);
  if (msg.includes("BOOKING_NOT_FOUND") || msg.includes("PROPOSAL_NOT_FOUND")) return errorResponse("NOT_FOUND", "Booking or additional-work request was not found.", 404);
  if (msg.includes("BOOKING_NOT_ELIGIBLE")) return errorResponse("CONFLICT", "Additional work can only be proposed while the job is active.", 409);
  if (msg.includes("INVALID_PROPOSAL_STATE") || msg.includes("PROPOSAL_NOT_AWAITING_APPROVAL")) return errorResponse("CONFLICT", "This proposal is no longer waiting for a decision.", 409);
  if (msg.includes("DESCRIPTION_REQUIRED")) return errorResponse("VALIDATION_ERROR", "Describe the additional work required.", 400);
  if (msg.includes("PRICE_REQUIRED") || msg.includes("INVALID_PRICE")) return errorResponse("VALIDATION_ERROR", "Enter a valid positive amount.", 400);
  if (msg.includes("INVALID_DURATION")) return errorResponse("VALIDATION_ERROR", "Duration must be between 15 and 480 minutes.", 400);
  return errorResponse("ADDITIONAL_WORK_FAILED", "Could not process the additional-work request right now.", 409);
}

function validateEvidencePaths(rawPaths: unknown, bookingId: string, actorUserId: string): string[] | Response {
  if (rawPaths === undefined || rawPaths === null) return [];
  if (!Array.isArray(rawPaths)) return errorResponse("VALIDATION_ERROR", "Invalid evidence paths.", 400);
  const clean: string[] = [];
  for (const p of rawPaths.slice(0, 5)) {
    if (typeof p !== "string") continue;
    const trimmed = p.trim();
    if (!trimmed) continue;
    if (!trimmed.startsWith(`additional-work/${bookingId}/${actorUserId}/`) || trimmed.includes("..")) {
      return errorResponse("FORBIDDEN", "Invalid evidence ownership path.", 403);
    }
    clean.push(trimmed);
  }
  return clean;
}

export async function createAgentAdditionalWorkProposalHandler(
  request: Request,
  claims: BookAmigoClaims,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const bookingId = typeof body?.bookingId === "string" ? body.bookingId.trim() : "";
  const title = typeof body?.title === "string" ? body.title.trim().slice(0, 120) : "Additional Service Work";
  const description = typeof body?.description === "string" ? body.description.trim().slice(0, 1500) : "";
  const reason = typeof body?.reason === "string" ? body.reason.trim().slice(0, 800) : "";
  const proposedPricePaise = typeof body?.proposedPricePaise === "number"
    ? Math.trunc(body.proposedPricePaise)
    : typeof body?.proposedPriceInr === "number"
    ? Math.trunc(body.proposedPriceInr * 100)
    : 0;
  const proposedDurationMins = typeof body?.proposedDurationMins === "number"
    ? Math.trunc(body.proposedDurationMins)
    : null;
  const idempotencyKey = typeof body?.idempotencyKey === "string" ? body.idempotencyKey.trim().slice(0, 80) : null;

  if (!bookingId || !description || !reason || proposedPricePaise <= 0) {
    return errorResponse("VALIDATION_ERROR", "Booking, description, reason, and valid positive price are required.", 400);
  }
  const cleanEvidence = validateEvidencePaths(body?.evidencePaths, bookingId, claims.userId);
  if (cleanEvidence instanceof Response) return cleanEvidence;

  try {
    const item = (await rpc("bookamigo_create_additional_work", {
      p_actor_user_id: claims.userId,
      p_booking_id: bookingId,
      p_initiated_by: "AGENT",
      p_title: title || "Additional Service Work",
      p_description: description,
      p_reason: reason,
      p_preferred_timing: null,
      p_proposed_price_paise: proposedPricePaise,
      p_proposed_duration_mins: proposedDurationMins,
      p_evidence_paths: cleanEvidence,
      p_idempotency_key: idempotencyKey,
    })) as Record<string, unknown>;

    const customerId = String(item.customerId ?? "");
    const ref = `BA-${bookingId.slice(-6).toUpperCase()}`;
    await Promise.all([
      broadcastRealtime(`booking:${bookingId}`, "additional_work.updated", { itemId: item.id, status: item.status }),
      customerId
        ? broadcastRealtime(`customer:${customerId}`, "additional_work.updated", { bookingId, itemId: item.id, status: item.status })
        : Promise.resolve(),
      customerId
        ? postgrest("Notification", "select=id", "POST", {
            id: crypto.randomUUID(),
            userId: customerId,
            title: `Additional Work Proposal • ${ref}`,
            body: `Your service professional proposed additional work (₹${Math.round(proposedPricePaise / 100)}). Review & approve in BookAmigo.`,
            isRead: false,
          }).catch(() => null)
        : Promise.resolve(),
      customerId
        ? sendFcmToUsers(
            [customerId],
            `Additional Work Proposal • ${ref}`,
            `Review and approve the ₹${Math.round(proposedPricePaise / 100)} proposal before work begins.`,
            { bookingId, itemId: String(item.id), type: "ADDITIONAL_WORK_PROPOSAL", openScreen: "CUSTOMER_BOOKINGS" },
          )
        : Promise.resolve(),
    ]);

    return { item: mapAdditionalWorkItem(item, await signEvidencePaths(item.evidencePaths, signStorageObject)) };
  } catch (err) {
    return mapAdditionalWorkError(err);
  }
}

export async function agentQuoteAdditionalWorkHandler(
  request: Request,
  claims: BookAmigoClaims,
  itemId: string,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "AGENT") {
    return errorResponse("FORBIDDEN", "Professional access is required.", 403);
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const proposedPricePaise = typeof body?.proposedPricePaise === "number"
    ? Math.trunc(body.proposedPricePaise)
    : typeof body?.proposedPriceInr === "number"
    ? Math.trunc(body.proposedPriceInr * 100)
    : 0;
  const proposedDurationMins = typeof body?.proposedDurationMins === "number"
    ? Math.trunc(body.proposedDurationMins)
    : null;
  const reason = typeof body?.reason === "string" ? body.reason.trim().slice(0, 800) : null;
  if (proposedPricePaise <= 0) {
    return errorResponse("VALIDATION_ERROR", "Valid positive quotation amount is required.", 400);
  }

  try {
    const item = (await rpc("bookamigo_agent_quote_additional_work", {
      p_agent_user_id: claims.userId,
      p_item_id: itemId,
      p_proposed_price_paise: proposedPricePaise,
      p_proposed_duration_mins: proposedDurationMins,
      p_reason: reason,
      p_evidence_paths: [],
    })) as Record<string, unknown>;

    const bookingId = String(item.bookingId ?? "");
    const customerId = String(item.customerId ?? "");
    const ref = `BA-${bookingId.slice(-6).toUpperCase()}`;
    await Promise.all([
      broadcastRealtime(`booking:${bookingId}`, "additional_work.updated", { itemId: item.id, status: item.status }),
      customerId
        ? broadcastRealtime(`customer:${customerId}`, "additional_work.updated", { bookingId, itemId: item.id, status: item.status })
        : Promise.resolve(),
      customerId
        ? postgrest("Notification", "select=id", "POST", {
            id: crypto.randomUUID(),
            userId: customerId,
            title: `Revised Quote Ready • ${ref}`,
            body: `Your professional quoted ₹${Math.round(proposedPricePaise / 100)} for your additional work request.`,
            isRead: false,
          }).catch(() => null)
        : Promise.resolve(),
      customerId
        ? sendFcmToUsers(
            [customerId],
            `Revised Quote Ready • ${ref}`,
            `Approve the revised quote of ₹${Math.round(Number(item.revisedTotalPaise ?? 0) / 100)} in BookAmigo.`,
            { bookingId, itemId: String(item.id), type: "ADDITIONAL_WORK_QUOTE", openScreen: "CUSTOMER_BOOKINGS" },
          )
        : Promise.resolve(),
    ]);

    return { item: mapAdditionalWorkItem(item, await signEvidencePaths(item.evidencePaths, signStorageObject)) };
  } catch (err) {
    return mapAdditionalWorkError(err);
  }
}

export async function customerBookingAdditionalWorkHandler(
  request: Request,
  claims: BookAmigoClaims,
  bookingId: string,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "CUSTOMER") {
    return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  }
  const bRes = await postgrest(
    "Booking",
    `select=id,customerId,agentId,agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
  );
  const booking = bRes.data?.[0] as { id?: string; customerId?: string; agent?: { userId?: string } } | undefined;
  if (!booking || booking.customerId !== claims.userId) {
    return errorResponse("FORBIDDEN", "Booking not found for this account.", 403);
  }

  if (request.method === "GET") {
    const itemsRes = await postgrest(
      "AdditionalWorkItem",
      `select=*,booking:Booking(id,status,totalAmount,scheduledAt,service:Service(name),customer:User!Booking_customerId_fkey(name))&bookingId=eq.${encodeURIComponent(bookingId)}&order=createdAt.desc`,
    );
    const items = await Promise.all(
      ((itemsRes.data ?? []) as Array<Record<string, unknown>>).map(async (row) =>
        mapAdditionalWorkItem(row, await signEvidencePaths(row.evidencePaths, signStorageObject)),
      ),
    );
    return { items };
  }

  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const title = typeof body?.title === "string" ? body.title.trim().slice(0, 120) : "Customer Additional Request";
  const description = typeof body?.description === "string" ? body.description.trim().slice(0, 1500) : "";
  const preferredTiming = typeof body?.preferredTiming === "string" ? body.preferredTiming.trim().slice(0, 120) : null;
  const proposedPricePaise = typeof body?.proposedPricePaise === "number" && body.proposedPricePaise > 0
    ? Math.trunc(body.proposedPricePaise)
    : null;
  const idempotencyKey = typeof body?.idempotencyKey === "string" ? body.idempotencyKey.trim().slice(0, 80) : null;
  if (!description) {
    return errorResponse("VALIDATION_ERROR", "Please describe the additional work requested.", 400);
  }
  const cleanEvidence = validateEvidencePaths(body?.evidencePaths, bookingId, claims.userId);
  if (cleanEvidence instanceof Response) return cleanEvidence;

  try {
    const item = (await rpc("bookamigo_create_additional_work", {
      p_actor_user_id: claims.userId,
      p_booking_id: bookingId,
      p_initiated_by: "CUSTOMER",
      p_title: title || "Customer Additional Request",
      p_description: description,
      p_reason: null,
      p_preferred_timing: preferredTiming,
      p_proposed_price_paise: proposedPricePaise,
      p_proposed_duration_mins: null,
      p_evidence_paths: cleanEvidence,
      p_idempotency_key: idempotencyKey,
    })) as Record<string, unknown>;

    const agentUserId = booking.agent?.userId;
    const ref = `BA-${bookingId.slice(-6).toUpperCase()}`;
    await Promise.all([
      broadcastRealtime(`booking:${bookingId}`, "additional_work.updated", { itemId: item.id, status: item.status }),
      agentUserId
        ? broadcastRealtime(`agent:${agentUserId}`, "additional_work.updated", { bookingId, itemId: item.id, status: item.status })
        : Promise.resolve(),
      agentUserId
        ? postgrest("Notification", "select=id", "POST", {
            id: crypto.randomUUID(),
            userId: agentUserId,
            title: `Customer Additional Work Request • ${ref}`,
            body: `Customer requested extra work on ${ref}. Review and send a quote.`,
            isRead: false,
          }).catch(() => null)
        : Promise.resolve(),
      agentUserId
        ? sendFcmToUsers(
            [agentUserId],
            `Additional Work Request • ${ref}`,
            "Customer requested extra work. Open BookAmigo to send a quote.",
            { bookingId, itemId: String(item.id), type: "ADDITIONAL_WORK_REQUEST", openScreen: "AGENT_ADDITIONAL_WORK" },
          )
        : Promise.resolve(),
    ]);
    return { item: mapAdditionalWorkItem(item, await signEvidencePaths(item.evidencePaths, signStorageObject)) };
  } catch (err) {
    return mapAdditionalWorkError(err);
  }
}

export async function customerDecideAdditionalWorkHandler(
  request: Request,
  claims: BookAmigoClaims,
  itemId: string,
  signStorageObject: (method: string, bucket: string, objectPath: string, expiresIn?: number) => Promise<{ signedUrl: string; path: string }>,
) {
  if (claims.role !== "CUSTOMER") {
    return errorResponse("FORBIDDEN", "Only the booking customer can approve or reject additional work.", 403);
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const decision = typeof body?.decision === "string" ? body.decision.trim().toUpperCase() : "";
  const note = typeof body?.note === "string" ? body.note.trim().slice(0, 500) : null;
  if (decision !== "APPROVE" && decision !== "REJECT") {
    return errorResponse("VALIDATION_ERROR", "Decision must be APPROVE or REJECT.", 400);
  }

  try {
    const item = (await rpc("bookamigo_decide_additional_work", {
      p_customer_id: claims.userId,
      p_item_id: itemId,
      p_decision: decision,
      p_note: note,
    })) as Record<string, unknown>;

    const bookingId = String(item.bookingId ?? "");
    const bookingRes = await postgrest(
      "Booking",
      `select=agent:AgentProfile(userId)&id=eq.${encodeURIComponent(bookingId)}&limit=1`,
    );
    const agentUserId = (bookingRes.data?.[0]?.agent as { userId?: string } | undefined)?.userId;
    const ref = `BA-${bookingId.slice(-6).toUpperCase()}`;

    await Promise.all([
      broadcastRealtime(`booking:${bookingId}`, "additional_work.updated", { itemId: item.id, status: item.status }),
      agentUserId
        ? broadcastRealtime(`agent:${agentUserId}`, "additional_work.updated", { bookingId, itemId: item.id, status: item.status })
        : Promise.resolve(),
      agentUserId
        ? postgrest("Notification", "select=id", "POST", {
            id: crypto.randomUUID(),
            userId: agentUserId,
            title: decision === "APPROVE" ? `Additional Work Approved • ${ref}` : `Additional Work Declined • ${ref}`,
            body: decision === "APPROVE"
              ? `Customer approved the additional work proposal for ${ref}.`
              : `Customer declined the additional work proposal for ${ref}. Original booking continues unchanged.`,
            isRead: false,
          }).catch(() => null)
        : Promise.resolve(),
      agentUserId
        ? sendFcmToUsers(
            [agentUserId],
            decision === "APPROVE" ? `Additional Work Approved • ${ref}` : `Additional Work Declined • ${ref}`,
            decision === "APPROVE" ? "You may proceed with the approved additional work." : "Original booking scope remains unchanged.",
            { bookingId, itemId: String(item.id), type: "ADDITIONAL_WORK_DECISION", openScreen: "AGENT_ADDITIONAL_WORK" },
          )
        : Promise.resolve(),
    ]);

    return { item: mapAdditionalWorkItem(item, await signEvidencePaths(item.evidencePaths, signStorageObject)) };
  } catch (err) {
    return mapAdditionalWorkError(err);
  }
}

export async function createAdditionalWorkRazorpayOrderHandler(
  claims: BookAmigoClaims,
  itemId: string,
) {
  if (claims.role !== "CUSTOMER") {
    return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  }
  const keyId = Deno.env.get("RAZORPAY_KEY_ID") || Deno.env.get("NEXT_PUBLIC_RAZORPAY_KEY_ID") || "";
  const keySecret = Deno.env.get("RAZORPAY_KEY_SECRET") || "";
  if (!keyId || !keySecret) {
    return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);
  }

  const itemRes = await postgrest("AdditionalWorkItem", `select=*&id=eq.${encodeURIComponent(itemId)}&limit=1`);
  const item = itemRes.data?.[0] as Record<string, unknown> | undefined;
  if (!item || item.customerId !== claims.userId) {
    return errorResponse("NOT_FOUND", "Additional work item not found.", 404);
  }
  if (item.status !== "APPROVED") {
    return errorResponse("CONFLICT", "Additional work must be approved by the Customer before payment.", 409);
  }
  const amount = Number(item.proposedPricePaise ?? 0);
  if (amount <= 0) {
    return errorResponse("CONFLICT", "Invalid additional work payment amount.", 409);
  }

  const existingPayRes = await postgrest(
    "Payment",
    `select=id,status,amount,currency,providerOrderId,providerPaymentId&additionalWorkId=eq.${encodeURIComponent(itemId)}&order=createdAt.desc&limit=5`,
  );
  const payments = (existingPayRes.data ?? []) as Array<Record<string, unknown>>;
  const paid = payments.find((p) => p.status === "PAID");
  if (paid) {
    return { alreadyPaid: true, keyId, orderId: String(paid.providerOrderId ?? ""), amount, currency: "INR", additionalWorkId: itemId, payment: paid };
  }
  const pending = payments.find((p) => p.status === "PENDING" && typeof p.providerOrderId === "string" && Number(p.amount) === amount);
  if (pending) {
    return { alreadyPaid: false, keyId, orderId: String(pending.providerOrderId), amount, currency: "INR", additionalWorkId: itemId, payment: pending };
  }

  const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
    method: "POST",
    headers: { Authorization: `Basic ${btoa(`${keyId}:${keySecret}`)}`, "content-type": "application/json" },
    body: JSON.stringify({
      amount,
      currency: "INR",
      receipt: `aw_${itemId.slice(-18)}_${Date.now().toString(36)}`.slice(0, 40),
      notes: { additionalWorkId: itemId, bookingId: String(item.bookingId), customerId: claims.userId },
    }),
  });
  if (!rzpRes.ok) {
    return errorResponse("PAYMENT_ORDER_FAILED", "Unable to initialize Razorpay checkout right now.", 502);
  }
  const order = (await rzpRes.json()) as { id?: string; currency?: string };
  if (!order.id) return errorResponse("PAYMENT_ORDER_FAILED", "Invalid order response from Razorpay.", 502);

  const now = new Date().toISOString();
  const inserted = await postgrest("Payment", "select=id,status,amount,currency,providerOrderId,createdAt", "POST", {
    id: crypto.randomUUID(),
    bookingId: String(item.bookingId),
    additionalWorkId: itemId,
    provider: "RAZORPAY",
    method: "RAZORPAY",
    providerOrderId: order.id,
    amount,
    currency: order.currency ?? "INR",
    status: "PENDING",
    updatedAt: now,
  });
  await postgrest("AdditionalWorkItem", `id=eq.${encodeURIComponent(itemId)}`, "PATCH", {
    paymentOrderId: order.id,
    paymentStatus: "PENDING",
    updatedAt: now,
  });
  return { alreadyPaid: false, keyId, orderId: order.id, amount, currency: "INR", additionalWorkId: itemId, payment: inserted.data?.[0] ?? null };
}

export async function verifyAdditionalWorkRazorpayPaymentHandler(
  request: Request,
  claims: BookAmigoClaims,
  itemId: string,
  verifySignature: (secret: string, payload: string, sig: string) => Promise<boolean>,
) {
  if (claims.role !== "CUSTOMER") {
    return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  }
  const keySecret = Deno.env.get("RAZORPAY_KEY_SECRET") || "";
  if (!keySecret) {
    return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);
  }
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const orderId = String(body?.razorpay_order_id ?? body?.orderId ?? "").trim();
  const paymentId = String(body?.razorpay_payment_id ?? body?.paymentId ?? "").trim();
  const signature = String(body?.razorpay_signature ?? body?.signature ?? "").trim();
  if (!orderId || !paymentId || !signature) {
    return errorResponse("VALIDATION_ERROR", "Razorpay orderId, paymentId, and signature are required.", 400);
  }
  if (!(await verifySignature(keySecret, `${orderId}|${paymentId}`, signature))) {
    return errorResponse("INVALID_SIGNATURE", "Payment signature verification failed.", 400);
  }

  const itemRes = await postgrest(
    "AdditionalWorkItem",
    `select=*,booking:Booking(agent:AgentProfile(userId),service:Service(name),customer:User!Booking_customerId_fkey(name))&id=eq.${encodeURIComponent(itemId)}&limit=1`,
  );
  const item = itemRes.data?.[0] as Record<string, unknown> | undefined;
  if (!item || item.customerId !== claims.userId) {
    return errorResponse("NOT_FOUND", "Additional work item not found.", 404);
  }
  const payRes = await postgrest(
    "Payment",
    `select=id,status&additionalWorkId=eq.${encodeURIComponent(itemId)}&providerOrderId=eq.${encodeURIComponent(orderId)}&limit=1`,
  );
  const pay = payRes.data?.[0] as { id?: string; status?: string } | undefined;
  if (!pay?.id) return errorResponse("NOT_FOUND", "Payment order not found.", 404);

  const now = new Date().toISOString();
  await Promise.all([
    postgrest("Payment", `id=eq.${encodeURIComponent(pay.id)}`, "PATCH", {
      status: "PAID",
      providerPaymentId: paymentId,
      updatedAt: now,
    }),
    postgrest("AdditionalWorkItem", `id=eq.${encodeURIComponent(itemId)}`, "PATCH", {
      paymentStatus: "PAID",
      paymentId,
      updatedAt: now,
    }),
  ]);

  const booking = (item.booking ?? null) as Record<string, unknown> | null;
  const agentUserId = (booking?.agent as { userId?: string } | undefined)?.userId;
  const bookingId = String(item.bookingId ?? "");
  await Promise.all([
    broadcastRealtime(`booking:${bookingId}`, "additional_work.updated", { itemId, paymentStatus: "PAID" }),
    agentUserId ? broadcastRealtime(`agent:${agentUserId}`, "additional_work.updated", { bookingId, itemId, paymentStatus: "PAID" }) : Promise.resolve(),
  ]);

  return { verified: true, paymentStatus: "PAID", paymentId };
}
