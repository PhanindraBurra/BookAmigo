-- Rollback for 20261231_prepaid_escrow_split_and_agent_payout.sql
DROP FUNCTION IF EXISTS public.bookamigo_refund_held_escrow(text);
DROP FUNCTION IF EXISTS public.bookamigo_split_completed_booking_escrow(text);
DROP FUNCTION IF EXISTS public.bookamigo_hold_payment_in_admin_escrow(text, text, text);
DROP TABLE IF EXISTS public."EscrowSplitLedger";
ALTER TABLE public."Booking"
  DROP COLUMN IF EXISTS "paymentMode",
  DROP COLUMN IF EXISTS "escrowStatus",
  DROP COLUMN IF EXISTS "platformFeePaise",
  DROP COLUMN IF EXISTS "serviceAmountPaise";
