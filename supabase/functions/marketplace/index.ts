import { errorResponse, json, pagination, routePath } from "../_shared/http.ts";
import { verifyBookAmigoJwt } from "../_shared/security.ts";

export const MARKETPLACE_BUILD_ID = "marketplace-package-c-v5-2e46499";
const env = (name: string) => { const value = Deno.env.get(name); if (!value) throw new Error(`Missing ${name}`); return value; };
const withMeta = (body: Record<string, unknown>) => ({ ...body, buildId: MARKETPLACE_BUILD_ID });
async function postgrest(table: string, query: string, method = "GET", body?: unknown) {
  const key = env("SUPABASE_SERVICE_ROLE_KEY");
  const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/${table}?${query}`, { method, headers: { apikey: key, Authorization: `Bearer ${key}`, Prefer: "count=exact,return=representation", "content-type": "application/json" }, body: body === undefined ? undefined : JSON.stringify(body) });
  if (!response.ok) throw new Error(`PostgREST ${response.status}`);
  return { data: await response.json(), count: Number(response.headers.get("content-range")?.split("/")[1] ?? 0) };
}
async function rpc(name: string, body: Record<string, unknown>) { const key = env("SUPABASE_SERVICE_ROLE_KEY"); const response = await fetch(`${env("SUPABASE_URL")}/rest/v1/rpc/${name}`, { method: "POST", headers: { apikey: key, Authorization: `Bearer ${key}`, "content-type": "application/json" }, body: JSON.stringify(body) }); if (!response.ok) throw new Error(`RPC ${response.status}`); return response.status === 204 ? null : await response.json(); }
async function categories() { const result = await postgrest("ServiceCategory", "select=id,name,slug,icon,group,sortOrder&isActive=eq.true&order=sortOrder.asc,name.asc"); return { categories: result.data ?? [] }; }
async function services(request: Request) { const { page, limit, offset } = pagination(request.url); const params = new URL(request.url).searchParams; const filters = ["select=id,categoryId,name,slug,description,basePrice,category:ServiceCategory!inner(id,name,slug)", "isActive=eq.true", `offset=${offset}`, `limit=${limit}`, "order=name.asc"]; if (params.get("categoryId")) filters.push(`categoryId=eq.${encodeURIComponent(params.get("categoryId")!)}`); if (params.get("search")?.trim()) filters.push(`name=ilike.*${encodeURIComponent(params.get("search")!.trim())}*`); const result = await postgrest("Service", filters.join("&")); return { services: result.data ?? [], pagination: { page, limit, total: result.count } }; }
async function providers(request: Request) { const { page, limit, offset } = pagination(request.url); const result = await postgrest("AgentProfile", `select=id,userId,name,bio,experienceYears,verificationStatus,user:User!inner(isSuspended),services:AgentService!inner(service:Service(id,name,basePrice))&status=eq.APPROVED&verificationStatus=eq.APPROVED&user.isSuspended=eq.false&offset=${offset}&limit=${limit}&order=createdAt.desc`); return { providers: result.data ?? [], pagination: { page, limit, total: result.count } }; }
async function profile(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) { const table = claims.role === "CUSTOMER" ? "CustomerProfile" : "AgentProfile"; const result = await postgrest(table, `select=*&userId=eq.${encodeURIComponent(claims.userId)}&limit=1`); return { profile: result.data?.[0] ?? null }; }
async function addresses(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) { const result = await postgrest("Address", `select=id,label,line1,city,pincode&userId=eq.${encodeURIComponent(claims.userId)}&order=createdAt.desc`); return { addresses: result.data ?? [] }; }
async function createAddress(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) { const body = await request.json().catch(() => null) as Record<string, unknown> | null; if (!body || typeof body.label !== "string" || typeof body.line1 !== "string" || typeof body.city !== "string" || typeof body.pincode !== "string") return errorResponse("VALIDATION_ERROR", "Address fields are required.", 400); const result = await postgrest("Address", "select=id,label,line1,city,pincode", "POST", { userId: claims.userId, label: body.label.trim(), line1: body.line1.trim(), city: body.city.trim(), pincode: body.pincode.trim() }); return { address: result.data?.[0] ?? null }; }
async function updateProfile(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) { const body = await request.json().catch(() => null) as Record<string, unknown> | null; if (!body || typeof body.name !== "string") return errorResponse("VALIDATION_ERROR", "Name is required.", 400); const table = claims.role === "CUSTOMER" ? "CustomerProfile" : "AgentProfile"; const result = await postgrest(table, `userId=eq.${encodeURIComponent(claims.userId)}`, "PATCH", { name: body.name.trim() }); return { updated: result.data?.length === 1 }; }
async function mutateAddress(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, addressId: string, method: string) { const body = method === "PATCH" ? await request.json().catch(() => null) as Record<string, unknown> | null : null; const label = body?.label; const line1 = body?.line1; const city = body?.city; const pincode = body?.pincode; if (method === "PATCH" && (typeof label !== "string" || typeof line1 !== "string" || typeof city !== "string" || typeof pincode !== "string")) return errorResponse("VALIDATION_ERROR", "Address fields are required.", 400); const result = await postgrest("Address", `id=eq.${encodeURIComponent(addressId)}&userId=eq.${encodeURIComponent(claims.userId)}`, method, body ? { label: (label as string).trim(), line1: (line1 as string).trim(), city: (city as string).trim(), pincode: (pincode as string).trim() } : undefined); return { updated: method === "PATCH" ? result.data?.length === 1 : true }; }
async function setDefaultAddress(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, addressId: string) { await rpc("bookamigo_set_default_address", { p_user_id: claims.userId, p_address_id: addressId }); return { updated: true }; }
async function bookings(claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>, request: Request) { const { page, limit, offset } = pagination(request.url); const result = await postgrest("Booking", `select=id,status,totalAmount,scheduledAt,durationMins,agentId,serviceId,service:Service(id,name,basePrice),agent:AgentProfile(id,name)&customerId=eq.${encodeURIComponent(claims.userId)}&offset=${offset}&limit=${limit}&order=createdAt.desc`); return { bookings: result.data ?? [], pagination: { page, limit, total: result.count } }; }
async function createBooking(request: Request, claims: Awaited<ReturnType<typeof verifyBookAmigoJwt>>) { const body = await request.json().catch(() => null) as Record<string, unknown> | null; const serviceId = body?.serviceId; const addressId = body?.addressId; const scheduledAt = body?.scheduledAt; const durationMins = body?.durationMins ?? 60; const agentId = body?.agentId ?? null; const notes = body?.notes ?? null; const key = request.headers.get("idempotency-key"); if (typeof serviceId !== "string" || typeof addressId !== "string" || typeof scheduledAt !== "string" || !Number.isInteger(durationMins) || (agentId !== null && typeof agentId !== "string") || (notes !== null && typeof notes !== "string") || !key) return errorResponse("VALIDATION_ERROR", "Booking fields and Idempotency-Key are required.", 400); try { const booking = await rpc("bookamigo_create_booking", { p_customer_id: claims.userId, p_service_id: serviceId, p_agent_id: agentId, p_address_id: addressId, p_scheduled_at: scheduledAt, p_duration_mins: durationMins, p_notes: notes, p_idempotency_key: key }); return { booking }; } catch (error) { const message = error instanceof Error ? error.message : ""; if (message.includes("SLOT_UNAVAILABLE")) return errorResponse("CONFLICT", "The selected time is no longer available.", 409); if (message.includes("ADDRESS_NOT_OWNED")) return errorResponse("FORBIDDEN", "Invalid address.", 403); if (message.includes("AGENT_NOT_APPROVED")) return errorResponse("NOT_FOUND", "Approved professional not found.", 404); return errorResponse("BOOKING_FAILED", "We couldn't create this booking.", 409); } }
export async function handleRequest(request: Request) {
  try {
    const path = routePath(request.url, "marketplace");
    console.info(JSON.stringify({ event: "marketplace_request", method: request.method, path, buildId: MARKETPLACE_BUILD_ID }));
    if (path === "health" && request.method === "GET") return json(withMeta({ ok: true, data: { service: "bookamigo-marketplace-edge" } }));
    if (path === "categories" && request.method === "GET") return json(withMeta({ ok: true, data: await categories() }));
    if (path === "services" && request.method === "GET") return json(withMeta({ ok: true, data: await services(request) }));
    if (path === "providers" && request.method === "GET") return json(withMeta({ ok: true, data: await providers(request) }));
    if ((path === "customer/profile" || path === "agent/profile") && (request.method === "GET" || request.method === "PATCH")) {
      const claims = await verifyBookAmigoJwt(request);
      if ((path.startsWith("customer") && claims.role !== "CUSTOMER") || (path.startsWith("agent") && claims.role !== "AGENT")) return errorResponse("FORBIDDEN", "This profile is not available for your role.", 403);
      const data = request.method === "GET" ? await profile(request, claims) : await updateProfile(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "customer/addresses" && (request.method === "GET" || request.method === "POST")) {
      const claims = await verifyBookAmigoJwt(request);
      if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403);
      const data = request.method === "GET" ? await addresses(request, claims) : await createAddress(request, claims);
      return data instanceof Response ? data : json(withMeta({ ok: true, data }));
    }
    if (path === "customer/bookings" && (request.method === "GET" || request.method === "POST")) { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); const data = request.method === "GET" ? await bookings(claims, request) : await createBooking(request, claims); return data instanceof Response ? data : json(withMeta({ ok: true, data }), request.method === "POST" ? 201 : 200); }
    const defaultMatch = path.match(/^customer\/addresses\/([^/]+)\/default$/);
    if (defaultMatch && request.method === "POST") { const claims = await verifyBookAmigoJwt(request); if (claims.role !== "CUSTOMER") return errorResponse("FORBIDDEN", "Customer access is required.", 403); return json(withMeta({ ok: true, data: await setDefaultAddress(claims, defaultMatch[1]) })); }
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
    const code = error instanceof Error && (error.message === "UNAUTHORIZED" || error.message === "SUSPENDED") ? "UNAUTHORIZED" : "INTERNAL_ERROR";
    return errorResponse(code, code === "UNAUTHORIZED" ? "Authentication is required." : "Marketplace service is temporarily unavailable.", code === "UNAUTHORIZED" ? 401 : 500);
  }
}
if (import.meta.main) Deno.serve(handleRequest);
