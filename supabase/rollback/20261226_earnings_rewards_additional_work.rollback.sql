-- Rollback for 20261226_earnings_rewards_additional_work.sql
DROP TRIGGER IF EXISTS bookamigo_sync_booking_completion_ledger_trg ON public."Booking";
DROP FUNCTION IF EXISTS public.bookamigo_sync_booking_completion_ledger();
DROP FUNCTION IF EXISTS public.bookamigo_decide_additional_work(TEXT, TEXT, TEXT, TEXT);
DROP FUNCTION IF EXISTS public.bookamigo_agent_quote_additional_work(TEXT, TEXT, INTEGER, INTEGER, TEXT, TEXT[]);
DROP FUNCTION IF EXISTS public.bookamigo_create_additional_work(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, INTEGER, INTEGER, TEXT[], TEXT);

DROP INDEX IF EXISTS public."Payment_additionalWorkId_idx";
ALTER TABLE public."Payment" DROP COLUMN IF EXISTS "additionalWorkId";

DROP TABLE IF EXISTS public."AgentRewardEntry";
DROP TABLE IF EXISTS public."RewardProgram";
DROP TABLE IF EXISTS public."AgentEarningEntry";
DROP TABLE IF EXISTS public."AdditionalWorkItem";

ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_payoutVerificationStatus_check",
  DROP COLUMN IF EXISTS "payoutAccountType",
  DROP COLUMN IF EXISTS "payoutAccountMask",
  DROP COLUMN IF EXISTS "payoutVerificationStatus";

ALTER TABLE public."Payout"
  DROP COLUMN IF EXISTS "method",
  DROP COLUMN IF EXISTS "maskedDestination",
  DROP COLUMN IF EXISTS "failureReason",
  DROP COLUMN IF EXISTS "initiatedAt",
  DROP COLUMN IF EXISTS "completedAt";
