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

Deno.test("register rejects invalid input and missing terms acceptance before DB access", async () => {
  const noTerms = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/register", {
    method: "POST",
    body: JSON.stringify({ email: "customer@example.com", password: "password123", name: "Test Customer", role: "CUSTOMER", termsAccepted: false }),
  }));
  assertEquals(noTerms.status, 400);
  assertEquals((await noTerms.json()).error.code, "TERMS_REQUIRED");

  const shortPass = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/register", {
    method: "POST",
    body: JSON.stringify({ email: "customer@example.com", password: "short", name: "Test Customer", termsAccepted: true }),
  }));
  assertEquals(shortPass.status, 400);
  assertEquals((await shortPass.json()).error.code, "VALIDATION_ERROR");
});

Deno.test("me route requires valid bearer access token", async () => {
  const missing = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/me", { method: "GET" }));
  assertEquals(missing.status, 401);
});

Deno.test("register/check and login validate phone/email identifier formats before DB access", async () => {
  const badPhoneCheck = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/register/check", {
    method: "POST",
    body: JSON.stringify({ name: "Alex", email: "alex@example.com", phone: "123", password: "password123", termsAccepted: true }),
  }));
  assertEquals(badPhoneCheck.status, 400);
  assertEquals((await badPhoneCheck.json()).error.code, "VALIDATION_ERROR");

  const badLoginId = await handleRequest(new Request("https://x.supabase.co/functions/v1/auth/login", {
    method: "POST",
    body: JSON.stringify({ identifier: "not-email-or-phone", password: "password123" }),
  }));
  assertEquals(badLoginId.status, 400);
  assertEquals((await badLoginId.json()).error.code, "VALIDATION_ERROR");
});
