// Supabase Edge Functions adapter for the first authentication slice.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import bcrypt from "https://esm.sh/bcryptjs@3.0.3";
import { SignJWT, jwtVerify } from "https://esm.sh/jose@6.2.4";

type Role = "CUSTOMER" | "AGENT";
export const AUTH_BUILD_ID = "auth-route-v2-438ff05";
type User = { id: string; email: string | null; phone: string | null; firebaseUid: string | null; passwordHash: string | null; name: string | null; role: Role; isSuspended: boolean };
const json = (body: Record<string, unknown>, status = 200) => new Response(JSON.stringify({ ...body, buildId: AUTH_BUILD_ID }), { status, headers: { "content-type": "application/json", "x-bookamigo-build": AUTH_BUILD_ID } });
const env = (name: string) => { const value = Deno.env.get(name); if (!value) throw new Error(`Missing ${name}`); return value; };
const client = () => createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"), { auth: { autoRefreshToken: false, persistSession: false } });
const sessionKey = () => new TextEncoder().encode(env("JWT_SECRET"));
const publicUser = (user: User, token: string) => ({ token, user: { id: user.id, email: user.email, phone: user.phone, name: user.name, role: user.role } });
async function sign(user: User) { return new SignJWT({ role: user.role, isSuspended: user.isSuspended }).setProtectedHeader({ alg: "HS256" }).setSubject(user.id).setIssuedAt().setExpirationTime("7d").sign(sessionKey()); }
async function verify(token: string) { const result = await jwtVerify(token, sessionKey(), { algorithms: ["HS256"] }); if (typeof result.payload.sub !== "string" || !result.payload.role) throw new Error("Invalid session payload."); return { userId: result.payload.sub, role: result.payload.role as Role, isSuspended: Boolean(result.payload.isSuspended) }; }
async function userById(id: string) { const { data, error } = await client().from("User").select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended").eq("id", id).maybeSingle(); if (error) throw error; return data as User | null; }
async function emailLogin(body: { email?: string; password?: string }) {
  if (typeof body.email !== "string" || typeof body.password !== "string") return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Email and password are required." } }, 400);
  const { data, error } = await client().from("User").select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,AgentProfile(status)").eq("email", body.email.trim().toLowerCase()).maybeSingle();
  if (error) throw error;
  const user = data as (User & { AgentProfile?: { status: string } | null }) | null;
  if (!user || !user.passwordHash || user.isSuspended || !(await bcrypt.compare(body.password, user.passwordHash))) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid email or password." } }, 401);
  if (user.role === "AGENT" && user.AgentProfile?.status !== "APPROVED") return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional account is not approved." } }, 403);
  return json({ ok: true, data: publicUser(user, await sign(user)) });
}
async function session(token: string | null) { if (!token) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Authentication token is required." } }, 401); try { const claims = await verify(token); const user = await userById(claims.userId); if (!user || user.isSuspended) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Account is inactive or suspended." } }, 401); return json({ ok: true, data: publicUser(user, await sign(user)) }); } catch { return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired session token." } }, 401); } }
async function otpExchange(_body: unknown) { return json({ ok: false, error: { code: "PROVIDER_UNAVAILABLE", message: "OTP exchange is not enabled on Edge until its atomic rate-limit function is deployed." } }, 503); }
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
    if (path === "login") return await emailLogin(body);
    if (path === "otp") return await otpExchange(body);
    if (path === "session" || path === "refresh") return await session(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    if (path === "logout") return json({ ok: true, data: { signedOut: true } });
    return json({ ok: false, error: { code: "NOT_FOUND", message: "Authentication route not found." } }, 404);
  } catch {
    return json({ ok: false, error: { code: "INTERNAL_ERROR", message: "Authentication service is temporarily unavailable." } }, 500);
  }
}

if (import.meta.main) Deno.serve(handleRequest);
