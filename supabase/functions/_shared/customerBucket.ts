import { errorResponse } from "./http.ts";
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

const TANK_SURCHARGE_SERVICE_IDS = new Set([
  "svc_hc_tank_1000",
  "svc_hc_conc_tank_1000",
  "svc_hc_sump_5000",
]);

const HOUSE_BHK_SERVICE_IDS = new Set([
  "svc_hc_full_home",
  "svc_hc_dust_mop",
  "svc_hc_window_combo",
]);

function parsePositiveInt(raw: unknown, fallback: number, min: number, max: number) {
  const n = Number(raw);
  return Number.isInteger(n) ? Math.min(max, Math.max(min, n)) : fallback;
}

function normalizeSwitchVariant(raw: unknown) {
  const v = typeof raw === "string" ? raw.trim().toUpperCase() : "NORMAL";
  return v === "POWER" || v === "SMART" ? v : "NORMAL";
}

function sanitizeGuestId(request: Request): string | null {
  const raw = request.headers.get("x-guest-bucket-id")?.trim() ?? "";
  if (!raw || raw.length > 80) return null;
  return /^[A-Za-z0-9_-]{8,80}$/.test(raw) ? raw : null;
}

function ownerFilter(claims: BookAmigoClaims | null, guestId: string | null): string | null {
  if (claims?.userId) return `"userId"=eq.${encodeURIComponent(claims.userId)}`;
  if (guestId) return `"guestId"=eq.${encodeURIComponent(guestId)}`;
  return null;
}

async function computeAuthoritativeLine(
  service: { id: string; name: string; basePrice: number; isPricePending?: boolean; isActive?: boolean; cluster?: string | null; slug?: string },
  spec: Record<string, unknown>,
  quantity: number,
) {
  if (service.id === "svc_el_switchboard") {
    const switchCount = parsePositiveInt(spec.switchCount, 1, 0, 50);
    const socketCount = parsePositiveInt(spec.socketCount, 1, 0, 50);
    const boardCount = parsePositiveInt(spec.boardCount, 1, 1, 20);
    const switchVariant = normalizeSwitchVariant(spec.switchVariant);
    const swId = switchVariant === "POWER"
      ? "svc_el_sw_power"
      : switchVariant === "SMART"
        ? "svc_el_sw_smart"
        : "svc_el_sw_normal";
    const priceRes = await postgrest("Service", `select=id,basePrice&id=in.(${swId},svc_el_socket)`);
    const rows = (priceRes.data ?? []) as Array<{ id: string; basePrice: number }>;
    const swPrice = Number(rows.find((r) => r.id === swId)?.basePrice ?? 4900);
    const sockPrice = Number(rows.find((r) => r.id === "svc_el_socket")?.basePrice ?? 5900);
    const perBoard = (switchCount * swPrice) + (socketCount * sockPrice);
    const totalPaise = Math.max(4900, perBoard * boardCount);
    return {
      unitPricePaise: Math.max(4900, perBoard),
      lineSubtotalPaise: totalPaise,
      specNormalized: {
        quantity: 1,
        switchCount,
        socketCount,
        boardCount,
        switchVariant,
        summaryNote: typeof spec.summaryNote === "string" ? spec.summaryNote.slice(0, 200) : null,
      },
    };
  }

  if (service.isPricePending || Number(service.basePrice ?? 0) <= 0) {
    return null;
  }

  const basePrice = Number(service.basePrice);
  const extraUnits = TANK_SURCHARGE_SERVICE_IDS.has(service.id)
    ? parsePositiveInt(spec.extraUnits, 0, 0, 20)
    : 0;
  const unitPricePaise = basePrice + (extraUnits * 10000);
  const isBhkService = HOUSE_BHK_SERVICE_IDS.has(service.id);
  const houseSizeBhk = spec.houseSizeBhk !== undefined && spec.houseSizeBhk !== null
    ? parsePositiveInt(spec.houseSizeBhk, 2, 1, 5)
    : (isBhkService ? 1 : null);
  const effectiveQty = (isBhkService || houseSizeBhk !== null) ? 1 : quantity;
  const lineSubtotalPaise = unitPricePaise * effectiveQty;
  return {
    unitPricePaise,
    lineSubtotalPaise,
    specNormalized: {
      quantity: effectiveQty,
      extraUnits,
      houseSizeBhk,
      summaryNote: typeof spec.summaryNote === "string" ? spec.summaryNote.slice(0, 200) : null,
    },
  };
}

