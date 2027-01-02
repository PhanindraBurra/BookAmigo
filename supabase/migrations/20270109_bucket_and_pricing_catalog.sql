-- Additive Migration: Global Customer Bucket persistence + 18-Page PDF Catalog & Price Reconciliation
-- Safe for existing rows: preserves historical Booking FKs by deactivating superseded merged rows rather than deleting them.

CREATE TABLE IF NOT EXISTS public."CustomerBucketItem" (
  id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
  "userId" text REFERENCES public."User"(id) ON DELETE CASCADE,
  "guestId" text,
  "serviceId" text NOT NULL REFERENCES public."Service"(id) ON DELETE CASCADE,
  "subcategoryKey" text NOT NULL DEFAULT '',
  "subcategoryLabel" text,
  quantity integer NOT NULL DEFAULT 1,
  "unitPricePaise" integer NOT NULL,
  "specJson" jsonb NOT NULL DEFAULT '{}'::jsonb,
  "createdAt" timestamp with time zone NOT NULL DEFAULT now(),
  "updatedAt" timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "CustomerBucketItem_owner_chk" CHECK ("userId" IS NOT NULL OR "guestId" IS NOT NULL),
  CONSTRAINT "CustomerBucketItem_qty_chk" CHECK (quantity >= 1 AND quantity <= 20),
  CONSTRAINT "CustomerBucketItem_price_chk" CHECK ("unitPricePaise" > 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS "CustomerBucketItem_user_service_subcat_uidx"
  ON public."CustomerBucketItem"("userId", "serviceId", "subcategoryKey")
  WHERE "userId" IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "CustomerBucketItem_guest_service_subcat_uidx"
  ON public."CustomerBucketItem"("guestId", "serviceId", "subcategoryKey")
  WHERE "guestId" IS NOT NULL;

CREATE INDEX IF NOT EXISTS "CustomerBucketItem_user_idx"
  ON public."CustomerBucketItem"("userId")
  WHERE "userId" IS NOT NULL;

ALTER TABLE public."CustomerBucketItem" ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE
  v_elec text;
  v_plumb text;
  v_clean text;
BEGIN
  SELECT id INTO v_elec FROM public."ServiceCategory" WHERE slug = 'electricians' LIMIT 1;
  SELECT id INTO v_plumb FROM public."ServiceCategory" WHERE slug = 'plumbers' LIMIT 1;
  SELECT id INTO v_clean FROM public."ServiceCategory" WHERE slug = 'house-cleaning' LIMIT 1;

  -- ==================== 1. ELECTRICIANS RECONCILIATION ====================
  IF v_elec IS NOT NULL THEN
    -- Archive merged consultation placeholder for plug replacement now that PDF Page 2 gives exact prices
    UPDATE public."Service"
    SET "isActive" = false, "updatedAt" = now()
    WHERE id = 'svc_el_plug';

    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      -- Bracket / Plug Replacement (2 Pin ₹69, Regular 3 Pin ₹79 from PDF Page 2 image)
      ('svc_el_plug_2pin', v_elec, 'Two-Pin Plug Replacement', 'two-pin-plug-replacement', '2-pin plug replacement and wiring connection check.', 6900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),
      ('svc_el_plug_3pin', v_elec, 'Three-Pin Plug (Regular) Replacement', 'three-pin-plug-replacement', 'Regular 3-pin plug replacement and earthing check.', 7900, 'Switch & Sockets', 'FIXED', false, true, now(), now()),

      -- Missing Fans from PDF Page 3
      ('svc_el_fan_smart', v_elec, 'Smart Fan Replace/Installation', 'smart-fan-replace-install', 'Smart remote/app-enabled ceiling fan installation or replacement.', 9900, 'Fans', 'FIXED', false, true, now(), now()),
      ('svc_el_fan_decorative', v_elec, 'Decorative Fan Replace/Installation', 'decorative-fan-replace-install', 'Decorative ceiling fan installation or replacement.', 9900, 'Fans', 'FIXED', false, true, now(), now()),

      -- Missing Hanging & Chandelier Lights from PDF Page 3
      ('svc_el_light_hanging_single', v_elec, 'Hanging Light (Single Lamp)', 'hanging-light-single-lamp', 'Single hanging pendant light installation or replacement.', 20000, 'Lights', 'FIXED', false, true, now(), now()),
      ('svc_el_light_hanging_cluster', v_elec, 'Hanging Light (Cluster 2-5 Lamps)', 'hanging-light-cluster-2-5', 'Cluster hanging light installation for 2 to 5 lamps.', 30000, 'Lights', 'FIXED', false, true, now(), now()),
      ('svc_el_light_hanging_large', v_elec, 'Hanging Light (Large >10 Lamps)', 'hanging-light-large-10-plus', 'Large hanging light installation for more than 10 lamps.', 45000, 'Lights', 'FIXED', false, true, now(), now()),
      ('svc_el_chandelier_small', v_elec, 'Chandelier Light (Small)', 'chandelier-light-small', 'Small chandelier mounting and wiring.', 40000, 'Lights', 'FIXED', false, true, now(), now()),
      ('svc_el_chandelier_medium', v_elec, 'Chandelier Light (Medium up to 6)', 'chandelier-light-medium-6', 'Medium chandelier mounting up to 6 lights.', 60000, 'Lights', 'FIXED', false, true, now(), now()),
      ('svc_el_chandelier_large', v_elec, 'Chandelier Light (Large 6+)', 'chandelier-light-large-6-plus', 'Large chandelier mounting with 6+ lights.', 80000, 'Lights', 'FIXED', false, true, now(), now())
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

  -- ==================== 2. PLUMBERS RECONCILIATION ====================
  IF v_plumb IS NOT NULL THEN
    -- Archive merged multi-price rows now that exact Repair vs Replacement rows are active
    UPDATE public."Service"
    SET "isActive" = false, "updatedAt" = now()
    WHERE id IN ('svc_pl_indian_toilet', 'svc_pl_western_toilet', 'svc_pl_bath_fixtures');

    -- Fix Geyser Connection (₹199 per PDF Page 6), Flush Tank Repair (₹199), Wash Basin Installation (₹399)
    UPDATE public."Service"
    SET "basePrice" = 19900, description = 'Geyser inlet and outlet plumbing connection.', "isPricePending" = false, "updatedAt" = now()
    WHERE id = 'svc_pl_geyser_conn';

    UPDATE public."Service"
    SET name = 'Flush Tank Repair', "basePrice" = 19900, description = 'Flush tank internal mechanism repair and leak check.', "isPricePending" = false, "updatedAt" = now()
    WHERE id = 'svc_pl_flush_tank';

    UPDATE public."Service"
    SET "basePrice" = 39900, description = 'Wash basin installation and drainage connection.', "isPricePending" = false, "updatedAt" = now()
    WHERE id = 'svc_pl_basin_install';

    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      -- Toilet (PDF Page 5)
      ('svc_pl_flush_replace', v_plumb, 'Flush Tank Replacement', 'flush-tank-replacement', 'Old flush tank removal and new tank installation.', 29900, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_indian_toilet_repair', v_plumb, 'Indian Toilet Repair', 'indian-toilet-repair', 'Indian WC / squatting pan leak and flush repair.', 50000, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_indian_toilet_install', v_plumb, 'Indian Toilet Installation', 'indian-toilet-installation', 'New Indian WC / squatting pan installation.', 150000, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_western_toilet_repair', v_plumb, 'Western Toilet Repair', 'western-toilet-repair', 'Western commode repair and leakage troubleshooting.', 60000, 'Toilet', 'FIXED', false, true, now(), now()),
      ('svc_pl_western_toilet_install', v_plumb, 'Western Toilet Installation', 'western-toilet-installation', 'Complete western commode installation and sealing.', 160000, 'Toilet', 'FIXED', false, true, now(), now()),

      -- Bath & Shower (PDF Page 6)
      ('svc_pl_tap_repair', v_plumb, 'Tap Repair', 'tap-repair', 'Dripping tap spindle, washer, or aerator repair.', 9900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_tap_replace', v_plumb, 'Tap Replacement', 'tap-replacement', 'Existing tap removal and new tap installation.', 14900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_shower_repair', v_plumb, 'Shower Repair', 'shower-repair', 'Overhead shower head flow and leakage repair.', 9900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_shower_replace', v_plumb, 'Shower Replacement', 'shower-replacement', 'New overhead shower head replacement.', 14900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_mixer_repair', v_plumb, 'Hot & Cold Mixer Repair', 'hot-cold-mixer-repair', 'Wall mixer cartridge and diverter repair.', 9900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_mixer_replace', v_plumb, 'Hot & Cold Mixer Replacement', 'hot-cold-mixer-replacement', 'Hot & cold wall mixer replacement.', 14900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_hand_shower_repair', v_plumb, 'Hand Shower Repair', 'hand-shower-repair', 'Hand shower hose and nozzle repair.', 9900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_hand_shower_replace', v_plumb, 'Hand Shower Replacement', 'hand-shower-replacement', 'Hand shower kit replacement and wall bracket fitting.', 14900, 'Bath & Shower', 'FIXED', false, true, now(), now()),
      ('svc_pl_bath_accessories', v_plumb, 'Soap Holder / Shelf / Towel Rack', 'bath-accessories-install', 'Price to be finalized by Admin or confirmed during consultation.', 0, 'Bath & Shower', 'CONSULTATION', true, true, now(), now()),

      -- Basin, Sink & Drain (PDF Page 6)
      ('svc_pl_basin_repair', v_plumb, 'Wash Basin Repair', 'wash-basin-repair', 'Wash basin leakage, bracket, or drain repair.', 24900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now()),
      ('svc_pl_pvc_leak', v_plumb, 'External PVC Pipeline Leakage Repair', 'external-pvc-pipeline-leak-repair', 'External PVC pipeline joint and leakage repair.', 19900, 'Basin, Sink & Drain', 'FIXED', false, true, now(), now())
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

  -- ==================== 3. HOUSE CLEANING PACKAGES (PDF PAGES 9-12) ====================
  IF v_clean IS NOT NULL THEN
    -- Keep existing priced rows (svc_hc_bathroom ₹399, svc_hc_move_in ₹499, Full Kitchen ₹399, Vessels ₹199, Appliances ₹299)
    -- Add Deep Bathroom Cleaning & Complete Bathroom Cleaning as Admin-confirmation pending (prices absent in PDF Pages 9-12)
    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      ('svc_hc_bath_deep', v_clean, 'Deep Bathroom Cleaning', 'deep-bathroom-cleaning', 'Est. 40-60 min. Price to be finalized by Admin or confirmed during consultation.', 0, 'Bathroom Cleaning', 'CONSULTATION', true, true, now(), now()),
      ('svc_hc_bath_complete', v_clean, 'Complete Bathroom Cleaning', 'complete-bathroom-cleaning', 'Est. 60-75 min. Price to be finalized by Admin or confirmed during consultation.', 0, 'Bathroom Cleaning', 'CONSULTATION', true, true, now(), now())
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

  -- ==================== 4. PRESERVE AGENT SERVICE ELIGIBILITY ====================
  -- Any agent who already had an active service in Electricians, Plumbers, or House Cleaning
  -- automatically receives the newly split fixed-price services in that same category.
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
