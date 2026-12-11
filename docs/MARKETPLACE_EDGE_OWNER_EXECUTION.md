# Marketplace Edge owner execution

This package is prepared for the existing BookAmigo development project. No remote SQL or function deployment is performed by the repository workflow.

## Ordered SQL Editor execution

Apply only after reviewing the complete forward set in this order:

1. `supabase/migrations/20261210_marketplace_atomic_rpc.sql`
2. `supabase/migrations/20261211_marketplace_booking_rpc.sql`
3. `supabase/migrations/20261211_marketplace_booking_lifecycle_rpc.sql`

Rollback files are intentionally outside migration discovery:

- `supabase/rollback/20261210_marketplace_atomic_rpc.rollback.sql`
- `supabase/rollback/20261211_marketplace_booking_rpc.rollback.sql`
- `supabase/rollback/20261211_marketplace_booking_lifecycle_rpc.rollback.sql`

Each function uses `SECURITY DEFINER`, `search_path = public`, ownership checks, row locks for booking mutations, restricted execution grants and server-side pricing. Do not run rollback SQL unless explicitly reverting the corresponding forward change.

## Local verification

```powershell
$deno = 'C:\Users\venuc\AppData\Local\npm-cache\_npx\05b6ef7b13673c57\node_modules\deno\deno.exe'
& $deno check --no-config supabase/functions/marketplace/index.ts
& $deno test --no-config --allow-env supabase/functions/marketplace/index_test.ts
$env:BOOKAMIGO_GRADLE_USER_HOME = (Join-Path (Get-Location) '.gradle-quality-cache')
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-bookamigo.ps1 -Scope mobile
```

The marketplace deployment script requires an owner-authenticated `SUPABASE_ACCESS_TOKEN` and stops before cloud changes when it is absent. Use `-Preflight` for local checks and `-VerifyOnly` for an existing deployment.

## Acceptance boundary

Local handler and regression tests do not replace hosted PostgreSQL concurrency verification. Hosted acceptance must verify overlapping booking rejection, idempotency replay, lifecycle ownership, cancellation/rescheduling conflicts and rollback behavior after the approved SQL is applied.
