-- Screen 16 (Service Settings) & Screen 17 (Agent Availability) Synchronization Migration
-- Preserves existing Customer/Agent tables cleanly and makes Customer booking + dispatch respect Agent services, rates, radius, working hours, breaks, and holidays/time-off.

ALTER TABLE public."AgentTimeOff"
  ADD COLUMN IF NOT EXISTS "kind" TEXT NOT NULL DEFAULT 'TIME_OFF',
  ADD COLUMN IF NOT EXISTS "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW();

ALTER TABLE public."AgentTimeOff"
  DROP CONSTRAINT IF EXISTS "AgentTimeOff_kind_check";

ALTER TABLE public."AgentTimeOff"
  ADD CONSTRAINT "AgentTimeOff_kind_check"
  CHECK ("kind" IN ('HOLIDAY', 'TIME_OFF'));

CREATE INDEX IF NOT EXISTS "AgentTimeOff_agentId_startAt_endAt_idx"
  ON public."AgentTimeOff" ("agentId", "startAt", "endAt");

-- Atomic weekly working schedule save with accepted-booking & break boundary protection
CREATE OR REPLACE FUNCTION public.bookamigo_save_weekly_schedule(
  p_agent_id TEXT,
  p_days JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_item JSONB;
  v_day INTEGER;
  v_start TEXT;
  v_end TEXT;
  v_closed BOOLEAN;
  v_seen INTEGER[] := '{}'::INTEGER[];
  v_conflict RECORD;
  v_b_start TIMESTAMPTZ;
  v_b_end TIMESTAMPTZ;
  v_b_start_local TIMESTAMP;
  v_b_end_local TIMESTAMP;
  v_b_start_hm TEXT;
  v_b_end_hm TEXT;
  v_b_dow INTEGER;
BEGIN
  IF p_days IS NULL OR jsonb_typeof(p_days) <> 'array' OR jsonb_array_length(p_days) = 0 THEN
    RAISE EXCEPTION 'INVALID_WEEKLY_SCHEDULE';
  END IF;

  PERFORM pg_advisory_xact_lock(hashtext('agent:' || p_agent_id));

  IF NOT EXISTS (SELECT 1 FROM public."AgentProfile" WHERE "id" = p_agent_id) THEN
    RAISE EXCEPTION 'AGENT_PROFILE_NOT_FOUND';
  END IF;

  FOR v_item IN SELECT * FROM jsonb_array_elements(p_days)
  LOOP
    v_day := (v_item->>'dayOfWeek')::INTEGER;
    v_closed := COALESCE((v_item->>'isClosed')::BOOLEAN, false);
    v_start := COALESCE(BTRIM(v_item->>'startTime'), '09:00');
    v_end := COALESCE(BTRIM(v_item->>'endTime'), '18:00');

    IF v_day IS NULL OR v_day < 0 OR v_day > 6 OR v_day = ANY(v_seen) THEN
      RAISE EXCEPTION 'INVALID_DAY';
    END IF;
    v_seen := array_append(v_seen, v_day);

    IF v_start !~ '^([01][0-9]|2[0-3]):[0-5][0-9]$' OR v_end !~ '^([01][0-9]|2[0-3]):[0-5][0-9]$' THEN
      RAISE EXCEPTION 'INVALID_TIME_FORMAT';
    END IF;
    IF NOT v_closed AND v_end <= v_start THEN
      RAISE EXCEPTION 'INVALID_TIME_RANGE';
    END IF;

    -- Prevent orphaned or out-of-shift breaks
    IF v_closed AND EXISTS (
      SELECT 1 FROM public."AgentBreak" br WHERE br."agentId" = p_agent_id AND br."dayOfWeek" = v_day
    ) THEN
      RAISE EXCEPTION 'BREAK_CONFLICT_CLOSED_DAY:%', v_day;
    END IF;

    IF NOT v_closed AND EXISTS (
      SELECT 1 FROM public."AgentBreak" br
      WHERE br."agentId" = p_agent_id
        AND br."dayOfWeek" = v_day
        AND (br."startTime" < v_start OR br."endTime" > v_end)
    ) THEN
      RAISE EXCEPTION 'BREAK_OUTSIDE_HOURS:%', v_day;
    END IF;

    -- Never silently break existing accepted or active Customer bookings
    FOR v_conflict IN
      SELECT b.id, b."scheduledAt", coalesce(b."durationMins", 60) AS "durationMins"
      FROM public."Booking" b
      WHERE b."agentId" = p_agent_id
        AND b.status IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS')
        AND b."scheduledAt" + make_interval(mins => coalesce(b."durationMins", 60)) > NOW()
    LOOP
      v_b_start := v_conflict."scheduledAt";
      v_b_end := v_conflict."scheduledAt" + make_interval(mins => v_conflict."durationMins");
      v_b_start_local := v_b_start AT TIME ZONE 'Asia/Kolkata';
      v_b_end_local := v_b_end AT TIME ZONE 'Asia/Kolkata';
      v_b_dow := extract(dow FROM v_b_start_local)::INTEGER;
      v_b_start_hm := to_char(v_b_start_local, 'HH24:MI');
      v_b_end_hm := to_char(v_b_end_local, 'HH24:MI');

      IF v_b_dow = v_day AND (
        v_closed
        OR v_b_start_hm < v_start
        OR v_b_end_hm > v_end
        OR v_b_end_local::date <> v_b_start_local::date
      ) THEN
        RAISE EXCEPTION 'SCHEDULE_BOOKING_CONFLICT:%', v_conflict.id;
      END IF;
    END LOOP;

    INSERT INTO public."AgentWeeklyHour" ("id", "agentId", "dayOfWeek", "startTime", "endTime", "isClosed")
    VALUES (gen_random_uuid()::TEXT, p_agent_id, v_day, v_start, v_end, v_closed)
    ON CONFLICT ("agentId", "dayOfWeek") DO UPDATE
      SET "startTime" = EXCLUDED."startTime",
          "endTime" = EXCLUDED."endTime",
          "isClosed" = EXCLUDED."isClosed";
  END LOOP;

  RETURN jsonb_build_object(
    'agentId', p_agent_id,
    'updatedDays', v_seen
  );
END;
$$;

REVOKE ALL ON FUNCTION public.bookamigo_save_weekly_schedule(TEXT, JSONB) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_save_weekly_schedule(TEXT, JSONB) TO service_role;

-- Update Customer booking creation so Screen 16 rates/eligibility/radius and Screen 17 schedule/breaks/holidays are authoritative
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
  v_agent record;
  v_agent_service record;
  v_addr record;
  v_booking record;
  v_hourly_rate integer;
  v_total integer;
  v_dist_km double precision;
  v_start_local timestamp;
  v_end_local timestamp;
  v_day integer;
  v_start_hm text;
  v_end_hm text;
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

  v_hourly_rate := v_service."basePrice";

  IF p_agent_id IS NOT NULL THEN
    SELECT ap.*, u."isDeleted", u."isSuspended" INTO v_agent
    FROM public."AgentProfile" ap
    JOIN public."User" u ON u.id = ap."userId"
    WHERE ap.id = p_agent_id
      AND ap.status = 'APPROVED'
      AND ap."verificationStatus" = 'APPROVED'
      AND u."isDeleted" = false
      AND u."isSuspended" = false;

    IF NOT FOUND THEN
      RAISE EXCEPTION 'AGENT_NOT_APPROVED';
    END IF;

    SELECT ags.* INTO v_agent_service
    FROM public."AgentService" ags
    WHERE ags."agentId" = p_agent_id
      AND ags."serviceId" = p_service_id
      AND ags."isActive" = true
    LIMIT 1;

    IF NOT FOUND THEN
      RAISE EXCEPTION 'SERVICE_NOT_ELIGIBLE';
    END IF;

    IF coalesce(v_agent_service.price, 0) > 0 THEN
      v_hourly_rate := v_agent_service.price;
    END IF;

    IF v_agent."baseLat" IS NOT NULL AND v_agent."baseLng" IS NOT NULL AND v_addr.lat IS NOT NULL AND v_addr.lng IS NOT NULL THEN
      v_dist_km := 2 * 6371.0 * asin(sqrt(
        power(sin(radians((v_addr.lat - v_agent."baseLat") / 2.0)), 2) +
        cos(radians(v_agent."baseLat")) * cos(radians(v_addr.lat)) *
        power(sin(radians((v_addr.lng - v_agent."baseLng") / 2.0)), 2)
      ));
      IF v_dist_km > coalesce(v_agent."coverageRadius", 10) THEN
        RAISE EXCEPTION 'OUTSIDE_SERVICE_RADIUS';
      END IF;
    END IF;

    -- Timezone-consistent Asia/Kolkata schedule & break verification
    v_start_local := p_scheduled_at AT TIME ZONE 'Asia/Kolkata';
    v_end_local := (p_scheduled_at + make_interval(mins => p_duration_mins)) AT TIME ZONE 'Asia/Kolkata';
    v_day := extract(dow FROM v_start_local)::integer;
    v_start_hm := to_char(v_start_local, 'HH24:MI');
    v_end_hm := to_char(v_end_local, 'HH24:MI');

    IF EXISTS (SELECT 1 FROM public."AgentWeeklyHour" any_wh WHERE any_wh."agentId" = p_agent_id) THEN
      IF v_end_local::date <> v_start_local::date OR NOT EXISTS (
        SELECT 1 FROM public."AgentWeeklyHour" wh
        WHERE wh."agentId" = p_agent_id
          AND wh."dayOfWeek" = v_day
          AND wh."isClosed" = false
          AND v_start_hm >= wh."startTime"
          AND v_end_hm <= wh."endTime"
      ) THEN
        RAISE EXCEPTION 'OUTSIDE_WORKING_HOURS';
      END IF;
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."AgentBreak" br
      WHERE br."agentId" = p_agent_id
        AND br."dayOfWeek" = v_day
        AND v_start_hm < br."endTime"
        AND v_end_hm > br."startTime"
    ) THEN
      RAISE EXCEPTION 'BREAK_CONFLICT';
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."AgentTimeOff" off
      WHERE off."agentId" = p_agent_id
        AND off."startAt" < p_scheduled_at + make_interval(mins => p_duration_mins)
        AND off."endAt" > p_scheduled_at
    ) THEN
      RAISE EXCEPTION 'TIME_OFF_CONFLICT';
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."Booking" b
      WHERE b."agentId" = p_agent_id
        AND b.status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','ON_THE_WAY','ARRIVED','IN_PROGRESS')
        AND b."scheduledAt" < p_scheduled_at + make_interval(mins => p_duration_mins)
        AND b."scheduledAt" + make_interval(mins => coalesce(b."durationMins", 60)) > p_scheduled_at
    ) THEN
      RAISE EXCEPTION 'SLOT_UNAVAILABLE';
    END IF;
  END IF;

  v_total := round(v_hourly_rate * p_duration_mins / 60.0);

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
    p_scheduled_at, p_duration_mins, 'PENDING_PAYMENT', v_total, v_hourly_rate, p_notes, now(), now()
  )
  RETURNING * INTO v_booking;

  INSERT INTO public."BookingRequestIdempotency" ("key", "customerId", "bookingId")
  VALUES (p_idempotency_key, p_customer_id, v_booking.id);

  RETURN to_jsonb(v_booking);
