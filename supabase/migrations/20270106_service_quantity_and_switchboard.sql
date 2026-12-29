-- BookAmigo Additive Migration: Multi-quantity & Switchboard / Extra-1000L Pricing Support
-- Preserves existing 8-arg public.bookamigo_create_booking signature and adds
-- public.bookamigo_create_booking_with_options for itemized unit / switchboard / extra-1000L pricing.

CREATE OR REPLACE FUNCTION public.bookamigo_create_booking_with_options(
  p_customer_id text,
  p_service_id text,
  p_agent_id text,
  p_address_id text,
  p_scheduled_at timestamp with time zone,
  p_duration_mins integer,
  p_notes text,
  p_idempotency_key text,
  p_quantity integer DEFAULT 1,
  p_extra_units integer DEFAULT 0,
  p_switch_count integer DEFAULT 0,
  p_socket_count integer DEFAULT 0,
  p_board_count integer DEFAULT 1,
  p_switch_variant text DEFAULT 'NORMAL'
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
DECLARE
  v_service record;
  v_agent record;
  v_agent_service record;
  v_addr record;
  v_booking record;
  v_unit_price integer;
  v_total integer;
  v_qty integer;
  v_extra integer;
  v_switches integer;
  v_sockets integer;
  v_boards integer;
  v_sw_service_id text;
  v_sw_price integer;
  v_sock_price integer;
  v_dist_km double precision;
  v_start_local timestamp;
  v_end_local timestamp;
  v_day integer;
  v_start_hm text;
  v_end_hm text;
  v_slot_mins integer;
BEGIN
  IF p_scheduled_at <= now() THEN
    RAISE EXCEPTION 'BOOKING_IN_PAST';
  END IF;

  v_slot_mins := coalesce(p_duration_mins, 60);
  IF v_slot_mins < 30 OR v_slot_mins > 480 THEN
    v_slot_mins := 60;
  END IF;

  v_qty := least(20, greatest(1, coalesce(p_quantity, 1)));
  v_extra := least(20, greatest(0, coalesce(p_extra_units, 0)));
  v_switches := least(50, greatest(0, coalesce(p_switch_count, 0)));
  v_sockets := least(50, greatest(0, coalesce(p_socket_count, 0)));
  v_boards := least(20, greatest(1, coalesce(p_board_count, 1)));

  PERFORM pg_advisory_xact_lock(hashtext(p_customer_id || ':' || coalesce(p_agent_id, '')));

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

  IF p_service_id = 'svc_el_switchboard' AND (v_switches > 0 OR v_sockets > 0) THEN
    v_sw_service_id := CASE upper(coalesce(p_switch_variant, 'NORMAL'))
      WHEN 'POWER' THEN 'svc_el_sw_power'
      WHEN 'SMART' THEN 'svc_el_sw_smart'
      ELSE 'svc_el_sw_normal'
    END;
    SELECT coalesce(s."basePrice", 4900) INTO v_sw_price
    FROM public."Service" s WHERE s.id = v_sw_service_id LIMIT 1;
    SELECT coalesce(s."basePrice", 5900) INTO v_sock_price
    FROM public."Service" s WHERE s.id = 'svc_el_socket' LIMIT 1;
    v_unit_price := (v_switches * coalesce(v_sw_price, 4900)) + (v_sockets * coalesce(v_sock_price, 5900));
    v_total := v_unit_price * v_boards;
  ELSE
    IF coalesce(v_service."isPricePending", false) = true OR coalesce(v_service."basePrice", 0) <= 0 THEN
      RAISE EXCEPTION 'PRICE_PENDING_CONSULTATION';
    END IF;
    v_unit_price := v_service."basePrice";
    v_total := v_unit_price * v_qty;
    IF p_service_id IN ('svc_hc_tank_1000', 'svc_hc_conc_tank_1000', 'svc_hc_sump_5000') AND v_extra > 0 THEN
      v_total := v_total + (v_extra * 10000);
    END IF;
  END IF;

  SELECT a.* INTO v_addr FROM public."Address" a WHERE a.id = p_address_id AND a."userId" = p_customer_id;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'ADDRESS_NOT_OWNED';
  END IF;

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

    IF p_service_id <> 'svc_el_switchboard' AND coalesce(v_agent_service.price, 0) > 0 THEN
      v_unit_price := v_agent_service.price;
      v_total := v_unit_price * v_qty;
      IF p_service_id IN ('svc_hc_tank_1000', 'svc_hc_conc_tank_1000', 'svc_hc_sump_5000') AND v_extra > 0 THEN
        v_total := v_total + (v_extra * 10000);
      END IF;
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

    v_start_local := p_scheduled_at AT TIME ZONE 'Asia/Kolkata';
    v_end_local := (p_scheduled_at + make_interval(mins => v_slot_mins)) AT TIME ZONE 'Asia/Kolkata';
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
        AND off."startAt" < p_scheduled_at + make_interval(mins => v_slot_mins)
        AND off."endAt" > p_scheduled_at
    ) THEN
      RAISE EXCEPTION 'TIME_OFF_CONFLICT';
    END IF;

    IF EXISTS (
      SELECT 1 FROM public."Booking" b
      WHERE b."agentId" = p_agent_id
        AND b.status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','ON_THE_WAY','ARRIVED','IN_PROGRESS')
        AND b."scheduledAt" < p_scheduled_at + make_interval(mins => v_slot_mins)
        AND b."scheduledAt" + make_interval(mins => coalesce(b."durationMins", 60)) > p_scheduled_at
    ) THEN
      RAISE EXCEPTION 'SLOT_UNAVAILABLE';
    END IF;
  END IF;

  IF v_total <= 0 THEN
    RAISE EXCEPTION 'PRICE_PENDING_CONSULTATION';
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
    p_scheduled_at, v_slot_mins, 'PENDING_PAYMENT', v_total, v_unit_price, p_notes, now(), now()
  )
  RETURNING * INTO v_booking;

  INSERT INTO public."BookingRequestIdempotency" ("key", "customerId", "bookingId")
  VALUES (p_idempotency_key, p_customer_id, v_booking.id);

  RETURN to_jsonb(v_booking);
END;
$function$;

GRANT EXECUTE ON FUNCTION public.bookamigo_create_booking_with_options(
  text, text, text, text, timestamp with time zone, integer, text, text,
  integer, integer, integer, integer, integer, text
) TO service_role;
