-- Rollback helper for Screen 14 & Screen 15 migration.
-- Drops additive chat dedup index and nullable columns cleanly.
DROP INDEX IF EXISTS public."ChatMessage_booking_sender_clientMsg_key";
ALTER TABLE public."ChatMessage" DROP COLUMN IF EXISTS "clientMessageId";
ALTER TABLE public."Booking"
  DROP COLUMN IF EXISTS "serviceAddressLabel",
  DROP COLUMN IF EXISTS "serviceAddressLine1",
  DROP COLUMN IF EXISTS "serviceAddressLandmark",
  DROP COLUMN IF EXISTS "serviceAddressCity",
  DROP COLUMN IF EXISTS "serviceAddressPincode",
  DROP COLUMN IF EXISTS "serviceAddressLat",
  DROP COLUMN IF EXISTS "serviceAddressLng";
