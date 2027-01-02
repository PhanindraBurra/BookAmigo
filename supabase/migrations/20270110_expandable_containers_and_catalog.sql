-- Additive Migration: Complete Document Service Variants (Bulb Only pending price, MCB pole labels, AgentService backfill)
DO $$
DECLARE
  v_elec text;
BEGIN
  SELECT id INTO v_elec FROM public."ServiceCategory" WHERE slug = 'electricians' LIMIT 1;

  IF v_elec IS NOT NULL THEN
    INSERT INTO public."Service" (id, "categoryId", name, slug, description, "basePrice", cluster, "pricingMode", "isPricePending", "isActive", "createdAt", "updatedAt")
    VALUES
      ('svc_el_bulb_only', v_elec, 'Bulb Installation / Replacement Only', 'bulb-only-replace-install', 'Bulb replacement or installation only. Separate price pending owner approval (Book Electrical Consultation or choose Bulb & Holder ₹39).', 0, 'Lights', 'CONSULTATION', true, true, now(), now())
    ON CONFLICT (id) DO UPDATE
    SET name = EXCLUDED.name,
        description = EXCLUDED.description,
        "basePrice" = EXCLUDED."basePrice",
        cluster = EXCLUDED.cluster,
        "pricingMode" = EXCLUDED."pricingMode",
        "isPricePending" = EXCLUDED."isPricePending",
        "isActive" = EXCLUDED."isActive",
        "updatedAt" = now();

    UPDATE public."Service"
    SET name = 'MCB / Fuse Replacement (Single / 1 MCB)',
        description = 'Document tier: One (Single-pole MCB / fuse replacement — ₹79).',
        "updatedAt" = now()
    WHERE id = 'svc_el_mcb_79';

    UPDATE public."Service"
    SET name = 'MCB / Fuse Replacement (Double / 2 MCB)',
        description = 'Document tier: Two (Double-pole / 2-unit MCB / fuse replacement — ₹99).',
        "updatedAt" = now()
    WHERE id = 'svc_el_mcb_99';

    UPDATE public."Service"
    SET name = 'MCB / Fuse Replacement (Triple / ₹119 Tier)',
        description = 'Document tier: ₹119 (Triple-pole / heavy-duty MCB tier — exact pole spec pending owner confirmation).',
        "updatedAt" = now()
    WHERE id = 'svc_el_mcb_119';

    UPDATE public."Service"
    SET name = 'MCB / Fuse Replacement (Four-Pole / ₹149 Tier)',
        description = 'Document tier: ₹149 (Four-pole / heavy-duty MCB tier — exact pole spec pending owner confirmation).',
        "updatedAt" = now()
    WHERE id = 'svc_el_mcb_149';
  END IF;
END $$;
