-- Owner approval required before applying to production.
-- Additive migration: Fixed-price service clusters from the updated BookAmigo catalog document
-- (3 primary categories: Electricians, Plumbers, House Cleaning; NO hourly multiplication).

ALTER TABLE public."Service"
  ADD COLUMN IF NOT EXISTS "cluster" text,
  ADD COLUMN IF NOT EXISTS "pricingMode" text NOT NULL DEFAULT 'FIXED',
  ADD COLUMN IF NOT EXISTS "isPricePending" boolean NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS "Service_categoryId_cluster_idx"
  ON public."Service"("categoryId", "cluster");

-- Upsert the 3 active primary categories from the BookAmigo document
INSERT INTO public."ServiceCategory" (id, name, slug, icon, "group", "sortOrder", "isActive")
VALUES
  ('cat_electricians', 'Electricians', 'electricians', 'zap', 'Home Repairs', 1, true),
  ('cat_plumbers', 'Plumbers', 'plumbers', 'droplets', 'Home Repairs', 2, true),
  ('cat_house_cleaning', 'House Cleaning', 'house-cleaning', 'sparkles', 'Home Care', 3, true)
ON CONFLICT (slug) DO UPDATE
SET name = EXCLUDED.name,
    "group" = EXCLUDED."group",
    "sortOrder" = EXCLUDED."sortOrder",
    "isActive" = true;

-- Deactivate non-document categories without deleting any historical data (Super Admin can re-enable anytime)
UPDATE public."ServiceCategory"
SET "isActive" = false
WHERE slug NOT IN ('electricians', 'plumbers', 'house-cleaning');

-- Helper upsert block using actual category IDs (safe if existing categories used different IDs)
DO $$
DECLARE
  v_elec text;
  v_plumb text;
  v_clean text;
