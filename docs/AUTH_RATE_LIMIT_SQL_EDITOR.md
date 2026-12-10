# Authentication rate-limit migration

Run only `supabase/migrations/20261210_auth_rate_limit_rpc.sql` in the BookAmigo development project SQL Editor after reviewing its result.

The rollback is manual and intentionally stored at `supabase/rollback/20261210_auth_rate_limit_rpc.rollback.sql`, outside Supabase migration discovery.

After execution, verify the function exists with the expected five-argument signature and that only `service_role` has EXECUTE permission. Do not mark the migration as applied by editing migration history; reconcile it through the normal Supabase migration workflow after the SQL Editor execution.
