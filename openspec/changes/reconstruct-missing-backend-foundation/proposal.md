# Proposal: Reconstruct Missing Backend Foundation

## Why
The original `bookamigocode-main` archive is the only available source and omits `src/lib/` (25 imported modules), `src/actions/`, `src/app/api/`, `prisma/` (schema & migrations), `package-lock.json`, and `.env.example`. The project owner has approved safe, specification-driven backend reconstruction.

## Scope
- Reconstruct the 25 missing `@/lib/*` modules, required API route handlers (`/api/v1/*`), and Prisma/Supabase PostgreSQL schema.
- Preserve all existing `src/app/` and `src/components/` source code and working UI contracts.
- Implement a modular monolith separating HTTP handlers, server actions, domain services, repositories, validation (`zod`), and external provider adapters (Razorpay, Firebase).
- Do not fabricate business rules (commissions, cancellation fees, taxes, refund windows); gate them on owner approval.
- Do not request external API keys or connect to production Supabase during specification/local mock phases.

## Acceptance Criteria
1. All 25 `@/lib/*` imports resolve cleanly with strict TypeScript types.
2. `npm run lint` and `npm run build` pass in an isolated local environment.
3. Server-side authorization enforces Customer, Professional, and Admin roles on every mutation.
4. Booking slot reservation and payment/wallet/payout operations use atomic database transactions and idempotency keys.
5. Zero secrets in code, logs, or client bundles; `.env.example` contains placeholders only.
6. Marketplace deployment resolves an existing Node 24 runtime explicitly, fails closed after every Deno/Node/CLI gate, verifies the intended Supabase project, and accepts hosted health only when HTTP 200 and the source-derived build ID match.
7. Deployment diagnostics include only project, route, status, expected build ID, actual build ID, and sanitized failure reason; access tokens are never printed or persisted.
8. The verified deployment script resolves Node 24 explicitly, validates the pinned CLI help before deployment, fails closed after every native command, retries only transient hosted health failures within a bounded window, and rejects persistent build-ID mismatches.
9. Native informational stderr from successful CLI/Deno/Node commands does not abort deployment; nonzero native exit codes and independent project, response, health, and build-ID checks remain fatal.