async function listHydratedBucket(claims: BookAmigoClaims | null, guestId: string | null) {
  const filter = ownerFilter(claims, guestId);
  if (!filter) {
    return { items: [], itemCount: 0, totalQuantity: 0, serviceSubtotalPaise: 0, platformFeePaise: 0, totalPayablePaise: 0 };
  }
  // If user is logged in and passes x-guest-bucket-id, merge any guest items seamlessly first.
  if (claims?.userId && guestId) {
    const guestRes = await postgrest(
      "CustomerBucketItem",
      `select=*&"guestId"=eq.${encodeURIComponent(guestId)}`,
    );
    const guestRows = (guestRes.data ?? []) as Array<Record<string, unknown>>;
    for (const row of guestRows) {
      const existing = await postgrest(
        "CustomerBucketItem",
        `select=id,quantity&"userId"=eq.${encodeURIComponent(claims.userId)}&"serviceId"=eq.${encodeURIComponent(String(row.serviceId))}&"subcategoryKey"=eq.${encodeURIComponent(String(row.subcategoryKey ?? ""))}&limit=1`,
      );
      if (existing.data?.[0]) {
        const curQty = Number((existing.data[0] as { quantity?: number }).quantity ?? 1);
        const addQty = Number(row.quantity ?? 1);
        await postgrest(
          "CustomerBucketItem",
          `id=eq.${encodeURIComponent(String((existing.data[0] as { id: string }).id))}`,
          "PATCH",
          { quantity: Math.min(20, curQty + addQty), updatedAt: new Date().toISOString() },
        );
        await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(String(row.id))}`, "DELETE");
      } else {
        await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(String(row.id))}`, "PATCH", {
          userId: claims.userId,
          guestId: null,
          updatedAt: new Date().toISOString(),
        });
      }
    }
  }

  const res = await postgrest(
    "CustomerBucketItem",
    `select=id,serviceId,subcategoryKey,subcategoryLabel,quantity,unitPricePaise,specJson,createdAt,updatedAt,service:Service(id,name,slug,basePrice,description,categoryId,cluster,pricingMode,isPricePending,isActive,category:ServiceCategory(id,name,slug))&${filter}&order=createdAt.asc`,
  );
  const rawRows = (res.data ?? []) as Array<Record<string, unknown>>;
  let totalQuantity = 0;
  let serviceSubtotalPaise = 0;
  const items = rawRows.map((row) => {
    const svc = row.service as Record<string, unknown> | undefined;
    const cat = svc?.category as Record<string, unknown> | undefined;
    const spec = (row.specJson && typeof row.specJson === "object" ? row.specJson : {}) as Record<string, unknown>;
    const isBhkLocked = HOUSE_BHK_SERVICE_IDS.has(String(row.serviceId)) || spec.houseSizeBhk != null;
    const qty = isBhkLocked ? 1 : parsePositiveInt(row.quantity, 1, 1, 20);
    const baseUnit = svc && Number(svc.basePrice ?? 0) > 0 && svc.id !== "svc_el_switchboard"
      ? Number(svc.basePrice)
      : Number(row.unitPricePaise ?? 0);
    const extraUnits = TANK_SURCHARGE_SERVICE_IDS.has(String(row.serviceId))
      ? parsePositiveInt(spec.extraUnits, 0, 0, 20)
      : 0;
    const liveUnit = svc?.id === "svc_el_switchboard" ? baseUnit : baseUnit + (extraUnits * 10000);
    const boardCount = svc?.id === "svc_el_switchboard" ? parsePositiveInt(spec.boardCount, 1, 1, 20) : 1;
    const lineSubtotalPaise = svc?.id === "svc_el_switchboard"
      ? liveUnit * boardCount
      : liveUnit * qty;
    totalQuantity += qty;
    serviceSubtotalPaise += lineSubtotalPaise;
    return {
      id: String(row.id),
      serviceId: String(row.serviceId),
      subcategoryKey: String(row.subcategoryKey ?? ""),
      subcategoryLabel: typeof row.subcategoryLabel === "string" ? row.subcategoryLabel : null,
      quantity: qty,
      unitPricePaise: liveUnit,
      lineSubtotalPaise,
      spec,
      serviceName: String(svc?.name ?? "BookAmigo Service"),
      serviceSlug: String(svc?.slug ?? ""),
      cluster: typeof svc?.cluster === "string" ? svc.cluster : null,
      categoryId: typeof svc?.categoryId === "string" ? svc.categoryId : null,
      categoryName: typeof cat?.name === "string" ? cat.name : null,
      categorySlug: typeof cat?.slug === "string" ? cat.slug : null,
      createdAt: String(row.createdAt ?? ""),
      updatedAt: String(row.updatedAt ?? ""),
    };
  });
  const platformFeePaise = Math.round(serviceSubtotalPaise * 0.15);
  return {
    items,
    itemCount: items.length,
    totalQuantity,
    serviceSubtotalPaise,
    platformFeePaise,
    totalPayablePaise: serviceSubtotalPaise + platformFeePaise,
  };
}

