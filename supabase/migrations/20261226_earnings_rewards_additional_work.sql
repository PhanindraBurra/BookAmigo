-- Screens 18, 19 & 20: Earnings & Payouts, Professional Rewards, Additional Work Proposals
-- Additive, idempotent, zero destructive changes to existing Customer/Agent/Admin tables.

ALTER TYPE public."PayoutStatus" ADD VALUE IF NOT EXISTS 'REVERSED';

ALTER TABLE public."Payout"
  ADD COLUMN IF NOT EXISTS "method" TEXT,
  ADD COLUMN IF NOT EXISTS "maskedDestination" TEXT,
  ADD COLUMN IF NOT EXISTS "failureReason" TEXT,
  ADD COLUMN IF NOT EXISTS "initiatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  ADD COLUMN IF NOT EXISTS "completedAt" TIMESTAMPTZ;

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "payoutAccountType" TEXT,
  ADD COLUMN IF NOT EXISTS "payoutAccountMask" TEXT,
  ADD COLUMN IF NOT EXISTS "payoutVerificationStatus" TEXT NOT NULL DEFAULT 'UNCONFIGURED';

ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_payoutVerificationStatus_check";

ALTER TABLE public."AgentProfile"
  ADD CONSTRAINT "AgentProfile_payoutVerificationStatus_check"
  CHECK ("payoutVerificationStatus" IN ('UNCONFIGURED', 'PENDING_VERIFICATION', 'VERIFIED'));

-- Backfill masked payout status for Agents that already configured UPI/payoutAccount
UPDATE public."AgentProfile"
SET "payoutAccountType" = CASE
      WHEN "payoutAccount" LIKE 'UPI:%' THEN 'UPI'
      WHEN "payoutAccount" LIKE 'BANK:%' THEN 'BANK'
      ELSE "payoutAccountType"
    END,
    "payoutAccountMask" = CASE
      WHEN "payoutAccount" IS NOT NULL THEN '****' || RIGHT("payoutAccount", 4)
      ELSE "payoutAccountMask"
    END,
    "payoutVerificationStatus" = CASE
      WHEN "payoutAccount" IS NOT NULL AND "payoutVerificationStatus" = 'UNCONFIGURED' THEN 'PENDING_VERIFICATION'
      ELSE "payoutVerificationStatus"
    END