BEGIN
  SELECT id INTO v_elec FROM public."ServiceCategory" WHERE slug = 'electricians' LIMIT 1;
  SELECT id INTO v_plumb FROM public."ServiceCategory" WHERE slug = 'plumbers' LIMIT 1;
  SELECT id INTO v_clean FROM public."ServiceCategory" WHERE slug = 'house-cleaning' LIMIT 1;

  -- Mark previous services in these 3 categories inactive before upserting the updated cluster catalog
  UPDATE public."Service"
  SET "isActive" = false, "updatedAt" = now()
  WHERE "categoryId" IN (v_elec, v_plumb, v_clean);

  -- ==================== 1. ELECTRICIANS ====================
  INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", "cluster", "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
  VALUES
    -- Book a Consultant
    ('svc_el_consult', v_elec, 'Electrical Consultation', 'electrical-consultation', 'The Consultation fee will be adjusted in the final repair quote.', 10000, 'Book a Consultant', 'FIXED', false, true, now(), now()),

    -- Switch & Sockets
    ('svc_el_sw_normal', v_elec, 'Switch Installation/Replacement (Normal)', 'switch-install-normal', 'Standard normal switch installation or replacement.', 4900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),
    ('svc_el_sw_power', v_elec, 'Switch Installation/Replacement (Power)', 'switch-install-power', 'Power switch installation or replacement.', 5900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),
    ('svc_el_sw_smart', v_elec, 'Switch Installation/Replacement (Smart)', 'switch-install-smart', 'Smart switch installation or replacement.', 9900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),
    ('svc_el_socket', v_elec, 'Socket Replacement/Installation', 'socket-replacement-install', 'Standard electrical socket replacement or installation.', 5900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),
    ('svc_el_plug', v_elec, 'Plug Replacement (2 Pin / Regular)', 'plug-replacement', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Switch & Sockets', 'CONSULTATION', true, true, now(), now()),
    ('svc_el_switchboard', v_elec, 'Full Switchboard Repair/Installation', 'full-switchboard-repair-install', 'Switches, sockets & board count priced on consultation until fixed pricing is set.', 0, 'Switch & Sockets', 'CONSULTATION', true, true, now(), now()),

    -- Fans
    ('svc_el_fan_ceiling', v_elec, 'Ceiling Fan Replacement', 'ceiling-fan-replacement', 'Ceiling fan removal and replacement.', 6900, 'Fans', 'FIXED', false, true, now(), now()),
    ('svc_el_fan_wall', v_elec, 'Wall Fan Replacement/Installation', 'wall-fan-replacement-install', 'Wall fan installation or replacement.', 6900, 'Fans', 'FIXED', false, true, now(), now()),
    ('svc_el_fan_exhaust', v_elec, 'Exhaust/Pedestal/Tower Fan Installation', 'exhaust-pedestal-tower-fan-install', 'Installation for exhaust, pedestal, or tower fan.', 6900, 'Fans', 'FIXED', false, true, now(), now()),
    ('svc_el_fan_reg', v_elec, 'Regulator Replacement/Installation', 'fan-regulator-replacement-install', 'Fan regulator replacement or installation.', 5900, 'Fans', 'FIXED', false, true, now(), now()),
    ('svc_el_fan_repair', v_elec, 'Fan Repair', 'fan-repair', 'Diagnosis and repair for ceiling, wall, or exhaust fan.', 8900, 'Fans', 'FIXED', false, true, now(), now()),

    -- Lights
    ('svc_el_light_tube', v_elec, 'Tube Lights Replacement/Installation', 'tube-light-replacement-install', 'Tube light replacement or installation.', 5900, 'Lights', 'FIXED', false, true, now(), now()),
    ('svc_el_light_ceiling', v_elec, 'Ceiling Lights Replacement/Installation', 'ceiling-light-replacement-install', 'Ceiling light fixture replacement or installation.', 7900, 'Lights', 'FIXED', false, true, now(), now()),
    ('svc_el_light_bulb', v_elec, 'Bulb & Holder Replacement/Installation', 'bulb-holder-replacement-install', 'Bulb and holder replacement or installation.', 3900, 'Lights', 'FIXED', false, true, now(), now()),

    -- Wiring
    ('svc_el_wire_nocasing', v_elec, 'New Wiring without Casing (per 5 m)', 'new-wiring-without-casing-5m', 'Surface wiring without casing, priced per 5 metres.', 7900, 'Wiring', 'FIXED', false, true, now(), now()),
    ('svc_el_wire_casing', v_elec, 'New Wiring with Casing (per 5 m)', 'new-wiring-with-casing-5m', 'Wiring with protective casing, priced per 5 metres.', 12900, 'Wiring', 'FIXED', false, true, now(), now()),
    ('svc_el_wire_internal', v_elec, 'New Internal Wiring (per 5 m)', 'new-internal-wiring-5m', 'Concealed internal wiring, priced per 5 metres.', 9900, 'Wiring', 'FIXED', false, true, now(), now()),

    -- Doorbell & Security
    ('svc_el_doorbell_reg', v_elec, 'Regular Doorbell Replace/Install', 'regular-doorbell-replace-install', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Doorbell & Security', 'CONSULTATION', true, true, now(), now()),
    ('svc_el_doorbell_video', v_elec, 'Video Doorbell Replace/Install', 'video-doorbell-replace-install', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Doorbell & Security', 'CONSULTATION', true, true, now(), now()),
    ('svc_el_cctv', v_elec, 'Wireless CCTV Installation', 'wireless-cctv-installation', 'Mounting and setup for wireless CCTV camera.', 19900, 'Doorbell & Security', 'FIXED', false, true, now(), now()),

    -- MCB & Submeter
    ('svc_el_mcb_79', v_elec, 'MCB/Fuse Replacement (₹79 Tier)', 'mcb-fuse-replacement-79', 'MCB or fuse replacement — standard ₹79 option.', 7900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),
    ('svc_el_mcb_99', v_elec, 'MCB/Fuse Replacement (₹99 Tier)', 'mcb-fuse-replacement-99', 'MCB or fuse replacement — ₹99 option.', 9900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),
    ('svc_el_mcb_119', v_elec, 'MCB/Fuse Replacement (₹119 Tier)', 'mcb-fuse-replacement-119', 'MCB or fuse replacement — ₹119 option.', 11900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),
    ('svc_el_mcb_149', v_elec, 'MCB/Fuse Replacement (₹149 Tier)', 'mcb-fuse-replacement-149', 'MCB or fuse replacement — ₹149 option.', 14900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),
    ('svc_el_mainboard', v_elec, 'Mainboard Replacement/Installation', 'mainboard-replacement-install', 'Main distribution board installation or replacement.', 19900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),
    ('svc_el_submeter', v_elec, 'Submeter Installation', 'submeter-installation', 'Single-phase submeter mounting and wiring.', 17900, 'MCB & Submeter', 'FIXED', false, true, now(), now()),

    -- UPS Inverter & Stabiliser
    ('svc_el_inv_install', v_elec, 'Inverter Installation', 'inverter-installation', 'UPS inverter installation and connection.', 22900, 'UPS Inverter & Stabiliser', 'FIXED', false, true, now(), now()),
    ('svc_el_inv_repair', v_elec, 'Inverter Repair', 'inverter-repair', 'UPS inverter fault diagnosis and repair.', 17900, 'UPS Inverter & Stabiliser', 'FIXED', false, true, now(), now()),
    ('svc_el_inv_service', v_elec, 'Inverter Checkup/Servicing', 'inverter-checkup-servicing', 'Preventive UPS inverter and battery checkup.', 11900, 'UPS Inverter & Stabiliser', 'FIXED', false, true, now(), now()),
    ('svc_el_stabiliser', v_elec, 'Stabiliser Installation', 'stabiliser-installation', 'Voltage stabiliser mounting and connection.', 9900, 'UPS Inverter & Stabiliser', 'FIXED', false, true, now(), now()),

    -- Festival Lights
    ('svc_el_festival', v_elec, 'Festival Lights Installation (Per String)', 'festival-lights-per-string', 'Decorative festival string light installation, per string.', 7900, 'Festival Lights', 'FIXED', false, true, now(), now()),

    -- ==================== 2. PLUMBERS ====================
    -- Book a Consultation
    ('svc_pl_consult', v_plumb, 'Plumbing Consultation', 'plumbing-consultation', 'The Consultation fee will be adjusted in the final repair quote.', 14900, 'Book a Consultation', 'FIXED', false, true, now(), now()),

    -- Toilet
    ('svc_pl_seat_cover', v_plumb, 'Toilet Seat Cover Installation', 'toilet-seat-cover-install', 'Removal and installation of toilet seat cover.', 8900, 'Toilet', 'FIXED', false, true, now(), now()),
    ('svc_pl_flush_tank', v_plumb, 'Flush Tank Installation', 'flush-tank-installation', 'Flush tank installation and leak test.', 19900, 'Toilet', 'FIXED', false, true, now(), now()),
    ('svc_pl_indian_toilet', v_plumb, 'Indian Toilet Repair/Installation', 'indian-toilet-repair-install', 'Needs to be discussed — confirmed via consultation quote.', 0, 'Toilet', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_western_toilet', v_plumb, 'Western Toilet Repair/Installation', 'western-toilet-repair-install', 'Needs to be discussed — confirmed via consultation quote.', 0, 'Toilet', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_jet_spray', v_plumb, 'Jet Spray Repair/Installation', 'jet-spray-repair-install', 'Health faucet / jet spray repair or installation.', 4900, 'Toilet', 'FIXED', false, true, now(), now()),

    -- Bath & Shower
    ('svc_pl_bath_fixtures', v_plumb, 'Tap / Shower / Mixer / Bath Accessories', 'bath-shower-fixtures-repair-install', 'Tap, Shower, Hot & Cold Mixer, Hand Shower, Soap Holder, Shelf, Towel Rack — price confirmed on consultation.', 0, 'Bath & Shower', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_geyser_conn', v_plumb, 'Geyser Connection', 'geyser-connection', 'Inlet and outlet plumbing connection for geyser.', 9900, 'Bath & Shower', 'FIXED', false, true, now(), now()),

    -- Basin, Sink & Drain
    ('svc_pl_basin_install', v_plumb, 'Wash Basin Installation', 'wash-basin-installation', 'Wash basin fitting and drainage connection.', 24900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now()),
    ('svc_pl_basin_leak', v_plumb, 'Wash Basin Leakage Repair', 'wash-basin-leakage-repair', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_waste_coupling', v_plumb, 'Waste Coupling Replacement', 'waste-coupling-replacement', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_sink_install', v_plumb, 'Sink Installation (Kitchen)', 'kitchen-sink-installation', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_sink_leak', v_plumb, 'Sink Leakage Repair', 'sink-leakage-repair', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_sink_coupling', v_plumb, 'Waste Coupling (Kitchen)', 'kitchen-waste-coupling', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_drain_cover', v_plumb, 'Drain Cover Installation', 'drain-cover-installation', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Basin, Sink & Drain', 'CONSULTATION', true, true, now(), now()),
    ('svc_pl_gen_consult', v_plumb, 'General Repair & Maintenance Consultation', 'plumbing-general-maintenance-consult', 'Leaky taps, running flush, water overflow, jet spray fault, etc.', 14900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now()),
    ('svc_pl_drain_consult', v_plumb, 'Drainage & Blockage Solution Consultation', 'drainage-blockage-consult', 'Drain blockages, leaking pipes, drainage issues.', 14900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now()),

    -- Water Tank
    ('svc_pl_tank_install', v_plumb, 'Overhead Water Tank Installation', 'overhead-water-tank-install', 'Overhead water tank mounting and pipe connection.', 29900, 'Water Tank', 'FIXED', false, true, now(), now()),
    ('svc_pl_tank_repair', v_plumb, 'Overhead Water Tank Repair', 'overhead-water-tank-repair', 'Minor leakage or valve repair for overhead water tank.', 9900, 'Water Tank', 'FIXED', false, true, now(), now()),

    -- Water Motor
    ('svc_pl_motor_install', v_plumb, 'Motor Installation', 'water-motor-installation', 'Water pump / motor installation and plumbing hookup.', 19900, 'Water Motor', 'FIXED', false, true, now(), now()),
    ('svc_pl_motor_replace', v_plumb, 'Motor Replacement', 'water-motor-replacement', 'Old water motor removal and replacement.', 29900, 'Water Motor', 'FIXED', false, true, now(), now()),

    -- ==================== 3. HOUSE CLEANING ====================
    -- Home Cleaning
    ('svc_hc_full_home', v_clean, 'Full House Cleaning', 'full-house-cleaning', 'Except kitchen & bathroom: Sweeping & Mopping (size 1–5 BHK), Dusting, Ceiling Fan Cleaning.', 39900, 'Home Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_dust_mop', v_clean, 'Dust & Mop Combo', 'dust-and-mop-combo', 'Dusting, Sweeping & Mopping (size 1–5 BHK).', 29900, 'Home Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_window_combo', v_clean, 'Window Refresh Combo', 'window-refresh-combo', 'Window Cleaning, Balcony Cleaning, Dusting (size 1–5 BHK).', 39900, 'Home Cleaning', 'FIXED', false, true, now(), now()),

    -- Bathroom Cleaning
    ('svc_hc_bathroom', v_clean, 'Bathroom Cleaning (Intense)', 'bathroom-cleaning-intense', 'Toilet, Bathroom Surface & Washbasin Cleaning. Excludes inaccessible areas, heights, moving heavy items, outside areas & care services.', 39900, 'Bathroom Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_move_in', v_clean, 'Move-in Cleaning', 'move-in-cleaning', 'Intense bathroom & surface preparation before moving in.', 49900, 'Bathroom Cleaning', 'FIXED', false, true, now(), now()),

    -- Kitchen Cleaning
    ('svc_hc_full_kitchen', v_clean, 'Full Kitchen Cleaning', 'full-kitchen-cleaning', 'Platform & countertop, sink, gas stove, tiles & backsplash, exterior cabinets, floor & external chimney cleaning.', 39900, 'Kitchen Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_vessels_stove', v_clean, 'Vessels & Stove Combo', 'vessels-and-stove-combo', 'Vessels Cleaning, Gas Stove Cleaning, platform & countertop cleaning.', 19900, 'Kitchen Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_kitchen_appl', v_clean, 'Kitchen Appliances Cleaning', 'kitchen-appliances-cleaning', 'Refrigerator interior & exterior, Microwave oven interior & exterior, Gas stove cleaning.', 29900, 'Kitchen Cleaning', 'FIXED', false, true, now(), now()),

    -- Water Tank Cleaning
    ('svc_hc_tank_1000', v_clean, 'Overhead Water Tank Cleaning (1000L)', 'overhead-tank-cleaning-1000l', 'Base 1000 litres. ₹100 extra for every additional 1000 litres.', 49900, 'Water Tank Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_conc_tank_1000', v_clean, 'Overhead Concrete Water Tank Cleaning (1000L)', 'concrete-tank-cleaning-1000l', 'Base 1000 litres. ₹100 extra for every additional 1000 litres.', 69900, 'Water Tank Cleaning', 'FIXED', false, true, now(), now()),
    ('svc_hc_sump_5000', v_clean, 'Underground Sump Cleaning (5000L)', 'underground-sump-cleaning-5000l', 'Base 5000 litres. ₹100 extra for every additional 1000 litres.', 79900, 'Water Tank Cleaning', 'FIXED', false, true, now(), now())
  ON CONFLICT (slug) DO UPDATE
  SET "categoryId" = EXCLUDED."categoryId",
      name = EXCLUDED.name,
      description = EXCLUDED.description,
      "basePrice" = EXCLUDED."basePrice",
      "cluster" = EXCLUDED."cluster",
      "pricingMode" = EXCLUDED."pricingMode",
      "isPricePending" = EXCLUDED."isPricePending",
      "isActive" = true,
      "updatedAt" = now();
END $$;

-- Update bookamigo_create_booking to use FIXED service pricing (NOT hourly * durationMins / 60)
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
  v_unit_price integer;
  v_total integer;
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

  IF coalesce(v_service."isPricePending", false) = true OR coalesce(v_service."basePrice", 0) <= 0 THEN
    RAISE EXCEPTION 'PRICE_PENDING_CONSULTATION';
  END IF;

  SELECT a.* INTO v_addr FROM public."Address" a WHERE a.id = p_address_id AND a."userId" = p_customer_id;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'ADDRESS_NOT_OWNED';
  END IF;

  v_unit_price := v_service."basePrice";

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
      v_unit_price := v_agent_service.price;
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

  -- Fixed service price (no hourly multiplication)
  v_total := v_unit_price;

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
$$;
