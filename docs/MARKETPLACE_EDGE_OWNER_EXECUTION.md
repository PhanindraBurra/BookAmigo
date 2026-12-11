# Marketplace Edge owner execution

This package is prepared for the existing BookAmigo development project. No remote SQL or function deployment is performed by the repository workflow.

## Ordered SQL Editor execution

Apply only after reviewing the complete forward set in this order:

1. `supabase/migrations/20261210_auth_rate_limit_rpc.sql` (only if not already confirmed applied)
2. `supabase/migrations/20261210_marketplace_atomic_rpc.sql`
3. `supabase/migrations/20261211_marketplace_booking_rpc.sql`
4. `supabase/migrations/20261211_marketplace_booking_lifecycle_rpc.sql`
5. `supabase/migrations/20261211_customer_engagement_rpc.sql`

Rollback files are intentionally outside migration discovery:

- `supabase/rollback/20261210_marketplace_atomic_rpc.rollback.sql`
- `supabase/rollback/20261211_marketplace_booking_rpc.rollback.sql`
- `supabase/rollback/20261211_marketplace_booking_lifecycle_rpc.rollback.sql`
- `supabase/rollback/20261211_customer_engagement_rpc.rollback.sql`

Confirm applied migrations in Supabase before execution; do not re-run confirmed migrations blindly.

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

## Owner-authenticated execution

Read-only migration status check in the Supabase SQL Editor:

```sql
select version from supabase_migrations.schema_migrations order by version;
```

After confirming the forward SQL is approved and applied, run from the repository root in authenticated PowerShell:

```powershell
$env:SUPABASE_ACCESS_TOKEN = '<owner-token-in-this-session-only>'
& .\scripts\deploy-marketplace-verified.ps1 -Preflight
& .\scripts\deploy-marketplace-verified.ps1
```

Hosted smoke tests must then verify `/functions/v1/marketplace/health`, customer categories/services/slots, customer booking history, participant chat, notifications, and professional earnings/availability using real JWTs. Do not paste tokens into committed files or command history shared with the project.

## Acceptance boundary

Local handler and regression tests do not replace hosted PostgreSQL concurrency verification. Hosted acceptance must verify overlapping booking rejection, idempotency replay, lifecycle ownership, cancellation/rescheduling conflicts and rollback behavior after the approved SQL is applied.

## External owner checklist

- Supabase: apply only reviewed forward SQL, then run the Marketplace deployment script with the authenticated project token.
- Firebase: confirm Phone Auth/FCM fingerprints, India SMS region, fictional test numbers and FCM server configuration.
- Razorpay: provide Test Mode server credentials only; keep Live Mode disabled.
- Google Maps: provide approved Android/iOS/browser key restrictions and API key.
- iOS: provide a macOS runner, Apple signing identity, bundle identifier, APNs capability and Firebase iOS configuration.
- iOS API configuration: add HTTPS `BOOKAMIGO_API_BASE_URL` and optional HTTPS `BOOKAMIGO_MARKETPLACE_BASE_URL` to the iOS app Info.plist/build settings; the shared `MainViewController` rejects non-HTTPS Marketplace origins.
- Admin Web: approve the HTTPS hosting target and inject server-only Supabase/FCM/payment secrets.

## Migration security reconciliation

The ordered forward set continues through 20261216_security_concurrency.sql:
20261212_agent_breaks.sql, 20261212_schedule_atomic_rpc.sql,
20261213_live_location.sql, 20261214_notification_preferences.sql,
20261215_support_tickets.sql, then 20261216_security_concurrency.sql.
The 20261216 rollback remains outside automatic forward discovery at
supabase/migrations/rollback/20261216_security_concurrency.rollback.sql.

The 20261213-20261215 tables are service-role-only by explicit revoke/grant.
Run scripts/verify-migration-security.sql in the approved development SQL
Editor to reconcile applied versions, RLS state, private-table grants, and
RPC execution grants. This check is read-only and is not run remotely here.
The next additive correction is 20261217_authoritative_mobile_contracts.sql,
with rollback in the separate rollback directory. It adds the transactional
live-location/account-deletion RPCs and private-table grants; it does not
replace or reapply confirmed migration history.
20261217_authoritative_mobile_contracts.sql is the final additive correction
in this batch; review it after 20261216 and before Edge deployment.
