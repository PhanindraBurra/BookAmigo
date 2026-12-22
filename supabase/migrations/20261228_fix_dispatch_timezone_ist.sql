-- Fix UTC-to-Asia/Kolkata conversion in bookamigo_dispatch_booking_offers:
-- Booking."scheduledAt" is stored as timestamp without time zone (UTC),
-- so converting via AT TIME ZONE 'UTC' AT TIME ZONE 'Asia/Kolkata' yields true IST local time.

CREATE OR REPLACE FUNCTION public.bookamigo_dispatch_booking_offers(p_booking_id text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
DECLARE
  v_booking record;
  v_service_name text;
  v_addr record;
  v_dest_lat double precision;
  v_dest_lng double precision;
  v_duration integer;
  v_scheduled_utc timestamptz;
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
  v_scheduled_utc := v_booking."scheduledAt" AT TIME ZONE 'UTC';
  v_start_local := v_scheduled_utc AT TIME ZONE 'Asia/Kolkata';
  v_end_local := (v_scheduled_utc + make_interval(mins => v_duration)) AT TIME ZONE 'Asia/Kolkata';
  v_same_local_day := (v_end_local::date = v_start_local::date);
  v_day := extract(dow FROM v_start_local)::integer;
  v_start_hm := to_char(v_start_local, 'HH24:MI');
  v_end_hm := to_char(v_end_local, 'HH24:MI');
  v_offer_expiry := least(now() + interval '15 minutes', v_scheduled_utc);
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
$function$;
