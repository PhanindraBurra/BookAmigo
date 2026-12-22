export type Claims = { userId: string; role: "CUSTOMER" | "AGENT"; isSuspended: boolean; kind: "access" };
function decode(value: string): string { const normalized = value.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(value.length / 4) * 4, "="); return new TextDecoder().decode(Uint8Array.from(atob(normalized), (c) => c.charCodeAt(0))); }
function bytes(value: string): ArrayBuffer { const normalized = value.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(value.length / 4) * 4, "="); return Uint8Array.from(atob(normalized), (c) => c.charCodeAt(0)).buffer as ArrayBuffer; }
export async function verifyBookAmigoJwt(request: Request): Promise<Claims> {
  const raw = request.headers.get("authorization")?.replace(/^Bearer\s+/i, "");
  const secret = Deno.env.get("JWT_SECRET");
  if (!raw || !secret) throw new Error("UNAUTHORIZED");
  const parts = raw.split(".");
  if (parts.length !== 3) throw new Error("UNAUTHORIZED");
  const payload = JSON.parse(decode(parts[1])) as Record<string, unknown>;
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]);
  const valid = await crypto.subtle.verify("HMAC", key, bytes(parts[2]), new TextEncoder().encode(`${parts[0]}.${parts[1]}`));
  if (!valid || (typeof payload.exp === "number" && payload.exp <= Math.floor(Date.now() / 1000)) || payload.kind !== "access") throw new Error("UNAUTHORIZED");
  if (typeof payload.sub !== "string") throw new Error("UNAUTHORIZED");
  const role = payload.role;
  if (role !== "CUSTOMER" && role !== "AGENT") throw new Error("UNAUTHORIZED");
  if (payload.isSuspended === true) throw new Error("SUSPENDED");

  // A valid signature is not sufficient: account state is authoritative in the
  // database so suspension, deletion, and role changes revoke old tokens.
  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !serviceKey) throw new Error("UNAUTHORIZED");
  const response = await fetch(`${url}/rest/v1/User?select=id,role,isSuspended,isDeleted&id=eq.${encodeURIComponent(payload.sub)}&limit=1`, {
    headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` },
  });
  if (!response.ok) throw new Error("UNAUTHORIZED");
  const rows = await response.json() as Array<{ id: string; role: string; isSuspended: boolean; isDeleted: boolean }>;
  const user = rows[0];
  if (!user || user.isDeleted || user.isSuspended || user.role !== role) throw new Error("UNAUTHORIZED");
  if (role === "AGENT") {
    const approval = await fetch(`${url}/rest/v1/AgentProfile?select=status&userId=eq.${encodeURIComponent(payload.sub)}&limit=1`, { headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` } });
    const profiles = approval.ok ? await approval.json() as Array<{ status: string }> : [];
    if (profiles[0]?.status !== "APPROVED") throw new Error("UNAUTHORIZED");
  }
  return { userId: user.id, role, isSuspended: false, kind: "access" as const };
}

export async function verifyAgentOnboardingJwt(request: Request): Promise<Claims> {
  const raw = request.headers.get("authorization")?.replace(/^Bearer\s+/i, "");
  const secret = Deno.env.get("JWT_SECRET");
  if (!raw || !secret) throw new Error("UNAUTHORIZED");
  const parts = raw.split(".");
  if (parts.length !== 3) throw new Error("UNAUTHORIZED");
  const payload = JSON.parse(decode(parts[1])) as Record<string, unknown>;
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]);
  const valid = await crypto.subtle.verify("HMAC", key, bytes(parts[2]), new TextEncoder().encode(`${parts[0]}.${parts[1]}`));
  if (!valid || (typeof payload.exp === "number" && payload.exp <= Math.floor(Date.now() / 1000)) || payload.kind !== "access") throw new Error("UNAUTHORIZED");
  if (typeof payload.sub !== "string" || payload.role !== "AGENT") throw new Error("FORBIDDEN_ROLE");
  if (payload.isSuspended === true) throw new Error("SUSPENDED");

  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !serviceKey) throw new Error("UNAUTHORIZED");
  const response = await fetch(`${url}/rest/v1/User?select=id,role,isSuspended,isDeleted&id=eq.${encodeURIComponent(payload.sub)}&limit=1`, {
    headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` },
  });
  if (!response.ok) throw new Error("UNAUTHORIZED");
  const rows = await response.json() as Array<{ id: string; role: string; isSuspended: boolean; isDeleted: boolean }>;
  const user = rows[0];
  if (!user || user.isDeleted || user.isSuspended || user.role !== "AGENT") throw new Error("FORBIDDEN_ROLE");

  const profileRes = await fetch(`${url}/rest/v1/AgentProfile?select=id,status&userId=eq.${encodeURIComponent(payload.sub)}&limit=1`, {
    headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` },
  });
  const profiles = profileRes.ok ? await profileRes.json() as Array<{ id: string; status: string }> : [];
  if (!profiles[0] || profiles[0].status === "SUSPENDED") throw new Error("SUSPENDED");

  return { userId: user.id, role: "AGENT" as const, isSuspended: false, kind: "access" as const };
}
