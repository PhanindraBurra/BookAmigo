-- Additive migration for Screen 14 (Customer Booking Address Snapshot) & Screen 15 (Customer-Agent Chat)
-- Preserves existing Booking, Address, and ChatMessage records while ensuring immutable booking destinations
-- and idempotent duplicate-free chat messages.

ALTER TABLE public."Booking"
  ADD COLUMN IF NOT EXISTS "serviceAddressLabel" text NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressLine1" text NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressLandmark" text NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressCity" text NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressPincode" text NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressLat" double precision NULL,
  ADD COLUMN IF NOT EXISTS "serviceAddressLng" double precision NULL;

-- Backfill existing bookings with snapshot of their linked Address row
UPDATE public."Booking" b
SET
  "serviceAddressLabel" = a.label,
  "serviceAddressLine1" = a.line1,
  "serviceAddressLandmark" = a.landmark,
  "serviceAddressCity" = a.city,
  "serviceAddressPincode" = a.pincode,
  "serviceAddressLat" = a.lat,
  "serviceAddressLng" = a.lng
FROM public."Address" a
WHERE b."addressId" = a.id
  AND b."serviceAddressLine1" IS NULL;

-- Snapshot selected Customer address automatically when creating a booking
CREATE OR REPLACE FUNCTION public.bookamigo_create_booking(
  p_customer_id text,
  p_service_id text,
  p_agent_id text,
  p_address_id text,
  p_scheduled_at timestamptz,
  p_duration_mins integer,
  p_notes text,
  p_idempotency_key text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_service record;
  v_addr record;
  v_booking record;
  v_total integer;
BEGIN
  IF p_scheduled_at <= now() THEN
    RAISE EXCEPTION 'BOOKING_IN_PAST';
  END IF;

  PERFORM pg_advisory_xact_lock(hashtext(p_customer_id || ':' || coalesce(p_agent_id, '')));

  IF p_duration_mins < 30 OR p_duration_mins > 480 THEN
    RAISE EXCEPTION 'INVALID_DURATION';
  END IF;

  IF exists (
    SELECT 1 FROM public."BookingRequestIdempotency"
    WHERE "key" = p_idempotency_key AND "customerId" = p_customer_id
  ) THEN
    SELECT b.* INTO v_booking
    FROM public."Booking" b
    JOIN public."BookingRequestIdempotency" i ON i."bookingId" = b.id
    WHERE i."key" = p_idempotency_key AND i."customerId" = p_customer_id;
    RETURN to_jsonb(v_booking);
  END IF;

  SELECT s.* INTO v_service FROM public."Service" s WHERE s.id = p_service_id AND s."isActive" = true FOR SHARE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'SERVICE_NOT_FOUND';
  END IF;

  SELECT a.* INTO v_addr FROM public."Address" a WHERE a.id = p_address_id AND a."userId" = p_customer_id;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'ADDRESS_NOT_OWNED';
  END IF;

  IF p_agent_id IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM public."AgentProfile" a
    WHERE a.id = p_agent_id AND a.status = 'APPROVED' AND a."verificationStatus" = 'APPROVED'
  ) THEN
    RAISE EXCEPTION 'AGENT_NOT_APPROVED';
  END IF;

  v_total := round(v_service."basePrice" * p_duration_mins / 60.0);

  IF p_agent_id IS NOT NULL AND EXISTS (
    SELECT 1 FROM public."Booking" b
    WHERE b."agentId" = p_agent_id
      AND b.status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','ON_THE_WAY','ARRIVED','IN_PROGRESS')
      AND b."scheduledAt" < p_scheduled_at + make_interval(mins => p_duration_mins)
      AND b."scheduledAt" + make_interval(mins => coalesce(b."durationMins", 60)) > p_scheduled_at
  ) THEN
    RAISE EXCEPTION 'SLOT_UNAVAILABLE';
  END IF;

  INSERT INTO public."Booking" (
    id, "customerId", "agentId", "serviceId", "addressId",
    "serviceAddressLabel", "serviceAddressLine1", "serviceAddressLandmark",
    "serviceAddressCity", "serviceAddressPincode", "serviceAddressLat", "serviceAddressLng",
    "scheduledAt", "durationMins", status, "totalAmount", "hourlyRate", notes, "createdAt", "updatedAt"
  )
  VALUES (
    gen_random_uuid()::text, p_customer_id, p_agent_id, p_service_id, p_address_id,
    v_addr.label, v_addr.line1, v_addr.landmark,
    v_addr.city, v_addr.pincode, v_addr.lat, v_addr.lng,
    p_scheduled_at, p_duration_mins, 'PENDING_PAYMENT', v_total, v_service."basePrice", p_notes, now(), now()
  )
  RETURNING * INTO v_booking;

  INSERT INTO public."BookingRequestIdempotency" ("key", "customerId", "bookingId")
  VALUES (p_idempotency_key, p_customer_id, v_booking.id);

  RETURN to_jsonb(v_booking);
END;
$$;

-- Add idempotent clientMessageId to ChatMessage to prevent duplicate sends/retries
ALTER TABLE public."ChatMessage"
  ADD COLUMN IF NOT EXISTS "clientMessageId" text NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "ChatMessage_booking_sender_clientMsg_key"
  ON public."ChatMessage" ("bookingId", "senderId", "clientMessageId")
  WHERE "clientMessageId" IS NOT NULL;
