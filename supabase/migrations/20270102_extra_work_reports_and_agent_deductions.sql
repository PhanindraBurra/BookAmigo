-- Owner approval required before applying to production.
-- Additive migration: Verification document path on AgentProfile, Customer post-completion
-- Extra Work Reports sent to Admin, and automatic negative deduction on Agent's next work/payout.

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "verificationDocPath" text;

CREATE TABLE IF NOT EXISTS public."ExtraWorkReport" (
  "id" text PRIMARY KEY,
  "bookingId" text NOT NULL UNIQUE REFERENCES public."Booking"("id") ON DELETE CASCADE,
  "customerId" text NOT NULL,
  "agentId" text,
  "workDescription" text NOT NULL,
  "extraPaidPaise" integer NOT NULL CHECK ("extraPaidPaise" > 0),
  "status" text NOT NULL DEFAULT 'PENDING_ADMIN_REVIEW'
    CHECK ("status" IN ('PENDING_ADMIN_REVIEW', 'DEDUCTED_FROM_NEXT_WORK', 'DISMISSED')),
  "adminNote" text,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS "ExtraWorkReport_agentId_idx" ON public."ExtraWorkReport"("agentId");
CREATE INDEX IF NOT EXISTS "ExtraWorkReport_status_idx" ON public."ExtraWorkReport"("status");

REVOKE ALL ON TABLE public."ExtraWorkReport" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public."ExtraWorkReport" TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_report_extra_work(
  p_customer_id text,
  p_booking_id text,
  p_work_description text,
  p_extra_paid_paise integer
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_booking record;
  v_report record;
  v_clean_desc text;
  v_event_key text;
BEGIN
  v_clean_desc := trim(coalesce(p_work_description, ''));
  IF length(v_clean_desc) < 2 OR length(v_clean_desc) > 500 THEN
    RAISE EXCEPTION 'INVALID_DESCRIPTION';
  END IF;
  IF p_extra_paid_paise IS NULL OR p_extra_paid_paise <= 0 THEN
    RAISE EXCEPTION 'INVALID_AMOUNT';
  END IF;

  SELECT * INTO v_booking FROM public."Booking" WHERE id = p_booking_id FOR SHARE;
  IF NOT FOUND OR v_booking."customerId" <> p_customer_id THEN
    RAISE EXCEPTION 'BOOKING_NOT_OWNED';
  END IF;
  IF v_booking.status <> 'COMPLETED' THEN
    RAISE EXCEPTION 'BOOKING_NOT_COMPLETED';
  END IF;

  INSERT INTO public."ExtraWorkReport" (
    id, "bookingId", "customerId", "agentId",
    "workDescription", "extraPaidPaise", status, "createdAt", "updatedAt"
  ) VALUES (
    gen_random_uuid()::text, p_booking_id, p_customer_id, v_booking."agentId",
    v_clean_desc, p_extra_paid_paise, 'PENDING_ADMIN_REVIEW', now(), now()
  )
  ON CONFLICT ("bookingId") DO UPDATE
  SET "workDescription" = excluded."workDescription",
      "extraPaidPaise" = excluded."extraPaidPaise",
      status = 'PENDING_ADMIN_REVIEW',
      "updatedAt" = now()
  RETURNING * INTO v_report;

  -- Queue an automatic deduction against the Agent's next work/payout (idempotent per booking).
  IF v_booking."agentId" IS NOT NULL THEN
    v_event_key := 'extra_work_deduction:' || p_booking_id;
    INSERT INTO public."AgentEarningEntry" (
      id, "agentId", "bookingId", "entryType", "referenceCode",
      "serviceName", "customerDisplayName",
      "grossAmountPaise", "platformFeePaise", "netEarningPaise",
      currency, status, note, "eventKey", "earnedAt", "createdAt", "updatedAt"
    ) VALUES (
      gen_random_uuid()::text, v_booking."agentId", p_booking_id,
      'EXTRA_WORK_RECOVERY_DEDUCTION',
      'EX-' || upper(right(p_booking_id, 6)),
      'Extra Work Recovery Deduction',
      'Customer Report',
      p_extra_paid_paise,
      0,
      -p_extra_paid_paise,
      'INR',
      'DEDUCTED_FROM_NEXT_WORK',
      'Extra work reported by customer: ' || v_clean_desc || '. Deducted from next payout pending admin verification.',
      v_event_key,
      now(), now(), now()
    )
    ON CONFLICT ("agentId", "eventKey") DO UPDATE
    SET "grossAmountPaise" = -excluded."netEarningPaise",
        "netEarningPaise" = excluded."netEarningPaise",
        note = excluded.note,
        "updatedAt" = now();
  END IF;

  INSERT INTO public."BookingStatusEvent" (id, "bookingId", "actorId", status, note, "createdAt")
  VALUES (
    gen_random_uuid()::text,
    p_booking_id,
    p_customer_id,
    'COMPLETED',
    'Customer reported extra work paid directly (₹' || (p_extra_paid_paise / 100) || '): ' || v_clean_desc || '. Sent to Admin; queued for deduction from Agent next payout.',
    now()
  );

  RETURN to_jsonb(v_report);
END; $$;

REVOKE ALL ON FUNCTION public.bookamigo_report_extra_work(text, text, text, integer) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_report_extra_work(text, text, text, integer) TO service_role;
