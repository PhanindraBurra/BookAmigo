# Edge authentication migration approval

The Edge OTP exchange is intentionally fail-closed until this additive RPC is approved and applied to BookAmigo-Dev.

- Forward SQL: `supabase/migrations/20261210_otp_rate_limit_rpc.sql`
- Rollback SQL: `supabase/migrations/20261210_otp_rate_limit_rpc.rollback.sql`
- Impact: adds one `SECURITY DEFINER` function; no tables, rows, passwords, grants or existing policies are changed. Execution is restricted to `service_role`.
- Safety: preserves the existing atomic 60-second/10-attempt counter update and returns only a boolean.
- Owner/database approval is required before application.
