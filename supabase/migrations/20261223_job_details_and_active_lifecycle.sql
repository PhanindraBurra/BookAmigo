-- Additive migration for Screen 12 (Job Details & Decisions) & Screen 13 (Active Job Lifecycle)
-- Adds ON_THE_WAY and ARRIVED booking statuses and atomic Agent transition RPC with Customer notifications.

ALTER TYPE public."BookingStatus" ADD VALUE IF NOT EXISTS 'ON_THE_WAY';
ALTER TYPE public."BookingStatus" ADD VALUE IF NOT EXISTS 'ARRIVED';

-- Update booking writer guard so active-status conflict checks include ON_THE_WAY and ARRIVED
CREATE OR REPLACE FUNCTION public.bookamigo_booking_writer_guard()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_agent_status text;
  v_user_deleted boolean;
  v_suspended boolean;
  v_conflict boolean;
  v_day integer;
  v_start text;
  v_end text;
  v_week_closed boolean;
BEGIN
  IF pg_trigger_depth() > 1 THEN RETURN NEW; END IF;

  IF NEW."agentId" IS NOT NULL THEN
    SELECT ap."verificationStatus", u."isDeleted", u."isSuspended"
    INTO v_agent_status, v_user_deleted, v_suspended
    FROM public."AgentProfile" ap
    JOIN public."User" u ON u.id = ap."userId"
    WHERE ap.id = NEW."agentId";

    IF NOT FOUND OR v_user_deleted = true OR v_suspended = true OR v_agent_status <> 'APPROVED' THEN
      RAISE EXCEPTION 'AGENT_NOT_APPROVED';
    END IF;

    IF NOT EXISTS (
      SELECT 1 FROM public."AgentService"
      WHERE "agentId" = NEW."agentId" AND "serviceId" = NEW."serviceId" AND "isActive" = true
    ) THEN
      RAISE EXCEPTION 'SERVICE_NOT_ELIGIBLE';
    END IF;

    v_day := extract(dow from (NEW."scheduledAt" at time zone 'UTC' at time zone 'Asia/Kolkata'))::integer;
    SELECT "startTime", "endTime", "isClosed"
    INTO v_start, v_end, v_week_closed
    FROM public."AgentWeeklyHour"
    WHERE "agentId" = NEW."agentId" AND "dayOfWeek" = v_day;

    IF FOUND THEN
      IF v_week_closed IS TRUE
        OR to_char((NEW."scheduledAt" at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI') < v_start
        OR to_char(((NEW."scheduledAt" + make_interval(mins => coalesce(NEW."durationMins", 60))) at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI') > v_end
      THEN
        RAISE EXCEPTION 'OUTSIDE_WORKING_HOURS';
      END IF;
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."AgentBreak" br
      WHERE br."agentId" = NEW."agentId"
        AND br."dayOfWeek" = v_day
        AND to_char((NEW."scheduledAt" at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI') < br."endTime"
        AND to_char(((NEW."scheduledAt" + make_interval(mins => coalesce(NEW."durationMins", 60))) at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI') > br."startTime"
    ) THEN
      RAISE EXCEPTION 'BREAK_CONFLICT';
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."AgentTimeOff" off
      WHERE off."agentId" = NEW."agentId"
        AND off."startAt" < NEW."scheduledAt" + make_interval(mins => coalesce(NEW."durationMins", 60))
        AND off."endAt" > NEW."scheduledAt"
    ) THEN
      RAISE EXCEPTION 'TIME_OFF_CONFLICT';
    END IF;

    SELECT EXISTS (
      SELECT 1 FROM public."Booking" b
      WHERE b."agentId" = NEW."agentId"
        AND b.id <> NEW.id
        AND b.status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','ON_THE_WAY','ARRIVED','IN_PROGRESS')
        AND b."scheduledAt" < NEW."scheduledAt" + make_interval(mins => coalesce(NEW."durationMins", 60))
        AND b."scheduledAt" + make_interval(mins => coalesce(b."durationMins", 60)) > NEW."scheduledAt"
    ) INTO v_conflict;

    IF v_conflict THEN
      RAISE EXCEPTION 'BOOKING_TIME_CONFLICT';
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

-- Update dispatch overlap check to include ON_THE_WAY and ARRIVED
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
  v_duration integer;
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

  v_duration := coalesce(v_booking."durationMins", 60);
  v_day := extract(dow from (v_booking."scheduledAt" at time zone 'UTC' at time zone 'Asia/Kolkata'))::integer;
  v_start_hm := to_char((v_booking."scheduledAt" at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI');
  v_end_hm := to_char(((v_booking."scheduledAt" + make_interval(mins => v_duration)) at time zone 'UTC' at time zone 'Asia/Kolkata'), 'HH24:MI');
  v_offer_expiry := least(now() + interval '15 minutes', (v_booking."scheduledAt" at time zone 'UTC'));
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
        WHEN ap."baseLat" IS NOT NULL AND ap."baseLng" IS NOT NULL AND v_addr.lat IS NOT NULL AND v_addr.lng IS NOT NULL THEN
          2 * 6371.0 * asin(sqrt(
            power(sin(radians((v_addr.lat - ap."baseLat") / 2.0)), 2) +
            cos(radians(ap."baseLat")) * cos(radians(v_addr.lat)) *
            power(sin(radians((v_addr.lng - ap."baseLng") / 2.0)), 2)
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
      AND NOT EXISTS (
        SELECT 1 FROM public."AgentWeeklyHour" wh
        WHERE wh."agentId" = ap.id
          AND wh."dayOfWeek" = v_day
          AND (wh."isClosed" = true OR v_start_hm < wh."startTime" OR v_end_hm > wh."endTime")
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
      CASE WHEN v_dist_km IS NOT NULL THEN round(v_dist_km::numeric, 2)::double precision ELSE NULL END,
      v_est_paise, v_offer_expiry, now(), now()
    )
    ON CONFLICT ("bookingId", "agentId") DO NOTHING;

    IF FOUND THEN
      v_count := v_count + 1;
      IF coalesce((SELECT "bookingUpdates" FROM public."NotificationPreference" WHERE "userId" = v_cand."userId"), true) THEN
        INSERT INTO public."Notification" (id, "userId", title, body, "isRead", "createdAt")
        VALUES (
          gen_random_uuid()::text,
          v_cand."userId",
          'New Job Request: ' || coalesce(v_service_name, 'Home Service'),
          'New booking request in ' || coalesce(v_addr.city, 'your service area') || '. Tap to review and accept.',
          false,
          now()
        );
      END IF;
      v_offers := v_offers || jsonb_build_array(jsonb_build_object(
        'offerId', v_offer_id,
        'agentId', v_cand."agentId",
        'userId', v_cand."userId",
        'distanceKm', CASE WHEN v_dist_km IS NOT NULL THEN round(v_dist_km::numeric, 2)::double precision ELSE NULL END,
        'estimatedEarningPaise', v_est_paise
      ));
    END IF;
  END LOOP;

  RETURN jsonb_build_object(
    'dispatched', v_count > 0,
    'assigned', v_count > 0,
    'agentId', CASE WHEN jsonb_array_length(v_offers) > 0 THEN v_offers->0->>'agentId' ELSE NULL END,
    'offerCount', v_count,
    'serviceName', coalesce(v_service_name, 'Service'),
    'offeredAgents', v_offers
  );
END;
$$;

-- Update offer accept concurrency check to include ON_THE_WAY and ARRIVED
CREATE OR REPLACE FUNCTION public.bookamigo_agent_offer_action(
  p_agent_user_id text,
  p_booking_id text,
  p_accept boolean,
  p_reason text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_agent record;
  v_booking record;
  v_offer record;
  v_service_name text;
  v_duration integer;
  v_other_ids text[] := '{}'::text[];
BEGIN
  SELECT ap.*, u."isDeleted", u."isSuspended", u.name AS "userName"
  INTO v_agent
  FROM public."AgentProfile" ap
  JOIN public."User" u ON u.id = ap."userId"
  WHERE ap."userId" = p_agent_user_id
  FOR SHARE;

  IF NOT FOUND OR v_agent."isDeleted" = true OR v_agent."isSuspended" = true OR v_agent.status <> 'APPROVED' OR v_agent."verificationStatus" <> 'APPROVED' THEN
    RAISE EXCEPTION 'AGENT_NOT_APPROVED';
  END IF;

  SELECT b.* INTO v_booking
  FROM public."Booking" b
  WHERE b.id = p_booking_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'JOB_NOT_AVAILABLE';
  END IF;

  SELECT * INTO v_offer
  FROM public."BookingOffer"
  WHERE "bookingId" = p_booking_id AND "agentId" = v_agent.id
  FOR UPDATE;

  IF NOT FOUND AND v_booking."agentId" = v_agent.id AND v_booking.status = 'AWAITING_AGENT' THEN
    INSERT INTO public."BookingOffer" (id, "bookingId", "agentId", status, "estimatedEarningPaise", "createdAt", "updatedAt")
    VALUES (gen_random_uuid()::text, p_booking_id, v_agent.id, 'PENDING', v_booking."totalAmount", now(), now())
    RETURNING * INTO v_offer;
  END IF;

  IF v_offer IS NULL THEN
    RAISE EXCEPTION 'JOB_NOT_AVAILABLE';
  END IF;

  IF v_offer.status = 'EXPIRED' OR (v_offer.status = 'PENDING' AND v_offer."expiresAt" IS NOT NULL AND v_offer."expiresAt" <= now()) THEN
    UPDATE public."BookingOffer" SET status = 'EXPIRED', "updatedAt" = now() WHERE id = v_offer.id;
    RAISE EXCEPTION 'OFFER_EXPIRED';
  END IF;

  IF v_offer.status <> 'PENDING' OR v_booking.status <> 'AWAITING_AGENT' THEN
    RAISE EXCEPTION 'JOB_NOT_AVAILABLE';
  END IF;

  SELECT name INTO v_service_name FROM public."Service" WHERE id = v_booking."serviceId";

  IF p_accept THEN
    IF v_booking."agentId" IS NOT NULL AND v_booking."agentId" <> v_agent.id THEN
      UPDATE public."BookingOffer" SET status = 'SUPERSEDED', "updatedAt" = now() WHERE id = v_offer.id;
      RAISE EXCEPTION 'JOB_NOT_AVAILABLE';
    END IF;

    v_duration := coalesce(v_booking."durationMins", 60);
    IF EXISTS (
      SELECT 1 FROM public."Booking" ob
      WHERE ob."agentId" = v_agent.id
        AND ob.id <> p_booking_id
        AND ob.status IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS')
        AND ob."scheduledAt" < v_booking."scheduledAt" + make_interval(mins => v_duration)
        AND ob."scheduledAt" + make_interval(mins => coalesce(ob."durationMins", 60)) > v_booking."scheduledAt"
    ) THEN
      RAISE EXCEPTION 'SLOT_UNAVAILABLE';
    END IF;

    UPDATE public."Booking"
    SET "agentId" = v_agent.id,
        status = 'ACCEPTED',
        "updatedAt" = now()
    WHERE id = p_booking_id;

    UPDATE public."BookingOffer"
    SET status = 'ACCEPTED', "respondedAt" = now(), "updatedAt" = now()
    WHERE id = v_offer.id;

    SELECT coalesce(array_agg(DISTINCT ap."userId"), '{}'::text[])
    INTO v_other_ids
    FROM public."BookingOffer" bo
    JOIN public."AgentProfile" ap ON ap.id = bo."agentId"
    WHERE bo."bookingId" = p_booking_id AND bo.id <> v_offer.id AND bo.status = 'PENDING';

    UPDATE public."BookingOffer"
    SET status = 'SUPERSEDED', "updatedAt" = now()
    WHERE "bookingId" = p_booking_id AND id <> v_offer.id AND status = 'PENDING';

    INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
    VALUES (gen_random_uuid()::text, p_booking_id, p_agent_user_id, 'ACCEPTED', 'Accepted by service professional', now());

    IF coalesce((SELECT "bookingUpdates" FROM public."NotificationPreference" WHERE "userId" = v_booking."customerId"), true) THEN
      INSERT INTO public."Notification" (id, "userId", title, body, "isRead", "createdAt")
      VALUES (
        gen_random_uuid()::text,
        v_booking."customerId",
        'Booking Accepted',
        coalesce(v_agent."userName", v_agent.name, 'Your BookAmigo partner') || ' accepted your ' || coalesce(v_service_name, 'service') || ' booking.',
        false,
        now()
      );
    END IF;

    RETURN jsonb_build_object(
      'id', p_booking_id,
      'status', 'ACCEPTED',
      'agentId', v_agent.id,
      'customerId', v_booking."customerId",
      'supersededUserIds', to_jsonb(v_other_ids),
      'serviceName', coalesce(v_service_name, 'Service')
    );
  ELSE
    UPDATE public."BookingOffer"
    SET status = 'DECLINED',
        "declineReason" = nullif(trim(coalesce(p_reason, '')), ''),
        "respondedAt" = now(),
        "updatedAt" = now()
    WHERE id = v_offer.id;

    IF v_booking."agentId" = v_agent.id THEN
      UPDATE public."Booking"
      SET "agentId" = NULL,
          "updatedAt" = now()
      WHERE id = p_booking_id;
    END IF;

    INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
    VALUES (gen_random_uuid()::text, p_booking_id, p_agent_user_id, 'AWAITING_AGENT', 'Offer declined by a professional', now());

    RETURN jsonb_build_object(
      'id', p_booking_id,
      'status', 'DECLINED',
      'bookingStatus', 'AWAITING_AGENT',
      'customerId', v_booking."customerId",
      'agentId', v_agent.id
    );
  END IF;
END;
$$;

-- Strict atomic Agent job lifecycle transitions: ACCEPTED/ASSIGNED -> ON_THE_WAY -> ARRIVED -> IN_PROGRESS -> COMPLETED
CREATE OR REPLACE FUNCTION public.bookamigo_agent_transition(
  p_agent_user_id text,
  p_booking_id text,
  p_next_status text,
  p_note text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_agent record;
  v_booking record;
  v_service_name text;
  v_next text := upper(trim(coalesce(p_next_status, '')));
  v_allowed boolean := false;
  v_now timestamptz := now();
  v_event_note text;
  v_notif_title text;
  v_notif_body text;
BEGIN
  SELECT ap.*, u."isDeleted", u."isSuspended", u.name AS "userName"
  INTO v_agent
  FROM public."AgentProfile" ap
  JOIN public."User" u ON u.id = ap."userId"
  WHERE ap."userId" = p_agent_user_id
  FOR SHARE;

  IF NOT FOUND OR v_agent."isDeleted" = true OR v_agent."isSuspended" = true OR v_agent.status <> 'APPROVED' OR v_agent."verificationStatus" <> 'APPROVED' THEN
    RAISE EXCEPTION 'AGENT_NOT_APPROVED';
  END IF;

  SELECT b.* INTO v_booking
  FROM public."Booking" b
  WHERE b.id = p_booking_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'JOB_NOT_FOUND';
  END IF;

  IF v_booking."agentId" IS DISTINCT FROM v_agent.id THEN
    RAISE EXCEPTION 'JOB_NOT_ASSIGNED';
  END IF;

  IF v_booking.status = 'CANCELLED' THEN
    RAISE EXCEPTION 'BOOKING_CANCELLED';
  END IF;

  v_allowed :=
    (v_booking.status IN ('ACCEPTED', 'ASSIGNED', 'CONFIRMED') AND v_next = 'ON_THE_WAY') OR
    (v_booking.status = 'ON_THE_WAY' AND v_next = 'ARRIVED') OR
    (v_booking.status = 'ARRIVED' AND v_next = 'IN_PROGRESS') OR
    (v_booking.status = 'IN_PROGRESS' AND v_next = 'COMPLETED');

  IF NOT v_allowed THEN
    RAISE EXCEPTION 'INVALID_TRANSITION';
  END IF;

  UPDATE public."Booking"
  SET status = v_next::public."BookingStatus",
      "updatedAt" = v_now
  WHERE id = p_booking_id;

  SELECT name INTO v_service_name FROM public."Service" WHERE id = v_booking."serviceId";

  v_event_note := coalesce(
    nullif(trim(coalesce(p_note, '')), ''),
    CASE v_next
      WHEN 'ON_THE_WAY' THEN 'Service professional is on the way'
      WHEN 'ARRIVED' THEN 'Service professional arrived at service location'
      WHEN 'IN_PROGRESS' THEN 'Service started'
      WHEN 'COMPLETED' THEN 'Service marked completed'
      ELSE 'Booking status updated'
    END
  );

  INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
  VALUES (gen_random_uuid()::text, p_booking_id, p_agent_user_id, v_next::public."BookingStatus", v_event_note, v_now);

  IF coalesce((SELECT "bookingUpdates" FROM public."NotificationPreference" WHERE "userId" = v_booking."customerId"), true) THEN
    v_notif_title := CASE v_next
      WHEN 'ON_THE_WAY' THEN 'Professional On the Way'
      WHEN 'ARRIVED' THEN 'Professional Arrived'
      WHEN 'IN_PROGRESS' THEN 'Service Started'
      WHEN 'COMPLETED' THEN 'Service Completed'
      ELSE 'Booking Update'
    END;
    v_notif_body := CASE v_next
      WHEN 'ON_THE_WAY' THEN coalesce(v_agent."userName", v_agent.name, 'Your BookAmigo partner') || ' is on the way for your ' || coalesce(v_service_name, 'service') || '.'
      WHEN 'ARRIVED' THEN coalesce(v_agent."userName", v_agent.name, 'Your BookAmigo partner') || ' has arrived for your ' || coalesce(v_service_name, 'service') || '.'
      WHEN 'IN_PROGRESS' THEN 'Your ' || coalesce(v_service_name, 'service') || ' is now in progress.'
      WHEN 'COMPLETED' THEN 'Your ' || coalesce(v_service_name, 'service') || ' has been completed.'
      ELSE 'Your booking status is now ' || v_next || '.'
    END;
    INSERT INTO public."Notification" (id, "userId", title, body, "isRead", "createdAt")
    VALUES (gen_random_uuid()::text, v_booking."customerId", v_notif_title, v_notif_body, false, v_now);
  END IF;

  RETURN jsonb_build_object(
    'id', p_booking_id,
    'reference', 'BA-' || upper(right(p_booking_id, 6)),
    'previousStatus', v_booking.status,
    'status', v_next,
    'totalAmount', v_booking."totalAmount",
    'scheduledAt', v_booking."scheduledAt",
    'updatedAt', v_now,
    'customerId', v_booking."customerId",
    'serviceName', coalesce(v_service_name, 'Service')
  );
END;
$$;

-- Allow Customer cancellation before arrival (including ON_THE_WAY), and reject once ARRIVED/IN_PROGRESS/COMPLETED
CREATE OR REPLACE FUNCTION public.bookamigo_cancel_booking(p_actor_id text, p_booking_id text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v record;
  v_notified_users text[] := '{}'::text[];
BEGIN
  PERFORM pg_advisory_xact_lock(hashtext(p_actor_id || ':' || p_booking_id));
  SELECT b.* INTO v FROM public."Booking" b WHERE b.id = p_booking_id AND b."customerId" = p_actor_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'BOOKING_NOT_OWNED'; END IF;
  IF v.status NOT IN ('PENDING','PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','ON_THE_WAY') THEN
    RAISE EXCEPTION 'INVALID_TRANSITION';
  END IF;

  UPDATE public."Booking" SET status = 'CANCELLED', "updatedAt" = now() WHERE id = p_booking_id;

  SELECT coalesce(array_agg(DISTINCT ap."userId"), '{}'::text[])
  INTO v_notified_users
  FROM public."BookingOffer" bo
  JOIN public."AgentProfile" ap ON ap.id = bo."agentId"
  WHERE bo."bookingId" = p_booking_id AND bo.status IN ('PENDING', 'ACCEPTED');

  IF v."agentId" IS NOT NULL THEN
    v_notified_users := v_notified_users || ARRAY(
      SELECT "userId" FROM public."AgentProfile" WHERE id = v."agentId"
    );
  END IF;

  UPDATE public."BookingOffer"
  SET status = 'CANCELLED', "updatedAt" = now()
  WHERE "bookingId" = p_booking_id AND status IN ('PENDING', 'ACCEPTED');

  INSERT INTO public."Notification" (id, "userId", title, body, "isRead", "createdAt")
  SELECT gen_random_uuid()::text, uid, 'Booking Cancelled', 'A customer cancelled their booking.', false, now()
  FROM (SELECT DISTINCT unnest(v_notified_users) AS uid) t
  WHERE uid IS NOT NULL;

  INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
  VALUES (gen_random_uuid()::text, p_booking_id, p_actor_id, 'CANCELLED', 'Cancelled by customer', now());

  RETURN jsonb_build_object('id', p_booking_id, 'status', 'CANCELLED', 'notifiedUserIds', to_jsonb(v_notified_users));
END;
$$;

REVOKE ALL ON FUNCTION public.bookamigo_agent_transition(text, text, text, text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_agent_transition(text, text, text, text) TO service_role;
