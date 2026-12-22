-- Additive, reversible migration for Agent Onboarding Screens 05, 06, and 07

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "languages" TEXT[] NOT NULL DEFAULT '{}'::TEXT[],
  ADD COLUMN IF NOT EXISTS "experienceLabel" TEXT,
  ADD COLUMN IF NOT EXISTS "profilePhotoPath" TEXT,
  ADD COLUMN IF NOT EXISTS "hourlyRateInr" INTEGER;

ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_hourlyRateInr_positive";

ALTER TABLE public."AgentProfile"
  ADD CONSTRAINT "AgentProfile_hourlyRateInr_positive"
  CHECK ("hourlyRateInr" IS NULL OR "hourlyRateInr" > 0);

CREATE TABLE IF NOT EXISTS public."AgentLegalAcceptance" (
  "id" TEXT PRIMARY KEY,
  "userId" TEXT NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "role" public."UserRole" NOT NULL,
  "termsVersion" TEXT NOT NULL,
  "privacyVersion" TEXT NOT NULL,
  "acceptedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "platform" TEXT,
  "sourceIpHash" TEXT,
  CONSTRAINT "AgentLegalAcceptance_user_versions_unique"
    UNIQUE ("userId", "termsVersion", "privacyVersion")
);

CREATE INDEX IF NOT EXISTS "AgentLegalAcceptance_userId_acceptedAt_idx"
  ON public."AgentLegalAcceptance" ("userId", "acceptedAt" DESC);

ALTER TABLE public."AgentLegalAcceptance" ENABLE ROW LEVEL SECURITY;

-- Transactional service configuration RPC so AgentService + AgentProfile updates are atomic
CREATE OR REPLACE FUNCTION public.bookamigo_save_agent_services(
  p_agent_id TEXT,
  p_coverage_radius INTEGER,
  p_hourly_rate_inr INTEGER,
  p_items JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_item JSONB;
  v_service_id TEXT;
  v_price INTEGER;
  v_active BOOLEAN;
  v_kept_ids TEXT[] := '{}'::TEXT[];
BEGIN
  IF p_coverage_radius IS NULL OR p_coverage_radius < 1 OR p_coverage_radius > 200 THEN
    RAISE EXCEPTION 'INVALID_RADIUS';
  END IF;
  IF p_hourly_rate_inr IS NULL OR p_hourly_rate_inr <= 0 THEN
    RAISE EXCEPTION 'INVALID_RATE';
  END IF;
  IF p_items IS NULL OR jsonb_typeof(p_items) <> 'array' OR jsonb_array_length(p_items) = 0 THEN
    RAISE EXCEPTION 'EMPTY_SERVICES';
  END IF;

  UPDATE public."AgentProfile"
  SET "coverageRadius" = p_coverage_radius,
      "hourlyRateInr" = p_hourly_rate_inr,
      "updatedAt" = NOW()
  WHERE "id" = p_agent_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'AGENT_PROFILE_NOT_FOUND';
  END IF;

  FOR v_item IN SELECT * FROM jsonb_array_elements(p_items)
  LOOP
    v_service_id := NULLIF(BTRIM(COALESCE(v_item->>'serviceId', '')), '');
    v_price := COALESCE((v_item->>'pricePaise')::INTEGER, 0);
    v_active := COALESCE((v_item->>'isActive')::BOOLEAN, true);

    IF v_service_id IS NULL OR v_price <= 0 THEN
      RAISE EXCEPTION 'INVALID_SERVICE_ITEM';
    END IF;

    IF NOT EXISTS (
      SELECT 1
      FROM public."Service" s
      JOIN public."ServiceCategory" c ON c."id" = s."categoryId"
      WHERE s."id" = v_service_id AND s."isActive" = true AND c."isActive" = true
    ) THEN
      RAISE EXCEPTION 'INACTIVE_OR_UNKNOWN_SERVICE';
    END IF;

    INSERT INTO public."AgentService" ("id", "agentId", "serviceId", "price", "isActive")
    VALUES (gen_random_uuid()::TEXT, p_agent_id, v_service_id, v_price, v_active)
    ON CONFLICT ("agentId", "serviceId") DO UPDATE
      SET "price" = EXCLUDED."price",
          "isActive" = EXCLUDED."isActive";

    v_kept_ids := array_append(v_kept_ids, v_service_id);
  END LOOP;

  DELETE FROM public."AgentService"
  WHERE "agentId" = p_agent_id
    AND NOT ("serviceId" = ANY(v_kept_ids));

  RETURN jsonb_build_object(
    'agentId', p_agent_id,
    'coverageRadius', p_coverage_radius,
    'hourlyRateInr', p_hourly_rate_inr,
    'serviceCount', jsonb_array_length(p_items)
  );
END;
$$;

REVOKE ALL ON FUNCTION public.bookamigo_save_agent_services(TEXT, INTEGER, INTEGER, JSONB) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.bookamigo_save_agent_services(TEXT, INTEGER, INTEGER, JSONB) TO service_role;
