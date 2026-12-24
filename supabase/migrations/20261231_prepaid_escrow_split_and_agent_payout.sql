-- Owner approval required before applying to production.
-- Additive migration: Prepaid online-only booking (no COD), Admin Escrow Wallet hold,
-- and automatic completion split (15% platform fee -> Admin account, 100% service fee -> Agent payout).

ALTER TABLE public."Booking"
  ADD COLUMN IF NOT EXISTS "serviceAmountPaise" integer,
  ADD COLUMN IF NOT EXISTS "platformFeePaise" integer,
  ADD COLUMN IF NOT EXISTS "escrowStatus" text NOT NULL DEFAULT 'NOT_PAID',
  ADD COLUMN IF NOT EXISTS "paymentMode" text NOT NULL DEFAULT 'PREPAID_ONLINE';

CREATE TABLE IF NOT EXISTS public."EscrowSplitLedger" (
  "id" text PRIMARY KEY,
  "bookingId" text NOT NULL UNIQUE REFERENCES public."Booking"("id") ON DELETE RESTRICT,
  "paymentId" text,
  "customerId" text NOT NULL,
  "agentId" text,
  "totalPaidPaise" integer NOT NULL CHECK ("totalPaidPaise" >= 0),
  "serviceFeePaise" integer NOT NULL CHECK ("serviceFeePaise" >= 0),
  "platformFeePaise" integer NOT NULL CHECK ("platformFeePaise" >= 0),
  "currency" text NOT NULL DEFAULT 'INR',
  "paymentMethod" text NOT NULL DEFAULT 'RAZORPAY_ONLINE',
  "status" text NOT NULL DEFAULT 'HELD_IN_ADMIN_WALLET'
    CHECK ("status" IN ('HELD_IN_ADMIN_WALLET', 'SPLIT_COMPLETED', 'REFUNDED')),
  "heldAt" timestamptz NOT NULL DEFAULT now(),
  "splitAt" timestamptz,
  "refundedAt" timestamptz,
  "adminWalletNote" text,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS "EscrowSplitLedger_status_idx" ON public."EscrowSplitLedger"("status");
CREATE INDEX IF NOT EXISTS "EscrowSplitLedger_agentId_idx" ON public."EscrowSplitLedger"("agentId");

REVOKE ALL ON TABLE public."EscrowSplitLedger" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public."EscrowSplitLedger" TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_hold_payment_in_admin_escrow(
  p_booking_id text,
  p_payment_id text,
  p_actor_id text DEFAULT NULL
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_booking record;
  v_payment record;
  v_service_fee integer;
  v_platform_fee integer;
  v_total integer;
  v_ledger record;
BEGIN
  SELECT * INTO v_booking FROM public."Booking" WHERE id = p_booking_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'BOOKING_NOT_FOUND'; END IF;

  SELECT * INTO v_payment FROM public."Payment" WHERE id = p_payment_id AND "bookingId" = p_booking_id;
  IF NOT FOUND OR v_payment.status <> 'PAID' THEN
    RAISE EXCEPTION 'PAYMENT_NOT_VERIFIED';
  END IF;

  SELECT * INTO v_ledger FROM public."EscrowSplitLedger" WHERE "bookingId" = p_booking_id FOR UPDATE;
  IF FOUND THEN
    RETURN to_jsonb(v_ledger);
  END IF;

  v_total := v_booking."totalAmount";
  IF v_booking."serviceAmountPaise" IS NOT NULL AND v_booking."platformFeePaise" IS NOT NULL THEN
    v_service_fee := v_booking."serviceAmountPaise";
    v_platform_fee := v_booking."platformFeePaise";
  ELSE
    -- Derive deterministically from hourlyRate * duration / 60 (15% platform fee on service price only)
    v_service_fee := least(v_total, round(coalesce(v_booking."hourlyRate", round(v_total / 1.15)) * coalesce(v_booking."durationMins", 60) / 60.0)::integer);
    v_platform_fee := greatest(0, v_total - v_service_fee);
  END IF;

  INSERT INTO public."EscrowSplitLedger" (
    id, "bookingId", "paymentId", "customerId", "agentId",
    "totalPaidPaise", "serviceFeePaise", "platformFeePaise",
    currency, "paymentMethod", status, "heldAt", "adminWalletNote", "createdAt", "updatedAt"
  ) VALUES (
    gen_random_uuid()::text, p_booking_id, p_payment_id, v_booking."customerId", v_booking."agentId",
    v_total, v_service_fee, v_platform_fee,
    'INR', 'RAZORPAY_ONLINE', 'HELD_IN_ADMIN_WALLET', now(),
    'Prepaid customer payment held securely in BookAmigo Admin escrow wallet until service completion.',
    now(), now()
  )
  ON CONFLICT ("bookingId") DO NOTHING
  RETURNING * INTO v_ledger;

  IF v_ledger IS NULL THEN
    SELECT * INTO v_ledger FROM public."EscrowSplitLedger" WHERE "bookingId" = p_booking_id;
  END IF;

  UPDATE public."Booking"
  SET "escrowStatus" = 'HELD_IN_ADMIN_WALLET',
      "serviceAmountPaise" = v_service_fee,
      "platformFeePaise" = v_platform_fee,
      "paymentMode" = 'PREPAID_ONLINE',
      "updatedAt" = now()
  WHERE id = p_booking_id;

  RETURN to_jsonb(v_ledger);
END; $$;

CREATE OR REPLACE FUNCTION public.bookamigo_split_completed_booking_escrow(
  p_booking_id text
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_booking record;
  v_ledger record;
  v_service_name text;
  v_customer_name text;
  v_event_key text;
BEGIN
  SELECT * INTO v_booking FROM public."Booking" WHERE id = p_booking_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'BOOKING_NOT_FOUND'; END IF;
  IF v_booking.status <> 'COMPLETED' THEN RAISE EXCEPTION 'BOOKING_NOT_COMPLETED'; END IF;

  SELECT * INTO v_ledger FROM public."EscrowSplitLedger" WHERE "bookingId" = p_booking_id FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('split', false, 'reason', 'NO_ESCROW_RECORD');
  END IF;
  IF v_ledger.status = 'SPLIT_COMPLETED' THEN
    RETURN jsonb_build_object('split', true, 'idempotent', true, 'ledger', to_jsonb(v_ledger));
  END IF;
  IF v_ledger.status <> 'HELD_IN_ADMIN_WALLET' THEN
    RETURN jsonb_build_object('split', false, 'reason', 'ESCROW_NOT_HELD');
  END IF;

  UPDATE public."EscrowSplitLedger"
  SET status = 'SPLIT_COMPLETED',
      "agentId" = coalesce(v_booking."agentId", "agentId"),
      "splitAt" = now(),
      "adminWalletNote" = 'Split completed: 15% platform fee retained in Admin account; full service fee credited to Agent for weekly Saturday payout.',
      "updatedAt" = now()
  WHERE "bookingId" = p_booking_id
  RETURNING * INTO v_ledger;

  UPDATE public."Booking"
  SET "escrowStatus" = 'SPLIT_COMPLETED',
      "updatedAt" = now()
  WHERE id = p_booking_id;

  IF v_booking."agentId" IS NOT NULL THEN
    SELECT name INTO v_service_name FROM public."Service" WHERE id = v_booking."serviceId";
    SELECT split_part(coalesce(name, 'Customer'), ' ', 1) INTO v_customer_name FROM public."User" WHERE id = v_booking."customerId";
    v_event_key := 'escrow_split:' || p_booking_id;

    INSERT INTO public."AgentEarningEntry" (
      id, "agentId", "bookingId", "entryType", "referenceCode",
      "serviceName", "customerDisplayName",
      "grossAmountPaise", "platformFeePaise", "netEarningPaise",
      currency, status, note, "eventKey", "earnedAt", "createdAt", "updatedAt"
    ) VALUES (
      gen_random_uuid()::text, v_booking."agentId", p_booking_id, 'BOOKING_SERVICE_FEE',
      'BA-' || upper(right(p_booking_id, 6)),
      coalesce(v_service_name, 'BookAmigo Service'),
      coalesce(v_customer_name, 'Customer'),
      v_ledger."totalPaidPaise",
      v_ledger."platformFeePaise",
      v_ledger."serviceFeePaise",
      'INR',
      'PENDING_SATURDAY_PAYOUT',
      'Released from Admin escrow wallet after work completion (0% agent commission; 15% customer platform fee retained by Admin).',
      v_event_key,
      now(), now(), now()
    )
    ON CONFLICT ("agentId", "eventKey") DO NOTHING;
  END IF;

  INSERT INTO public."BookingStatusEvent" (id, "bookingId", status, note, "createdAt")
  VALUES (
    gen_random_uuid()::text,
    p_booking_id,
    'COMPLETED',
    'Escrow split completed: ₹' || (v_ledger."platformFeePaise" / 100) || ' platform fee to Admin account, ₹' || (v_ledger."serviceFeePaise" / 100) || ' service fee to Agent payout.',
    now()
  );

  RETURN jsonb_build_object('split', true, 'idempotent', false, 'ledger', to_jsonb(v_ledger));
END; $$;

CREATE OR REPLACE FUNCTION public.bookamigo_refund_held_escrow(
  p_booking_id text
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_ledger record;
BEGIN
  UPDATE public."EscrowSplitLedger"
  SET status = 'REFUNDED',
      "refundedAt" = now(),
      "adminWalletNote" = 'Booking cancelled prior to completion; full refund initiated within 48 hours per Customer Terms §7.2.',
      "updatedAt" = now()
  WHERE "bookingId" = p_booking_id
    AND status = 'HELD_IN_ADMIN_WALLET'
  RETURNING * INTO v_ledger;

  IF NOT FOUND THEN
    RETURN jsonb_build_object('refunded', false);
  END IF;

  UPDATE public."Booking"
  SET "escrowStatus" = 'REFUNDED',
      "updatedAt" = now()
  WHERE id = p_booking_id;

  RETURN jsonb_build_object('refunded', true, 'ledger', to_jsonb(v_ledger));
END; $$;

REVOKE ALL ON FUNCTION public.bookamigo_hold_payment_in_admin_escrow(text, text, text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.bookamigo_split_completed_booking_escrow(text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.bookamigo_refund_held_escrow(text) FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.bookamigo_hold_payment_in_admin_escrow(text, text, text) TO service_role;
GRANT EXECUTE ON FUNCTION public.bookamigo_split_completed_booking_escrow(text) TO service_role;
GRANT EXECUTE ON FUNCTION public.bookamigo_refund_held_escrow(text) TO service_role;
