-- Rollback only if the migration has not been relied upon by deployed clients.
DROP INDEX IF EXISTS "Booking_customerId_idempotencyKey_key";
ALTER TABLE "Booking" DROP COLUMN IF EXISTS "idempotencyKey";
ALTER TABLE "User" DROP COLUMN IF EXISTS "isDeleted";
