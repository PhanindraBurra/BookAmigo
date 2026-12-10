# Supabase Edge Functions compatibility boundary

## Result

The existing Next.js authentication API is **not safe to deploy unchanged** as a Supabase Edge Function.

### Compatible with Edge/Deno

- `jose` JWT signing and verification primitives, including Firebase Secure Token JWKS verification.
- Firebase FCM HTTP v1 calls using `fetch` and service-account JWT construction.
- Zod request validation and the existing response-envelope shapes.
- Stateless role/ownership checks after a verified session payload.

### Node-specific and requiring an adapter

- `@prisma/client` with `@prisma/adapter-pg` and `pg.Pool` in `src/lib/db.ts`; the current implementation opens a Node PostgreSQL pool and cannot be imported by Deno Edge unchanged.
- Next.js `next/headers` cookie access in `getSession()`; Edge Functions must read/write the request/response cookie explicitly.
- `bcryptjs` password verification must be validated in the Deno runtime before any password-login migration. It must not be replaced with plaintext comparison or a weaker hash path.
- Next.js route handlers and `NextRequest`/`NextResponse`; the contract can be preserved, but the handler must be rewritten around `Request`/`Response`.

## Safe deployment decision

Do not deploy the current authentication source to Supabase Edge Functions. The existing Next.js service remains the canonical rollback path. A future Edge authentication package needs a Deno-tested Supabase client adapter, explicit cookie/session handling, and parity tests against the current email/password and Firebase token-exchange contracts before deployment.

No Supabase function was deployed, no migration ran, and no user/password data changed during this assessment.

## Required next implementation package

1. Build a Deno-compatible adapter against the existing Supabase project using server-only function secrets.
2. Port only the health, email login, Firebase token exchange, session verification and logout handlers.
3. Run contract, account-isolation, rate-limit and token tests against a local function runtime.
4. Deploy to the development project only after owner approval and successful parity tests.
5. Expand marketplace functions incrementally; keep Admin Web on Next.js until parity is proven.
