import { handleRequest, MARKETPLACE_BUILD_ID } from "./index.ts";
function assertEquals(actual: unknown, expected: unknown) { if (actual !== expected) throw new Error(`Expected ${String(expected)}, received ${String(actual)}`); }

Deno.test("marketplace health supports both hosted function path shapes", async () => {
  const hosted = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/health"));
  assertEquals(hosted.status, 200);
  assertEquals((await hosted.json()).buildId, MARKETPLACE_BUILD_ID);
  const local = await handleRequest(new Request("https://x.supabase.co/marketplace/health"));
  assertEquals(local.status, 200);
});

Deno.test("marketplace routes reject unsafe methods and ambiguous paths", async () => {
  const post = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/categories", { method: "POST", body: "{}" }));
  assertEquals(post.status, 405);
  const nested = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/services/extra"));
  assertEquals(nested.status, 404);
});

Deno.test("marketplace database failures fail closed without leaking details", async () => {
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/categories"));
  assertEquals(response.status, 500);
  assertEquals((await response.json()).error.message, "Marketplace service is temporarily unavailable.");
});

Deno.test("protected profile and address routes reject missing authentication", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const profile = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/profile"));
  assertEquals(profile.status, 401);
  const addresses = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/addresses"));
  assertEquals(addresses.status, 401);
  const defaultAddress = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/addresses/a1/default", { method: "POST" }));
  assertEquals(defaultAddress.status, 401);
  const bookings = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings", { method: "POST", body: "{}" }));
  assertEquals(bookings.status, 401);
});

Deno.test("booking detail and lifecycle routes require authentication before database access", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const detail = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1"));
  assertEquals(detail.status, 401);
  const cancel = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/cancel", { method: "POST" }));
  assertEquals(cancel.status, 401);
  const reschedule = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/reschedule", { method: "POST", body: "{}" }));
  assertEquals(reschedule.status, 401);
  const transition = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/jobs/b1/status", { method: "POST", body: "{}" }));
  assertEquals(transition.status, 401);
});

Deno.test("lifecycle paths reject unsupported methods without invoking protected operations", async () => {
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/cancel"));
  assertEquals(response.status, 404);
});

Deno.test("wallet and notifications are protected and role-scoped", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const wallet = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/wallet"));
  assertEquals(wallet.status, 401);
  const notifications = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/notifications"));
  assertEquals(notifications.status, 401);
});

Deno.test("duration-aware slots are protected before schedule or quotation queries", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/slots?agentId=a1&serviceId=s1&date=2026-12-12&durationMins=120"));
  assertEquals(response.status, 401);
});

Deno.test("coupon and chat routes fail closed before data access", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const coupon = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/coupons/validate", { method: "POST", body: JSON.stringify({ code: "WELCOME" }) }));
  assertEquals(coupon.status, 401);
  const chat = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/messages"));
  assertEquals(chat.status, 401);
});

Deno.test("notification read mutation is authenticated before ownership lookup", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/notifications/n1/read", { method: "POST" }));
  assertEquals(response.status, 401);
});

Deno.test("chat send rejects unauthenticated mutations before writing", async () => {
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/messages", { method: "POST", body: JSON.stringify({ body: "hello" }) }));
  assertEquals(response.status, 401);
});

Deno.test("professional earnings and availability are role-protected", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const earnings = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/earnings"));
  const availability = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/availability"));
  assertEquals(earnings.status, 401);
  assertEquals(availability.status, 401);
});

Deno.test("professional schedule and break mutations require authenticated role", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const schedule = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/schedule"));
  const createBreak = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/schedule/breaks", { method: "POST", body: JSON.stringify({ dayOfWeek: 1, startTime: "12:00", endTime: "13:00" }) }));
  const deleteBreak = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/agent/schedule/breaks/b1", { method: "DELETE" }));
  assertEquals(schedule.status, 401);
  assertEquals(createBreak.status, 401);
  assertEquals(deleteBreak.status, 401);
});

Deno.test("review retrieval is authenticated before ownership lookup", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const response = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/review"));
  assertEquals(response.status, 401);
});

Deno.test("review submission and favourites are protected before mutation", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const review = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/bookings/b1/review", { method: "POST", body: JSON.stringify({ rating: 5 }) }));
  const favorites = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/customer/favorites"));
  assertEquals(review.status, 401);
  assertEquals(favorites.status, 401);
});

Deno.test("new hosted mobile contracts authenticate before data access", async () => {
  Deno.env.set("JWT_SECRET", "test-only-secret");
  const paths = [
    ["/customer/bookings/b1/payment", "GET"],
    ["/customer/bookings/b1/payment", "POST"],
    ["/customer/bookings/b1/payment/verify", "POST"],
    ["/customer/bookings/b1/payment/fail", "POST"],
    ["/customer/bookings/b1/location", "GET"],
    ["/agent/bookings/b1/location", "POST"],
    ["/agent/payout-method", "GET"],
    ["/notifications/preferences", "GET"],
    ["/support/tickets", "GET"],
    ["/account/delete", "DELETE"],
  ] as const;
  for (const [path, method] of paths) {
    const response = await handleRequest(new Request(`https://x.supabase.co/functions/v1/marketplace${path}`, { method }));
    assertEquals(response.status, 401);
  }
});

Deno.test("razorpay webhook rejects missing or invalid signatures", async () => {
  Deno.env.set("RAZORPAY_WEBHOOK_SECRET", "test-webhook-secret");
  const missingSig = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/webhooks/razorpay", {
    method: "POST",
    body: JSON.stringify({ event: "payment.captured" }),
  }));
  assertEquals(missingSig.status, 401);
  const badSig = await handleRequest(new Request("https://x.supabase.co/functions/v1/marketplace/webhooks/razorpay", {
    method: "POST",
    headers: { "x-razorpay-signature": "deadbeef" },
    body: JSON.stringify({ event: "payment.captured" }),
  }));
  assertEquals(badSig.status, 401);
});