END;
$$;

-- Fix IST timezone conversion + snapshot address coords + strict weekly schedule enforcement in offer dispatch
CREATE OR REPLACE FUNCTION public.bookamigo_dispatch_booking_offers(p_booking_id text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_booking record;
  v_service_name text;
  v_addr record;
  v_dest_lat double precision;
  v_dest_lng double precision;
  v_duration integer;
  v_start_local timestamp;
  v_end_local timestamp;
  v_same_local_day boolean;
  v_day integer;
  v_start_hm text;
  v_end_hm text;
  v_offer_expiry timestamptz;
  v_cand record;
  v_dist_km double precision;
  v_est_paise integer;
  v_offer_id text;
  v_offers jsonb := '[]'::jsonb;
  v_count integer := 0;
BEGIN
  SELECT b.* INTO v_booking
  FROM public."Booking" b
  WHERE b.id = p_booking_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'BOOKING_NOT_FOUND';
  END IF;

  IF v_booking.status NOT IN ('PENDING', 'PENDING_PAYMENT', 'AWAITING_AGENT') THEN
    RETURN jsonb_build_object('dispatched', false, 'reason', 'BOOKING_NOT_DISPATCHABLE', 'offerCount', 0, 'offeredAgents', '[]'::jsonb);
  END IF;

  UPDATE public."BookingOffer"
  SET status = 'EXPIRED', "updatedAt" = now()
  WHERE "bookingId" = p_booking_id
    AND status = 'PENDING'
    AND "expiresAt" IS NOT NULL
    AND "expiresAt" <= now();

  IF v_booking.status IN ('PENDING', 'PENDING_PAYMENT') THEN
    UPDATE public."Booking"
    SET status = 'AWAITING_AGENT', "updatedAt" = now()
    WHERE id = p_booking_id;
    INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
    VALUES (gen_random_uuid()::text, p_booking_id, v_booking."customerId", 'AWAITING_AGENT', 'Dispatched for professional review', now());
  END IF;

  SELECT name INTO v_service_name FROM public."Service" WHERE id = v_booking."serviceId";
  SELECT lat, lng, city INTO v_addr FROM public."Address" WHERE id = v_booking."addressId";
  v_dest_lat := coalesce(v_booking."serviceAddressLat", v_addr.lat);
  v_dest_lng := coalesce(v_booking."serviceAddressLng", v_addr.lng);

  v_duration := coalesce(v_booking."durationMins", 60);
  v_start_local := v_booking."scheduledAt" AT TIME ZONE 'Asia/Kolkata';
  v_end_local := (v_booking."scheduledAt" + make_interval(mins => v_duration)) AT TIME ZONE 'Asia/Kolkata';
  v_same_local_day := (v_end_local::date = v_start_local::date);
  v_day := extract(dow FROM v_start_local)::integer;
  v_start_hm := to_char(v_start_local, 'HH24:MI');
  v_end_hm := to_char(v_end_local, 'HH24:MI');
  v_offer_expiry := least(now() + interval '15 minutes', v_booking."scheduledAt");
  IF v_offer_expiry <= now() THEN
    v_offer_expiry := now() + interval '10 minutes';
  END IF;

  FOR v_cand IN
    SELECT
      ap.id AS "agentId",
      ap."userId" AS "userId",
      ap."baseLat",
      ap."baseLng",
      ap."coverageRadius",
      ags.price AS "agentServicePrice",
      CASE
        WHEN ap."baseLat" IS NOT NULL AND ap."baseLng" IS NOT NULL AND v_dest_lat IS NOT NULL AND v_dest_lng IS NOT NULL THEN
          2 * 6371.0 * asin(sqrt(
            power(sin(radians((v_dest_lat - ap."baseLat") / 2.0)), 2) +
            cos(radians(ap."baseLat")) * cos(radians(v_dest_lat)) *
            power(sin(radians((v_dest_lng - ap."baseLng") / 2.0)), 2)
          ))
        ELSE NULL
      END AS "calcDistanceKm"
    FROM public."AgentProfile" ap
    JOIN public."User" u ON u.id = ap."userId"
    JOIN public."AgentService" ags ON ags."agentId" = ap.id AND ags."serviceId" = v_booking."serviceId" AND ags."isActive" = true
    WHERE ap.status = 'APPROVED'
      AND ap."verificationStatus" = 'APPROVED'
      AND ap."isOnline" = true
      AND u."isDeleted" = false
      AND u."isSuspended" = false
      AND (v_booking."agentId" IS NULL OR ap.id = v_booking."agentId")
      AND NOT EXISTS (
        SELECT 1 FROM public."BookingOffer" bo
        WHERE bo."bookingId" = p_booking_id AND bo."agentId" = ap.id
      )
      AND NOT EXISTS (
        SELECT 1 FROM public."Booking" other_b
        WHERE other_b."agentId" = ap.id
          AND other_b.id <> p_booking_id
          AND other_b.status IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS')
          AND other_b."scheduledAt" < v_booking."scheduledAt" + make_interval(mins => v_duration)
          AND other_b."scheduledAt" + make_interval(mins => coalesce(other_b."durationMins", 60)) > v_booking."scheduledAt"
      )
      AND NOT EXISTS (
        SELECT 1 FROM public."AgentTimeOff" off
        WHERE off."agentId" = ap.id
          AND off."startAt" < v_booking."scheduledAt" + make_interval(mins => v_duration)
          AND off."endAt" > v_booking."scheduledAt"
      )
      AND (
        NOT EXISTS (SELECT 1 FROM public."AgentWeeklyHour" any_wh WHERE any_wh."agentId" = ap.id)
        OR (
          v_same_local_day
          AND EXISTS (
            SELECT 1 FROM public."AgentWeeklyHour" wh
            WHERE wh."agentId" = ap.id
              AND wh."dayOfWeek" = v_day
              AND wh."isClosed" = false
              AND v_start_hm >= wh."startTime"
              AND v_end_hm <= wh."endTime"
          )
        )
      )
      AND NOT EXISTS (
        SELECT 1 FROM public."AgentBreak" br
        WHERE br."agentId" = ap.id
          AND br."dayOfWeek" = v_day
          AND v_start_hm < br."endTime"
          AND v_end_hm > br."startTime"
      )
    ORDER BY
      CASE WHEN v_booking."agentId" = ap.id THEN 0 ELSE 1 END,
      "calcDistanceKm" ASC NULLS LAST,
      ap."availabilityUpdatedAt" DESC NULLS LAST
    LIMIT 10
  LOOP
    v_dist_km := v_cand."calcDistanceKm";
    IF v_dist_km IS NOT NULL AND v_dist_km > coalesce(v_cand."coverageRadius", 10) THEN
      CONTINUE;
    END IF;

    v_est_paise := coalesce(round(coalesce(v_cand."agentServicePrice", v_booking."hourlyRate", v_booking."totalAmount") * v_duration / 60.0)::integer, v_booking."totalAmount");
    IF v_est_paise <= 0 THEN
      v_est_paise := v_booking."totalAmount";
    END IF;

    v_offer_id := gen_random_uuid()::text;
    INSERT INTO public."BookingOffer" (
      id, "bookingId", "agentId", status, "distanceKm", "estimatedEarningPaise", "expiresAt", "createdAt", "updatedAt"
    )
    VALUES (
      v_offer_id, p_booking_id, v_cand."agentId", 'PENDING',
      CASE WHEN v_dist_km IS NULL THEN NULL ELSE round(v_dist_km::numeric, 2)::double precision END,
      v_est_paise, v_offer_expiry, now(), now()
    );

    v_count := v_count + 1;
    v_offers := v_offers || jsonb_build_object(
      'offerId', v_offer_id,
      'agentId', v_cand."agentId",
      'userId', v_cand."userId"
    );
  END LOOP;

  RETURN jsonb_build_object(
    'dispatched', v_count > 0,
    'offerCount', v_count,
    'serviceName', coalesce(v_service_name, 'Home Service'),
    'offeredAgents', v_offers
  );
END;
$$;

REVOKE ALL ON FUNCTION public.bookamigo_dispatch_booking_offers(text) FROM public, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_dispatch_booking_offers(text) TO service_role;
