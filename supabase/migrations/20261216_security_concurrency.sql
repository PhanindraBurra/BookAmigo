-- BookAmigo additive security/concurrency migration. Apply only after owner review.
-- This file is intentionally separate from rollback SQL and is safe to run once.
ALTER TABLE "User" ADD COLUMN IF NOT EXISTS "isDeleted" boolean NOT NULL DEFAULT false;
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "idempotencyKey" text;
CREATE UNIQUE INDEX IF NOT EXISTS "Booking_customerId_idempotencyKey_key"
  ON "Booking" ("customerId", "idempotencyKey")
  WHERE "idempotencyKey" IS NOT NULL;

-- Keep direct client access closed; application functions use the service role and
-- existing RLS policies. No privileged grant is added by this migration.
COMMENT ON COLUMN "User"."isDeleted" IS 'Tombstone used to reject future authentication while retaining financial records.';
COMMENT ON COLUMN "Booking"."idempotencyKey" IS 'Client mutation key scoped to customer; prevents duplicate booking creation.';