WHERE "payoutAccount" IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Screen 20: Unified Additional Work Proposals & Customer Requests
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public."AdditionalWorkItem" (
  "id" TEXT PRIMARY KEY,
  "bookingId" TEXT NOT NULL REFERENCES public."Booking"("id") ON DELETE CASCADE,
  "agentId" TEXT NOT NULL REFERENCES public."AgentProfile"("id") ON DELETE CASCADE,
  "customerId" TEXT NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "initiatedBy" TEXT NOT NULL CHECK ("initiatedBy" IN ('AGENT', 'CUSTOMER')),
  "title" TEXT NOT NULL,
  "description" TEXT NOT NULL,
  "reason" TEXT,
  "preferredTiming" TEXT,
  "originalBookingAmountPaise" INTEGER NOT NULL CHECK ("originalBookingAmountPaise" >= 0),
  "proposedPricePaise" INTEGER CHECK ("proposedPricePaise" IS NULL OR "proposedPricePaise" > 0),
  "proposedDurationMins" INTEGER CHECK ("proposedDurationMins" IS NULL OR ("proposedDurationMins" >= 15 AND "proposedDurationMins" <= 480)),
  "revisedTotalPaise" INTEGER NOT NULL CHECK ("revisedTotalPaise" >= 0),
  "evidencePaths" TEXT[] NOT NULL DEFAULT '{}'::TEXT[],
  "status" TEXT NOT NULL CHECK (
    "status" IN (
      'SUBMITTED',
      'AWAITING_AGENT_QUOTE',
      'AWAITING_CUSTOMER_APPROVAL',
      'APPROVED',
      'REJECTED',
      'CANCELLED',
      'EXPIRED'
    )
  ),
  "customerDecisionNote" TEXT,
  "decidedAt" TIMESTAMPTZ,
  "decidedByUserId" TEXT,
  "paymentStatus" TEXT NOT NULL DEFAULT 'NOT_REQUIRED' CHECK (
    "paymentStatus" IN ('NOT_REQUIRED', 'PENDING', 'PAID', 'FAILED')
  ),
  "paymentOrderId" TEXT,
  "paymentId" TEXT,
  "idempotencyKey" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS "AdditionalWorkItem_bookingId_createdAt_idx"
  ON public."AdditionalWorkItem" ("bookingId", "createdAt" DESC);

CREATE INDEX IF NOT EXISTS "AdditionalWorkItem_agentId_status_idx"
  ON public."AdditionalWorkItem" ("agentId", "status", "createdAt" DESC);

CREATE UNIQUE INDEX IF NOT EXISTS "AdditionalWorkItem_booking_initiator_idemp_key"
  ON public."AdditionalWorkItem" ("bookingId", "initiatedBy", "idempotencyKey")
  WHERE "idempotencyKey" IS NOT NULL;

ALTER TABLE public."AdditionalWorkItem" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."AdditionalWorkItem" FORCE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public."AdditionalWorkItem" FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public."AdditionalWorkItem" TO service_role;

ALTER TABLE public."Payment"
  ADD COLUMN IF NOT EXISTS "additionalWorkId" TEXT REFERENCES public."AdditionalWorkItem"("id") ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS "Payment_additionalWorkId_idx"
  ON public."Payment" ("additionalWorkId")
  WHERE "additionalWorkId" IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Screen 18: Authoritative Agent Earnings Ledger
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public."AgentEarningEntry" (
  "id" TEXT PRIMARY KEY,
  "agentId" TEXT NOT NULL REFERENCES public."AgentProfile"("id") ON DELETE CASCADE,
  "bookingId" TEXT REFERENCES public."Booking"("id") ON DELETE SET NULL,
  "additionalWorkId" TEXT REFERENCES public."AdditionalWorkItem"("id") ON DELETE SET NULL,
  "entryType" TEXT NOT NULL CHECK (
    "entryType" IN ('BOOKING_EARNING', 'ADDITIONAL_WORK', 'REFUND_REVERSAL', 'ADJUSTMENT')
  ),
  "referenceCode" TEXT NOT NULL,
  "serviceName" TEXT NOT NULL,
  "customerDisplayName" TEXT NOT NULL,
  "grossAmountPaise" INTEGER NOT NULL,
  "platformFeePaise" INTEGER,
  "netEarningPaise" INTEGER NOT NULL,
  "currency" TEXT NOT NULL DEFAULT 'INR',
  "status" TEXT NOT NULL CHECK ("status" IN ('PENDING_REVIEW', 'CONFIRMED', 'PAID', 'REVERSED')),
  "note" TEXT,
  "eventKey" TEXT NOT NULL,
  "earnedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS "AgentEarningEntry_agent_eventKey_key"
  ON public."AgentEarningEntry" ("agentId", "eventKey");

CREATE INDEX IF NOT EXISTS "AgentEarningEntry_agent_earnedAt_idx"
  ON public."AgentEarningEntry" ("agentId", "earnedAt" DESC);

ALTER TABLE public."AgentEarningEntry" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."AgentEarningEntry" FORCE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public."AgentEarningEntry" FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public."AgentEarningEntry" TO service_role;

-- Idempotently backfill existing COMPLETED bookings into AgentEarningEntry (gross = net until client configures commission policy)
INSERT INTO public."AgentEarningEntry" (
  "id", "agentId", "bookingId", "entryType", "referenceCode",
  "serviceName", "customerDisplayName", "grossAmountPaise", "platformFeePaise",
  "netEarningPaise", "currency", "status", "note", "eventKey", "earnedAt"
)
SELECT
  gen_random_uuid()::TEXT,
  b."agentId",
  b."id",
  'BOOKING_EARNING',
  'BA-' || UPPER(RIGHT(b."id", 6)),
  COALESCE(s."name", 'Home Service'),
  COALESCE(NULLIF(BTRIM(u."name"), ''), 'Customer'),
  b."totalAmount",
  NULL,
  b."totalAmount",
  'INR',
  'PENDING_REVIEW',
  'Completed job total recorded; awaiting manager review & bank payout',
  'BOOKING:' || b."id",
  COALESCE(b."updatedAt", b."scheduledAt", b."createdAt", NOW())
FROM public."Booking" b
JOIN public."AgentProfile" ap ON ap."id" = b."agentId"
LEFT JOIN public."Service" s ON s."id" = b."serviceId"
LEFT JOIN public."User" u ON u."id" = b."customerId"
WHERE b."status" = 'COMPLETED'
  AND b."agentId" IS NOT NULL
ON CONFLICT ("agentId", "eventKey") DO NOTHING;

-- ---------------------------------------------------------------------------
-- Screen 19: Professional Reward Programs & Auditable Reward Ledger
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public."RewardProgram" (
  "id" TEXT PRIMARY KEY,
  "code" TEXT NOT NULL UNIQUE,
  "title" TEXT NOT NULL,
  "description" TEXT NOT NULL,
  "category" TEXT NOT NULL CHECK (
    "category" IN ('COMPLETION', 'RATING', 'PERFORMANCE', 'PROMOTIONAL', 'CAMPAIGN', 'MILESTONE')
  ),
  "pointsValue" INTEGER NOT NULL CHECK ("pointsValue" >= 0),
  "eligibilityCriteria" TEXT NOT NULL,
  "targetCount" INTEGER,
  "startsAt" TIMESTAMPTZ,
  "endsAt" TIMESTAMPTZ,
  "status" TEXT NOT NULL DEFAULT 'ACTIVE' CHECK ("status" IN ('ACTIVE', 'PAUSED', 'ENDED', 'UNAVAILABLE')),
  "isRedemptionEnabled" BOOLEAN NOT NULL DEFAULT FALSE,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public."RewardProgram" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."RewardProgram" FORCE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public."RewardProgram" FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public."RewardProgram" TO service_role;

CREATE TABLE IF NOT EXISTS public."AgentRewardEntry" (
  "id" TEXT PRIMARY KEY,
  "agentId" TEXT NOT NULL REFERENCES public."AgentProfile"("id") ON DELETE CASCADE,
  "programId" TEXT REFERENCES public."RewardProgram"("id") ON DELETE SET NULL,
  "bookingId" TEXT REFERENCES public."Booking"("id") ON DELETE SET NULL,
  "referenceCode" TEXT NOT NULL,
  "title" TEXT NOT NULL,
  "rewardType" TEXT NOT NULL CHECK (
    "rewardType" IN ('EARNED', 'ADJUSTMENT', 'REVERSAL', 'EXPIRED', 'REDEEMED')
  ),
  "pointsDelta" INTEGER NOT NULL,
  "status" TEXT NOT NULL CHECK ("status" IN ('CREDITED', 'PENDING', 'EXPIRED', 'REVERSED')),
  "reason" TEXT,
  "eventKey" TEXT,
  "expiresAt" TIMESTAMPTZ,
  "createdByAdminId" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS "AgentRewardEntry_agent_eventKey_key"
  ON public."AgentRewardEntry" ("agentId", "eventKey")
  WHERE "eventKey" IS NOT NULL;

CREATE INDEX IF NOT EXISTS "AgentRewardEntry_agent_createdAt_idx"
  ON public."AgentRewardEntry" ("agentId", "createdAt" DESC);

ALTER TABLE public."AgentRewardEntry" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."AgentRewardEntry" FORCE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public."AgentRewardEntry" FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public."AgentRewardEntry" TO service_role;

-- ---------------------------------------------------------------------------
-- Server Triggers & Atomic RPCs for Bookings -> Ledger + Screen 20 Proposals
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.bookamigo_sync_booking_completion_ledger()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_service_name TEXT;
  v_customer_name TEXT;
BEGIN
  IF NEW."agentId" IS NULL THEN
    RETURN NEW;
  END IF;

  IF NEW."status" = 'COMPLETED' AND (OLD."status" IS DISTINCT FROM 'COMPLETED') THEN
    SELECT s."name" INTO v_service_name FROM public."Service" s WHERE s."id" = NEW."serviceId";
    SELECT COALESCE(NULLIF(BTRIM(u."name"), ''), 'Customer')
    INTO v_customer_name FROM public."User" u WHERE u."id" = NEW."customerId";

    INSERT INTO public."AgentEarningEntry" (
      "id", "agentId", "bookingId", "entryType", "referenceCode",
      "serviceName", "customerDisplayName", "grossAmountPaise", "platformFeePaise",
      "netEarningPaise", "currency", "status", "note", "eventKey", "earnedAt"
    )
    VALUES (
      gen_random_uuid()::TEXT,
      NEW."agentId",
      NEW."id",
      'BOOKING_EARNING',
      'BA-' || UPPER(RIGHT(NEW."id", 6)),
      COALESCE(v_service_name, 'Home Service'),
      COALESCE(v_customer_name, 'Customer'),
      NEW."totalAmount",
      NULL,
      NEW."totalAmount",
      'INR',
      'PENDING_REVIEW',
      'Completed job recorded; awaiting manager review & bank payout',
      'BOOKING:' || NEW."id",
      NOW()
    )
    ON CONFLICT ("agentId", "eventKey") DO NOTHING;
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS bookamigo_sync_booking_completion_ledger_trg ON public."Booking";
CREATE TRIGGER bookamigo_sync_booking_completion_ledger_trg
  AFTER UPDATE OF "status" ON public."Booking"
  FOR EACH ROW
  EXECUTE FUNCTION public.bookamigo_sync_booking_completion_ledger();

REVOKE ALL ON FUNCTION public.bookamigo_sync_booking_completion_ledger() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.bookamigo_sync_booking_completion_ledger() TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_create_additional_work(
  p_actor_user_id TEXT,
  p_booking_id TEXT,
  p_initiated_by TEXT,
  p_title TEXT,
  p_description TEXT,
  p_reason TEXT,
  p_preferred_timing TEXT,
  p_proposed_price_paise INTEGER,
  p_proposed_duration_mins INTEGER,
  p_evidence_paths TEXT[],
  p_idempotency_key TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_booking RECORD;
  v_agent_user_id TEXT;
  v_existing RECORD;
  v_inserted RECORD;
  v_status TEXT;
  v_revised_total INTEGER;
BEGIN
  IF p_initiated_by NOT IN ('AGENT', 'CUSTOMER') THEN
    RAISE EXCEPTION 'INVALID_INITIATOR';
  END IF;
  IF NULLIF(BTRIM(COALESCE(p_description, '')), '') IS NULL THEN
    RAISE EXCEPTION 'DESCRIPTION_REQUIRED';
  END IF;
  IF p_proposed_price_paise IS NOT NULL AND p_proposed_price_paise <= 0 THEN
    RAISE EXCEPTION 'INVALID_PRICE';
  END IF;
  IF p_initiated_by = 'AGENT' AND (p_proposed_price_paise IS NULL OR p_proposed_price_paise <= 0) THEN
    RAISE EXCEPTION 'PRICE_REQUIRED';
  END IF;
  IF p_proposed_duration_mins IS NOT NULL AND (p_proposed_duration_mins < 15 OR p_proposed_duration_mins > 480) THEN
    RAISE EXCEPTION 'INVALID_DURATION';
  END IF;

  PERFORM pg_advisory_xact_lock(hashtext('additional_work:' || p_booking_id));

  SELECT b.*, ap."userId" AS "agentUserId"
  INTO v_booking
  FROM public."Booking" b
  LEFT JOIN public."AgentProfile" ap ON ap."id" = b."agentId"
  WHERE b."id" = p_booking_id
  FOR UPDATE OF b;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'BOOKING_NOT_FOUND';
  END IF;

  IF v_booking."agentId" IS NULL THEN
    RAISE EXCEPTION 'NO_ASSIGNED_AGENT';
  END IF;

  v_agent_user_id := v_booking."agentUserId";
  IF p_initiated_by = 'AGENT' AND v_agent_user_id IS DISTINCT FROM p_actor_user_id THEN
    RAISE EXCEPTION 'FORBIDDEN_BOOKING_AGENT';
  END IF;
  IF p_initiated_by = 'CUSTOMER' AND v_booking."customerId" IS DISTINCT FROM p_actor_user_id THEN
    RAISE EXCEPTION 'FORBIDDEN_BOOKING_CUSTOMER';
  END IF;

  IF v_booking."status" NOT IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS') THEN
    RAISE EXCEPTION 'BOOKING_NOT_ELIGIBLE';
  END IF;

  IF NULLIF(BTRIM(COALESCE(p_idempotency_key, '')), '') IS NOT NULL THEN
    SELECT aw.* INTO v_existing
    FROM public."AdditionalWorkItem" aw
    WHERE aw."bookingId" = p_booking_id
      AND aw."initiatedBy" = p_initiated_by
      AND aw."idempotencyKey" = p_idempotency_key
    LIMIT 1;
    IF FOUND THEN
      RETURN to_jsonb(v_existing);
    END IF;
  END IF;

  v_status := CASE
    WHEN p_initiated_by = 'AGENT' THEN 'AWAITING_CUSTOMER_APPROVAL'
    ELSE 'AWAITING_AGENT_QUOTE'
  END;
  v_revised_total := v_booking."totalAmount" + COALESCE(p_proposed_price_paise, 0);

  INSERT INTO public."AdditionalWorkItem" (
    "id", "bookingId", "agentId", "customerId", "initiatedBy",
    "title", "description", "reason", "preferredTiming",
    "originalBookingAmountPaise", "proposedPricePaise", "proposedDurationMins", "revisedTotalPaise",
    "evidencePaths", "status", "paymentStatus", "idempotencyKey", "createdAt", "updatedAt"
  )
  VALUES (
    gen_random_uuid()::TEXT,
    p_booking_id,
    v_booking."agentId",
    v_booking."customerId",
    p_initiated_by,
    COALESCE(NULLIF(BTRIM(COALESCE(p_title, '')), ''), 'Additional Service Work'),
    BTRIM(p_description),
    NULLIF(BTRIM(COALESCE(p_reason, '')), ''),
    NULLIF(BTRIM(COALESCE(p_preferred_timing, '')), ''),
    v_booking."totalAmount",
    p_proposed_price_paise,
    p_proposed_duration_mins,
    v_revised_total,
    COALESCE(p_evidence_paths, '{}'::TEXT[]),
    v_status,
    'NOT_REQUIRED',
    NULLIF(BTRIM(COALESCE(p_idempotency_key, '')), ''),
    NOW(),
    NOW()
  )
  RETURNING * INTO v_inserted;

  RETURN to_jsonb(v_inserted);
END;
$$;

CREATE OR REPLACE FUNCTION public.bookamigo_agent_quote_additional_work(
  p_agent_user_id TEXT,
  p_item_id TEXT,
  p_proposed_price_paise INTEGER,
  p_proposed_duration_mins INTEGER,
  p_reason TEXT,
  p_evidence_paths TEXT[]
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_item RECORD;
  v_booking RECORD;
  v_updated RECORD;
BEGIN
  IF p_proposed_price_paise IS NULL OR p_proposed_price_paise <= 0 THEN
    RAISE EXCEPTION 'INVALID_PRICE';
  END IF;
  IF p_proposed_duration_mins IS NOT NULL AND (p_proposed_duration_mins < 15 OR p_proposed_duration_mins > 480) THEN
    RAISE EXCEPTION 'INVALID_DURATION';
  END IF;

  SELECT aw.*, ap."userId" AS "agentUserId"
  INTO v_item
  FROM public."AdditionalWorkItem" aw
  JOIN public."AgentProfile" ap ON ap."id" = aw."agentId"
  WHERE aw."id" = p_item_id
  FOR UPDATE OF aw;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'PROPOSAL_NOT_FOUND';
  END IF;
  IF v_item."agentUserId" IS DISTINCT FROM p_agent_user_id THEN
    RAISE EXCEPTION 'FORBIDDEN_PROPOSAL_AGENT';
  END IF;

  SELECT b.* INTO v_booking FROM public."Booking" b WHERE b."id" = v_item."bookingId" FOR SHARE;
  IF v_booking."status" NOT IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS') THEN
    RAISE EXCEPTION 'BOOKING_NOT_ELIGIBLE';
  END IF;
  IF v_item."status" <> 'AWAITING_AGENT_QUOTE' THEN
    RAISE EXCEPTION 'INVALID_PROPOSAL_STATE';
  END IF;

  UPDATE public."AdditionalWorkItem"
  SET "proposedPricePaise" = p_proposed_price_paise,
      "proposedDurationMins" = COALESCE(p_proposed_duration_mins, "proposedDurationMins"),
      "reason" = COALESCE(NULLIF(BTRIM(COALESCE(p_reason, '')), ''), "reason"),
      "evidencePaths" = CASE
        WHEN p_evidence_paths IS NOT NULL AND array_length(p_evidence_paths, 1) > 0 THEN p_evidence_paths
        ELSE "evidencePaths"
      END,
      "revisedTotalPaise" = "originalBookingAmountPaise" + p_proposed_price_paise,
      "status" = 'AWAITING_CUSTOMER_APPROVAL',
      "updatedAt" = NOW()
  WHERE "id" = p_item_id
  RETURNING * INTO v_updated;

  RETURN to_jsonb(v_updated);
END;
$$;

CREATE OR REPLACE FUNCTION public.bookamigo_decide_additional_work(
  p_customer_id TEXT,
  p_item_id TEXT,
  p_decision TEXT,
  p_note TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_item RECORD;
  v_booking RECORD;
  v_next_status TEXT;
  v_next_payment_status TEXT;
  v_updated RECORD;
BEGIN
  IF p_decision NOT IN ('APPROVE', 'REJECT') THEN
    RAISE EXCEPTION 'INVALID_DECISION';
  END IF;

  SELECT aw.* INTO v_item
  FROM public."AdditionalWorkItem" aw
  WHERE aw."id" = p_item_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'PROPOSAL_NOT_FOUND';
  END IF;
  IF v_item."customerId" IS DISTINCT FROM p_customer_id THEN
    RAISE EXCEPTION 'FORBIDDEN_DECISION_ACTOR';
  END IF;
  IF v_item."status" <> 'AWAITING_CUSTOMER_APPROVAL' THEN
    RAISE EXCEPTION 'PROPOSAL_NOT_AWAITING_APPROVAL';
  END IF;

  SELECT b.* INTO v_booking FROM public."Booking" b WHERE b."id" = v_item."bookingId" FOR SHARE;
  IF p_decision = 'APPROVE' AND v_booking."status" IN ('CANCELLED', 'DISPUTED') THEN
    RAISE EXCEPTION 'BOOKING_NOT_ELIGIBLE';
  END IF;

  IF p_decision = 'APPROVE' THEN
    IF COALESCE(v_item."proposedPricePaise", 0) <= 0 THEN
      RAISE EXCEPTION 'PRICE_REQUIRED';
    END IF;
    v_next_status := 'APPROVED';
    v_next_payment_status := 'PENDING';
  ELSE
    v_next_status := 'REJECTED';
    v_next_payment_status := 'NOT_REQUIRED';
  END IF;

  -- Preserve original Booking.totalAmount and status untouched!
  UPDATE public."AdditionalWorkItem"
  SET "status" = v_next_status,
      "paymentStatus" = v_next_payment_status,
      "customerDecisionNote" = NULLIF(BTRIM(COALESCE(p_note, '')), ''),
      "decidedAt" = NOW(),
      "decidedByUserId" = p_customer_id,
      "updatedAt" = NOW()
  WHERE "id" = p_item_id
  RETURNING * INTO v_updated;

  RETURN to_jsonb(v_updated);
END;
$$;

REVOKE ALL ON FUNCTION public.bookamigo_create_additional_work(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, INTEGER, INTEGER, TEXT[], TEXT) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_create_additional_work(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, INTEGER, INTEGER, TEXT[], TEXT) TO service_role;

REVOKE ALL ON FUNCTION public.bookamigo_agent_quote_additional_work(TEXT, TEXT, INTEGER, INTEGER, TEXT, TEXT[]) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_agent_quote_additional_work(TEXT, TEXT, INTEGER, INTEGER, TEXT, TEXT[]) TO service_role;

REVOKE ALL ON FUNCTION public.bookamigo_decide_additional_work(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_decide_additional_work(TEXT, TEXT, TEXT, TEXT) TO service_role;