export async function bucketGetHandler(request: Request, claims: BookAmigoClaims | null) {
  const guestId = sanitizeGuestId(request);
  if (!claims && !guestId) return errorResponse("UNAUTHORIZED", "Sign in or provide a valid session bucket ID.", 401);
  if (claims && claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  return await listHydratedBucket(claims, guestId);
}

export async function bucketAddOrUpdateHandler(request: Request, claims: BookAmigoClaims | null) {
  const guestId = sanitizeGuestId(request);
  if (!claims && !guestId) return errorResponse("UNAUTHORIZED", "Sign in or provide a valid session bucket ID.", 401);
  if (claims && claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);

  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const serviceId = typeof body?.serviceId === "string" ? body.serviceId.trim() : "";
  if (!serviceId) return errorResponse("VALIDATION_ERROR", "serviceId is required.", 400);

  const subcategoryKey = typeof body?.subcategoryKey === "string" ? body.subcategoryKey.trim().slice(0, 64) : "";
  const subcategoryLabel = typeof body?.subcategoryLabel === "string" && body.subcategoryLabel.trim()
    ? body.subcategoryLabel.trim().slice(0, 100)
    : null;
  const addQty = parsePositiveInt(body?.quantity, 1, 1, 20);
  const replaceQuantity = body?.replaceQuantity === true;
  const spec = (body?.spec && typeof body.spec === "object" ? body.spec : {}) as Record<string, unknown>;

  const svcRes = await postgrest(
    "Service",
    `select=id,name,slug,basePrice,isPricePending,isActive,cluster&id=eq.${encodeURIComponent(serviceId)}&isActive=eq.true&limit=1`,
  );
  const service = svcRes.data?.[0] as { id: string; name: string; basePrice: number; isPricePending?: boolean; isActive?: boolean } | undefined;
  if (!service) return errorResponse("NOT_FOUND", "Selected service is unavailable.", 404);

  const priced = await computeAuthoritativeLine(service, spec, addQty);
  if (!priced) {
    return errorResponse("VALIDATION_ERROR", "Consultation items cannot be added directly to the bucket. Please book Consultation instead.", 400);
  }

  const ownerQuery = claims?.userId
    ? `"userId"=eq.${encodeURIComponent(claims.userId)}`
    : `"guestId"=eq.${encodeURIComponent(guestId!)}`;
  const existingRes = await postgrest(
    "CustomerBucketItem",
    `select=id,quantity&${ownerQuery}&"serviceId"=eq.${encodeURIComponent(serviceId)}&"subcategoryKey"=eq.${encodeURIComponent(subcategoryKey)}&limit=1`,
  );
  const existing = existingRes.data?.[0] as { id: string; quantity: number } | undefined;
  const now = new Date().toISOString();

  const isBhkLocked = HOUSE_BHK_SERVICE_IDS.has(serviceId) || priced.specNormalized.houseSizeBhk != null;
  const authoritativeAddQty = isBhkLocked ? 1 : priced.specNormalized.quantity;

  if (existing) {
    const nextQty = isBhkLocked
      ? 1
      : (replaceQuantity ? authoritativeAddQty : Math.min(20, Number(existing.quantity ?? 0) + authoritativeAddQty));
    await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(existing.id)}`, "PATCH", {
      quantity: nextQty,
      unitPricePaise: priced.unitPricePaise,
      subcategoryLabel: subcategoryLabel ?? service.name,
      specJson: { ...priced.specNormalized, quantity: nextQty },
      updatedAt: now,
    });
  } else {
    await postgrest("CustomerBucketItem", "select=id", "POST", {
      id: crypto.randomUUID(),
      userId: claims?.userId ?? null,
      guestId: claims?.userId ? null : guestId,
      serviceId,
      subcategoryKey,
      subcategoryLabel: subcategoryLabel ?? service.name,
      quantity: authoritativeAddQty,
      unitPricePaise: priced.unitPricePaise,
      specJson: { ...priced.specNormalized, quantity: authoritativeAddQty },
      createdAt: now,
      updatedAt: now,
    });
  }

  return await listHydratedBucket(claims, guestId);
}

export async function bucketPatchItemHandler(request: Request, claims: BookAmigoClaims | null, itemId: string) {
  const guestId = sanitizeGuestId(request);
  const filter = ownerFilter(claims, guestId);
  if (!filter) return errorResponse("UNAUTHORIZED", "Authentication required.", 401);
  if (claims && claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);

  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const rawQty = Number(body?.quantity);
  if (!Number.isInteger(rawQty) || rawQty < 0 || rawQty > 20) {
    return errorResponse("VALIDATION_ERROR", "Quantity must be between 0 and 20.", 400);
  }

  const rowRes = await postgrest(
    "CustomerBucketItem",
    `select=id,serviceId,specJson&id=eq.${encodeURIComponent(itemId)}&${filter}&limit=1`,
  );
  const row = rowRes.data?.[0] as { id: string; serviceId: string; specJson?: Record<string, unknown> } | undefined;
  if (!row) return errorResponse("NOT_FOUND", "Bucket item not found.", 404);

  if (rawQty === 0) {
    await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(itemId)}&${filter}`, "DELETE");
  } else {
    const isBhkLocked = HOUSE_BHK_SERVICE_IDS.has(row.serviceId) || row.specJson?.houseSizeBhk != null;
    const nextQty = isBhkLocked ? 1 : rawQty;
    const nextSpec = { ...(row.specJson ?? {}), quantity: nextQty };
    await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(itemId)}&${filter}`, "PATCH", {
      quantity: nextQty,
      specJson: nextSpec,
      updatedAt: new Date().toISOString(),
    });
  }
  return await listHydratedBucket(claims, guestId);
}

export async function bucketDeleteItemHandler(request: Request, claims: BookAmigoClaims | null, itemId?: string) {
  const guestId = sanitizeGuestId(request);
  const filter = ownerFilter(claims, guestId);
  if (!filter) return errorResponse("UNAUTHORIZED", "Authentication required.", 401);
  if (claims && claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);

  if (itemId) {
    await postgrest("CustomerBucketItem", `id=eq.${encodeURIComponent(itemId)}&${filter}`, "DELETE");
  } else {
    await postgrest("CustomerBucketItem", `${filter}`, "DELETE");
  }
  return await listHydratedBucket(claims, guestId);
}

export async function bucketCheckoutCreateHandler(
  request: Request,
  claims: BookAmigoClaims,
  rzpKeyId: () => string,
  rzpKeySecret: () => string,
  logStatusEvent: (bookingId: string, actorId: string | null, status: string, note: string | null) => Promise<void>,
) {
  if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  const guestId = sanitizeGuestId(request);
  const bucket = await listHydratedBucket(claims, guestId);
  if (!bucket.items.length) {
    return errorResponse("VALIDATION_ERROR", "Your bucket is empty. Please add at least one service.", 400);
  }

  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const addressId = typeof body?.addressId === "string" ? body.addressId.trim() : "";
  const scheduledAt = typeof body?.scheduledAt === "string" ? body.scheduledAt.trim() : "";
  const durationMins = parsePositiveInt(body?.durationMins, 60, 30, 480);
  const rawAgent = typeof body?.agentId === "string" && body.agentId.trim() && body.agentId !== "ANY" ? body.agentId.trim() : null;
  const notes = typeof body?.notes === "string" && body.notes.trim() ? body.notes.trim().slice(0, 400) : null;
  const headerKey = request.headers.get("idempotency-key")?.trim();
  const baseKey = headerKey || (typeof body?.idempotencyKey === "string" ? body.idempotencyKey.trim() : "") || `bkt_${claims.userId.slice(0, 8)}_${crypto.randomUUID().slice(0, 12)}`;

  if (!addressId || !scheduledAt) {
    return errorResponse("VALIDATION_ERROR", "Service address and scheduled time are required.", 400);
  }
  const scheduledAtMs = new Date(scheduledAt).getTime();
  if (!Number.isFinite(scheduledAtMs) || scheduledAtMs < Date.now() + 55 * 60_000) {
    return errorResponse("VALIDATION_ERROR", "Selected booking time must be at least 1 hour from the current time.", 400);
  }

  const keyId = rzpKeyId();
  const keySecret = rzpKeySecret();
  if (!keyId || !keySecret) {
    return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);
  }

  const createdBookings: Array<Record<string, unknown>> = [];
  let combinedPayablePaise = 0;
  let totalServiceSubtotalPaise = 0;
  let totalPlatformFeePaise = 0;

  try {
    for (let idx = 0; idx < bucket.items.length; idx++) {
      const item = bucket.items[idx];
      const spec = item.spec ?? {};
      const itemNote = [
        item.subcategoryLabel && item.subcategoryLabel !== item.serviceName ? item.subcategoryLabel : null,
        typeof spec.summaryNote === "string" ? spec.summaryNote : null,
        notes,
      ].filter(Boolean).join(" | ").slice(0, 500) || null;

      let booking = await rpc("bookamigo_create_booking_with_options", {
        p_customer_id: claims.userId,
        p_service_id: item.serviceId,
        p_agent_id: rawAgent,
        p_address_id: addressId,
        p_scheduled_at: scheduledAt,
        p_duration_mins: durationMins,
        p_notes: itemNote,
        p_idempotency_key: `${baseKey}_${idx}`,
        p_quantity: item.quantity,
        p_extra_units: parsePositiveInt(spec.extraUnits, 0, 0, 20),
        p_switch_count: parsePositiveInt(spec.switchCount, 0, 0, 50),
        p_socket_count: parsePositiveInt(spec.socketCount, 0, 0, 50),
        p_board_count: parsePositiveInt(spec.boardCount, 1, 1, 20),
        p_switch_variant: normalizeSwitchVariant(spec.switchVariant),
      }) as Record<string, unknown>;

      const serviceSubtotal = Number(booking.totalAmount ?? 0);
      const platformFee = Math.round(serviceSubtotal * 0.15);
      const totalWithFee = serviceSubtotal + platformFee;
      const now = new Date().toISOString();

      await postgrest("Booking", `id=eq.${encodeURIComponent(String(booking.id))}`, "PATCH", {
        totalAmount: totalWithFee,
        serviceAmountPaise: serviceSubtotal,
        platformFeePaise: platformFee,
        escrowStatus: "NOT_PAID",
        paymentMode: "PREPAID_ONLINE",
        updatedAt: now,
      });
      await logStatusEvent(
        String(booking.id),
        claims.userId,
        "PENDING_PAYMENT",
        `Bucket order item ${idx + 1}/${bucket.items.length} placed · Complete online payment to dispatch professionals.`,
      );
      booking.totalAmount = totalWithFee;
      createdBookings.push(booking);
      totalServiceSubtotalPaise += serviceSubtotal;
      totalPlatformFeePaise += platformFee;
      combinedPayablePaise += totalWithFee;
    }
  } catch (err) {
    const msg = err instanceof Error ? err.message : "";
    if (msg.includes("ADDRESS_NOT_OWNED")) return errorResponse("FORBIDDEN", "Invalid service address.", 403);
    if (msg.includes("OUTSIDE_SERVICE_RADIUS")) return errorResponse("CONFLICT", "Selected professional does not cover this address.", 409);
    if (msg.includes("SLOT_UNAVAILABLE") || msg.includes("OUTSIDE_WORKING_HOURS") || msg.includes("BREAK_CONFLICT") || msg.includes("TIME_OFF_CONFLICT")) {
      return errorResponse("CONFLICT", "The selected time slot is unavailable for your preferred professional.", 409);
    }
    if (msg.includes("PRICE_PENDING_CONSULTATION")) return errorResponse("VALIDATION_ERROR", "One or more selected services require a consultation quote.", 400);
    return errorResponse("BOOKING_FAILED", "We couldn't initialize checkout for your bucket right now.", 409);
  }

  const primaryBookingId = String(createdBookings[0]?.id ?? "");
  const basicAuth = btoa(`${keyId}:${keySecret}`);
  const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
    method: "POST",
    headers: { Authorization: `Basic ${basicAuth}`, "content-type": "application/json" },
    body: JSON.stringify({
      amount: Math.max(100, combinedPayablePaise),
      currency: "INR",
      receipt: `bkt_${primaryBookingId.slice(-16)}_${Date.now().toString(36)}`.slice(0, 40),
      notes: {
        bucketCount: String(createdBookings.length),
        bookingIds: createdBookings.map((b) => String(b.id)).join(",").slice(0, 240),
        customerId: claims.userId,
      },
    }),
  });
  if (!rzpRes.ok) {
    return errorResponse("PAYMENT_ORDER_FAILED", "Unable to initialize Razorpay checkout right now.", 502);
  }
  const order = await rzpRes.json() as { id?: string; amount?: number; currency?: string };
  if (!order.id) return errorResponse("PAYMENT_ORDER_FAILED", "Invalid order response from Razorpay.", 502);

  const now = new Date().toISOString();
  for (let idx = 0; idx < createdBookings.length; idx++) {
    const b = createdBookings[idx];
    const orderKey = idx === 0 ? order.id : `${order.id}#${idx + 1}`;
    await postgrest("Payment", "select=id", "POST", {
      id: crypto.randomUUID(),
      bookingId: String(b.id),
      provider: "RAZORPAY",
      method: "RAZORPAY",
      providerOrderId: orderKey,
      amount: Number(b.totalAmount ?? 0),
      currency: order.currency ?? "INR",
      status: "PENDING",
      updatedAt: now,
    });
  }

  return {
    bookingIds: createdBookings.map((b) => String(b.id)),
    primaryBookingId,
    keyId,
    orderId: order.id,
    amount: Math.max(100, combinedPayablePaise),
    currency: order.currency ?? "INR",
    serviceSubtotalPaise: totalServiceSubtotalPaise,
    platformFeePaise: totalPlatformFeePaise,
    totalPayablePaise: combinedPayablePaise,
  };
}

