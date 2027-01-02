-- Additive Migration: 26-Page Electrician & Plumber Document Catalog Updates + 3-Option Toilet Structure
-- Safe for existing rows & historical Booking FKs.

DO $$
DECLARE
  v_elec text;
  v_plumb text;
BEGIN
  SELECT id INTO v_elec FROM public."ServiceCategory" WHERE slug = 'electricians' LIMIT 1;
  SELECT id INTO v_plumb FROM public."ServiceCategory" WHERE slug = 'plumbers' LIMIT 1;

  -- ==================== 1. ELECTRICIANS: WATER MOTOR CONSULTATION ====================
  IF v_elec IS NOT NULL THEN
    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      ('svc_el_motor_consult', v_elec, 'Water Motor Consultation – Electrician', 'water-motor-consultation-electrician', 'Electrical inspection of water motor power supply, starter, capacitor, and wiring.', 0, 'Water Motor', 'CONSULTATION', true, true, now(), now())
    ON CONFLICT (id) DO UPDATE
    SET name = EXCLUDED.name,
        description = EXCLUDED.description,
        "basePrice" = EXCLUDED."basePrice",
        cluster = EXCLUDED.cluster,
        "pricingMode" = EXCLUDED."pricingMode",
        "isPricePending" = EXCLUDED."isPricePending",
        "isActive" = EXCLUDED."isActive",
        "updatedAt" = now();
  END IF;

  -- ==================== 2. PLUMBERS: TOILET, ACCESSORIES, BASIN, WATER TANK ====================
  IF v_plumb IS NOT NULL THEN
    -- Align Toilet Seat Cover & Jet Spray names to document & owner instruction
    UPDATE public."Service"
    SET name = 'Toilet Seat Cover Replacement',
        description = 'Removal of old seat cover and installation of a compatible new toilet seat cover.',
        "basePrice" = 8900,
        "isPricePending" = false,
        "updatedAt" = now()
    WHERE id = 'svc_pl_seat_cover';

    UPDATE public."Service"
    SET name = 'Jet Spray Repair / Replacement',
        description = 'Health faucet jet spray repair or replacement.',
        "basePrice" = 4900,
        "isPricePending" = false,
        "updatedAt" = now()
    WHERE id = 'svc_pl_jet_spray';

    UPDATE public."Service"
    SET name = 'Soap Holder Replacement / Installation',
        description = 'Soap holder removal, drilling & mounting (price confirmed upon inspection).',
        "updatedAt" = now()
    WHERE id = 'svc_pl_bath_accessories';

    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      -- Toilet: Missing Installation (Flush Tank) & Replacement (Indian / Western) rows per 26-page doc
      ('svc_pl_flush_install', v_plumb, 'Flush Tank Installation', 'flush-tank-new-installation', 'Installation of a new flush tank at an existing suitable location.', 29900, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_indian_toilet_replace', v_plumb, 'Indian Toilet Replacement', 'indian-toilet-full-replacement', 'Removal of existing Indian toilet & compatible new Indian toilet installation (Suggested ₹1,500 starting price).', 150000, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_western_toilet_replace', v_plumb, 'Western Toilet Replacement', 'western-toilet-full-replacement', 'Removal of existing Western toilet & compatible new Western toilet installation (Suggested ₹1,600 starting price).', 160000, 'Toilet', 'FIXED', false, true, now(), now()),

      -- Bath & Shower Accessories split per document pages 19-20
      ('svc_pl_shelf_install', v_plumb, 'Shelf Replacement / Installation', 'bathroom-shelf-replace-install', 'Bathroom shelf removal, drilling & mounting (price confirmed upon inspection).', 0, 'Bath & Shower', 'CONSULTATION', true, true, now(), now()),
      ('svc_pl_towel_rack_install', v_plumb, 'Towel Rack Replacement / Installation', 'towel-rack-replace-install', 'Towel rack removal, drilling & mounting (price confirmed upon inspection).', 0, 'Bath & Shower', 'CONSULTATION', true, true, now(), now()),

      -- Basin, Sink & Drain: Wash Basin Replacement (Suggested ₹399 starting price per document page 22)
      ('svc_pl_basin_replace', v_plumb, 'Wash Basin Replacement', 'wash-basin-full-replacement', 'Removal of existing washbasin & installation of compatible new washbasin (Suggested ₹399 starting price).', 39900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now()),

      -- Water Tank: Overhead Water Tank Replacement (Consultation Quote per document page 25)
      ('svc_pl_tank_replace', v_plumb, 'Overhead Water Tank Replacement', 'overhead-water-tank-full-replacement', 'Replacement price to be quoted based on tank capacity, accessibility and lifting requirements.', 0, 'Water Tank', 'CONSULTATION', true, true, now(), now())
    ON CONFLICT (id) DO UPDATE
    SET name = EXCLUDED.name,
        description = EXCLUDED.description,
        "basePrice" = EXCLUDED."basePrice",
        cluster = EXCLUDED.cluster,
        "pricingMode" = EXCLUDED."pricingMode",
        "isPricePending" = EXCLUDED."isPricePending",
        "isActive" = EXCLUDED."isActive",
        "updatedAt" = now();
  END IF;

  -- ==================== 3. AGENT SERVICE ELIGIBILITY BACKFILL ====================
  INSERT INTO public."AgentService" (id, "agentId", "serviceId", price, "isActive")
  SELECT
    gen_random_uuid()::text,
    ag."agentId",
    s.id,
    s."basePrice",
    true
  FROM (
    SELECT DISTINCT ags."agentId", svc."categoryId"
    FROM public."AgentService" ags
    JOIN public."Service" svc ON svc.id = ags."serviceId"
    WHERE ags."isActive" = true
  ) ag
  JOIN public."Service" s ON s."categoryId" = ag."categoryId"
  WHERE s."isActive" = true
    AND s."isPricePending" = false
    AND s."basePrice" > 0
  ON CONFLICT ("agentId", "serviceId") DO UPDATE
  SET "isActive" = true,
      price = EXCLUDED.price;
END $$;
