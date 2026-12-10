import { assertEquals } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { AUTH_BUILD_ID, handleRequest, routePath } from "./index.ts";

Deno.test("auth routing normalizes Supabase function URL shapes exactly", () => {
  assertEquals(routePath("https://x.supabase.co/functions/v1/auth/health"), "health");
  assertEquals(routePath("https://x.supabase.co/auth/health"), "health");
  assertEquals(routePath("https://x.supabase.co/functions/v1/auth/login"), "login");
  assertEquals(routePath("https://x.supabase.co/functions/v1/auth/session/extra"), "session/extra");
});

Deno.test("auth handler exposes only GET health and rejects ambiguous methods/routes", async () => {
  const health = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/health", { method: "GET" }));
  assertEquals(health.status, 200);
  assertEquals((await health.json()).buildId, AUTH_BUILD_ID);
  const postHealth = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/health", { method: "POST", body: "{}" }));
  assertEquals(postHealth.status, 404);
  const putHealth = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/health", { method: "PUT" }));
  assertEquals(putHealth.status, 405);
  const unknown = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/session/extra", { method: "POST", body: "{}" }));
  assertEquals(unknown.status, 404);
  assertEquals((await unknown.json()).buildId, AUTH_BUILD_ID);
});
