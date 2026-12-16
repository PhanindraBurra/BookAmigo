// Supabase Edge Functions adapter for the first authentication slice.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import bcrypt from "https://esm.sh/bcryptjs@3.0.3";
import { createRemoteJWKSet, SignJWT, jwtVerify } from "https://esm.sh/jose@6.2.4";

type Role = "CUSTOMER" | "AGENT";
// Bump this release identifier whenever the auth function source changes.
export const AUTH_BUILD_ID = "auth-route-v5-firebase-otp-9489ad1";
type User = { id: string; email: string | null; phone: string | null; firebaseUid: string | null; passwordHash: string | null; name: string | null; role: Role; isSuspended: boolean; isDeleted: boolean };
const json = (body: Record<string, unknown>, status = 200) => new Response(JSON.stringify({ ...body, buildId: AUTH_BUILD_ID }), { status, headers: { "content-type": "application/json", "x-bookamigo-build": AUTH_BUILD_ID } });
const env = (name: string) => { const value = Deno.env.get(name); if (!value) throw new Error(`Missing ${name}`); return value; };
const client = () => createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"), { auth: { autoRefreshToken: false, persistSession: false } });
async function authRateLimit(account: string, request: Request) {
  const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() ?? "unknown";
  const digest = async (value: string) => {
    const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
    return Array.from(new Uint8Array(bytes)).map((byte) => byte.toString(16).padStart(2, "0")).join("");
  };
  const { data, error } = await client().rpc("bookamigo_check_auth_rate_limit", {
    p_account_key: await digest(account.trim().toLowerCase()),
    p_ip_key: await digest(ip),
    p_window_seconds: 60,
    p_account_max: 10,
    p_ip_max: 30,
  });
  if (error) throw error;
  return data === true;
}
const sessionKey = () => new TextEncoder().encode(env("JWT_SECRET"));
const firebaseProjectId = () => env("FIREBASE_PROJECT_ID");
const firebaseKeys = () => createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const publicUser = (user: User, token: string, refreshToken: string) => ({ token, refreshToken, user: { id: user.id, email: user.email, phone: user.phone, name: user.name, role: user.role } });
async function sign(user: User, expiration: string, kind: "access" | "refresh") { return new SignJWT({ role: user.role, isSuspended: user.isSuspended, kind }).setProtectedHeader({ alg: "HS256" }).setSubject(user.id).setIssuedAt().setExpirationTime(expiration).sign(sessionKey()); }
async function verify(token: string, expectedKind?: "access" | "refresh") { const result = await jwtVerify(token, sessionKey(), { algorithms: ["HS256"] }); if (typeof result.payload.sub !== "string" || !result.payload.role || (result.payload.kind !== "access" && result.payload.kind !== "refresh") || (expectedKind && result.payload.kind !== expectedKind)) throw new Error("Invalid session payload."); return { userId: result.payload.sub, role: result.payload.role as Role, isSuspended: Boolean(result.payload.isSuspended), kind: result.payload.kind as "access" | "refresh" }; }
async function tokenHash(token: string) { const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token)); return Array.from(new Uint8Array(bytes)).map((byte) => byte.toString(16).padStart(2, "0")).join(""); }
async function refreshRpc(name: string, args: Record<string, unknown>) { const { data, error } = await client().rpc(name, args); if (error) throw error; return data; }
async function issuePair(user: User, previousRefreshToken?: string) {
  const access = await sign(user, "15m", "access");
  const refresh = await sign(user, "30d", "refresh");
  const id = crypto.randomUUID();
  const familyId = previousRefreshToken ? undefined : crypto.randomUUID();
  const expiresAt = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
  const args = previousRefreshToken
    ? { p_old_hash: await tokenHash(previousRefreshToken), p_new_id: id, p_new_hash: await tokenHash(refresh), p_new_expires_at: expiresAt }
    : { p_id: id, p_user_id: user.id, p_family_id: familyId, p_token_hash: await tokenHash(refresh), p_expires_at: expiresAt };
  const result = await refreshRpc(previousRefreshToken ? "bookamigo_rotate_refresh_session" : "bookamigo_create_refresh_session", args);
  if (previousRefreshToken && (!result || result.ok !== true)) throw new Error(result?.code ?? "REFRESH_REJECTED");
  return publicUser(user, access, refresh);
}
async function userById(id: string) { const { data, error } = await client().from("User").select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)").eq("id", id).maybeSingle(); if (error) throw error; return data as (User & { AgentProfile?: { status: string } | null }) | null; }
async function emailLogin(body: { email?: string; password?: string }, request: Request) {
  if (typeof body.email !== "string" || typeof body.password !== "string") return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Email and password are required." } }, 400);
  if (!(await authRateLimit(body.email, request))) return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many sign-in attempts. Please try again shortly." } }, 429);
  const { data, error } = await client().from("User").select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)").eq("email", body.email.trim().toLowerCase()).maybeSingle();
  if (error) throw error;
  const user = data as (User & { AgentProfile?: { status: string } | null }) | null;
  if (!user || user.isDeleted || !user.passwordHash || user.isSuspended || !(await bcrypt.compare(body.password, user.passwordHash))) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid email or password." } }, 401);
  if (user.role === "AGENT" && user.AgentProfile?.status !== "APPROVED") return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional account is not approved." } }, 403);
  return json({ ok: true, data: await issuePair(user) });
}
async function session(token: string | null) { if (!token) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Authentication token is required." } }, 401); try { const claims = await verify(token, "refresh"); const user = await userById(claims.userId); if (!user || user.isDeleted || user.isSuspended || (user.role === "AGENT" && user.AgentProfile?.status !== "APPROVED")) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Account is inactive or suspended." } }, 401); return json({ ok: true, data: await issuePair(user, token) }); } catch { return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired refresh session." } }, 401); } }
async function logout(token: string | null) { if (!token) return json({ ok: true, data: { signedOut: true } }); try { await verify(token, "refresh"); await refreshRpc("bookamigo_revoke_refresh_session", { p_token_hash: await tokenHash(token), p_reason: "LOGOUT" }); } catch { /* local logout remains safe if the server session is already invalid */ } return json({ ok: true, data: { signedOut: true } }); }
async function verifyFirebaseIdToken(idToken: string) {
  const projectId = firebaseProjectId();
  const { payload } = await jwtVerify(idToken, firebaseKeys(), {
    algorithms: ["RS256"],
    issuer: `https://securetoken.google.com/${projectId}`,
    audience: projectId,
  });
  const uid = typeof payload.sub === "string" && payload.sub.length <= 128 ? payload.sub : "";
  const phone = typeof payload.phone_number === "string" ? payload.phone_number : "";
  const firebase = payload.firebase && typeof payload.firebase === "object" ? payload.firebase as Record<string, unknown> : {};
  if (!uid || !phone || firebase.sign_in_provider !== "phone") throw new Error("Firebase phone identity is missing or invalid.");
  return { uid, phone };
}
async function otpExchange(body: Record<string, unknown>, request: Request) {
  if (typeof body.idToken !== "string" || body.idToken.length < 20) return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "A Firebase ID token is required." } }, 400);
  const account = typeof body.phone === "string" ? body.phone : "otp-unknown";
  if (!(await authRateLimit(account, request))) return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many OTP requests. Please try again shortly." } }, 429);
  let verified: { uid: string; phone: string };
  try { verified = await verifyFirebaseIdToken(body.idToken); } catch { return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired Firebase OTP token." } }, 401); }
  const fields = "id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)";
  const byUid = await client().from("User").select(fields).eq("firebaseUid", verified.uid).maybeSingle();
  if (byUid.error) throw byUid.error;
  const byPhone = byUid.data ? null : await client().from("User").select(fields).eq("phone", verified.phone).maybeSingle();
  if (byPhone?.error) throw byPhone.error;
  let user = (byUid.data ?? byPhone?.data ?? null) as (User & { AgentProfile?: { status: string } | null }) | null;
  if (user && user.firebaseUid && user.firebaseUid !== verified.uid) return json({ ok: false, error: { code: "CONFLICT", message: "Phone number is already linked to a different Firebase identity." } }, 409);
  if (user && (user.isDeleted || user.isSuspended)) return json({ ok: false, error: { code: "FORBIDDEN", message: "This account is inactive or suspended." } }, 403);
  if (user && user.role === "AGENT" && user.AgentProfile?.status !== "APPROVED") return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional account is not approved." } }, 403);
  if (!user) {
    if (body.role === "AGENT") return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional accounts must be approved before OTP sign-in." } }, 403);
    const created = await client().from("User").insert({ phone: verified.phone, firebaseUid: verified.uid, role: "CUSTOMER" }).select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)").single();
    if (created.error) throw created.error;
    user = created.data as unknown as (User & { AgentProfile?: { status: string } | null });
  } else if (!user.firebaseUid) {
    const linked = await client().from("User").update({ firebaseUid: verified.uid }).eq("id", user.id).is("firebaseUid", null).select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)").single();
    if (linked.error || !linked.data) return json({ ok: false, error: { code: "CONFLICT", message: "Account linking could not be completed safely." } }, 409);
    user = linked.data as unknown as (User & { AgentProfile?: { status: string } | null });
  }
  return json({ ok: true, data: await issuePair(user) });
}
export function routePath(url: string) {
  const segments = new URL(url).pathname.split("/").filter(Boolean);
  if (segments[0] === "functions" && segments[1] === "v1") segments.splice(0, 2);
  if (segments[0] === "auth") segments.shift();
  return segments.join("/");
}

export async function handleRequest(request: Request) {
  try {
    const path = routePath(request.url);
    console.info(JSON.stringify({ event: "auth_request", method: request.method, path, buildId: AUTH_BUILD_ID }));
    if (request.method === "GET" && path === "health") return json({ ok: true, data: { service: "bookamigo-auth-edge" } });
    if (request.method !== "POST") return json({ ok: false, error: { code: "METHOD_NOT_ALLOWED", message: "Method not allowed." } }, 405);
    const body = await request.json().catch(() => ({}));
    if (path === "login") return await emailLogin(body, request);
    if (path === "otp") return await otpExchange(body, request);
    if (path === "session" || path === "refresh") return await session(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    if (path === "logout") return await logout(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    return json({ ok: false, error: { code: "NOT_FOUND", message: "Authentication route not found." } }, 404);
  } catch {
    return json({ ok: false, error: { code: "INTERNAL_ERROR", message: "Authentication service is temporarily unavailable." } }, 500);
  }
}

if (import.meta.main) Deno.serve(handleRequest);