export async function bucketCheckoutVerifyHandler(
  request: Request,
  claims: BookAmigoClaims,
  verifyHmacSha256Hex: (secret: string, payload: string, signatureHex: string) => Promise<boolean>,
  rzpKeySecret: () => string,
  logStatusEvent: (bookingId: string, actorId: string | null, status: string, note: string | null) => Promise<void>,
  dispatchOffersForBooking: (bookingId: string) => Promise<unknown>,
  sendFcmToUser: (userId: string, category: string, title: string, body: string, data?: Record<string, string>) => Promise<void>,
) {
  if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
  const keySecret = rzpKeySecret();
  if (!keySecret) return errorResponse("PROVIDER_UNAVAILABLE", "Razorpay payment gateway is not configured.", 503);

  const body = await request.json().catch(() => null) as Record<string, unknown> | null;
  const orderId = String(body?.razorpay_order_id ?? body?.orderId ?? "").trim();
  const paymentId = String(body?.razorpay_payment_id ?? body?.paymentId ?? "").trim();
  const signature = String(body?.razorpay_signature ?? body?.signature ?? "").trim();
  const rawIds = Array.isArray(body?.bookingIds) ? body!.bookingIds.map((x) => String(x)) : [];

  if (!orderId || !paymentId || !signature || rawIds.length === 0) {
    return errorResponse("VALIDATION_ERROR", "bookingIds, orderId, paymentId, and signature are required.", 400);
  }

  const valid = await verifyHmacSha256Hex(keySecret, `${orderId}|${paymentId}`, signature);
  if (!valid) return errorResponse("INVALID_SIGNATURE", "Payment signature verification failed.", 400);

  const now = new Date().toISOString();
  const confirmedIds: string[] = [];

  for (let idx = 0; idx < rawIds.length; idx++) {
    const bookingId = rawIds[idx];
    const bRes = await postgrest(
      "Booking",
      `select=id,customerId,status&id=eq.${encodeURIComponent(bookingId)}&customerId=eq.${encodeURIComponent(claims.userId)}&limit=1`,
    );
    const booking = bRes.data?.[0] as { id: string; customerId: string; status: string } | undefined;
    if (!booking) continue;

    const pRes = await postgrest(
      "Payment",
      `select=id,status,providerOrderId&bookingId=eq.${encodeURIComponent(bookingId)}&or=(providerOrderId.eq.${encodeURIComponent(orderId)},providerOrderId.like.${encodeURIComponent(`${orderId}#%`)})&limit=1`,
    );
    const pRow = pRes.data?.[0] as { id: string; status: string; providerOrderId?: string } | undefined;
    if (!pRow) continue;

    const payKey = pRow.providerOrderId === orderId ? paymentId : `${paymentId}#${idx + 1}`;
    if (pRow.status !== "PAID") {
      await postgrest("Payment", `id=eq.${encodeURIComponent(pRow.id)}`, "PATCH", {
        status: "PAID",
        providerPaymentId: payKey,
        updatedAt: now,
      });
    }
    await rpc("bookamigo_hold_payment_in_admin_escrow", {
      p_booking_id: bookingId,
      p_payment_id: String(pRow.id),
      p_actor_id: claims.userId,
    }).catch(() => null);

    if (booking.status === "PENDING_PAYMENT" || booking.status === "PENDING") {
      await postgrest("Booking", `id=eq.${encodeURIComponent(bookingId)}`, "PATCH", {
        status: "AWAITING_AGENT",
        updatedAt: now,
      });
      await logStatusEvent(bookingId, claims.userId, "AWAITING_AGENT", "Bucket Razorpay payment verified · Held in Admin escrow wallet · Dispatched to professionals");
      await dispatchOffersForBooking(bookingId).catch(() => null);
    }
    confirmedIds.push(bookingId);
  }

  if (confirmedIds.length === 0) {
    return errorResponse("NOT_FOUND", "Matching bucket bookings not found for payment verification.", 404);
  }

  // Clear customer's bucket only after payment is verified & bookings are dispatched.
  const guestId = sanitizeGuestId(request);
  await postgrest("CustomerBucketItem", `"userId"=eq.${encodeURIComponent(claims.userId)}`, "DELETE").catch(() => null);
  if (guestId) {
    await postgrest("CustomerBucketItem", `"guestId"=eq.${encodeURIComponent(guestId)}`, "DELETE").catch(() => null);
  }

  await sendFcmToUser(
    claims.userId,
    "BOOKING",
    "Bucket Bookings Confirmed",
    `Payment verified for ${confirmedIds.length} service(s). Searching nearby BookAmigo professionals.`,
    { bookingId: confirmedIds[0], type: "payment" },
  );

  return { verified: true, bookingIds: confirmedIds, clearedBucket: true };
}
