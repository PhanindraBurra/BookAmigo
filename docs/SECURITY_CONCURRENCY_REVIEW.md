# Security and concurrency correction review

## Applied source corrections

- `User.isDeleted` is an additive tombstone. Next.js guards and Edge session
  validation reject deleted or suspended accounts, and account deletion removes
  device tokens while retaining bookings and financial records.
- Supabase marketplace JWT verification now checks the current `User` row and,
  for professionals, the current approved `AgentProfile` status.
- Next.js booking creation accepts a scoped idempotency key and runs inside a
  serializable transaction. The Supabase RPC remains authoritative for Edge.
- Live-location writes use a single conditional PostgreSQL upsert so an older
  update cannot overwrite a newer one.
- Wallet and payout totals are aggregated from complete authoritative tables.
  Raw bank credentials are rejected until an approved encrypted
  vault/provider-reference integration exists; UPI remains supported and masked.

## Owner-only database verification

Run `scripts/verify-booking-concurrency.sql` only in the approved development
database. It is not executed by this change and contains placeholders rather
than credentials.

## Remaining external checks

Hosted migration status, PostgreSQL concurrent-session execution, RLS/grant
inspection, and Edge deployment remain owner-controlled. Android/iOS runtime
verification remains pending by explicit owner instruction.
