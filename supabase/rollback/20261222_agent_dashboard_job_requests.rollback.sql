-- Rollback for 20261222_agent_dashboard_job_requests.sql
DROP FUNCTION IF EXISTS public.bookamigo_agent_offer_action(text, text, boolean, text);
DROP FUNCTION IF EXISTS public.bookamigo_dispatch_next(text);
DROP FUNCTION IF EXISTS public.bookamigo_dispatch_booking_offers(text);
DROP TABLE IF EXISTS public."BookingOffer";
ALTER TABLE public."AgentProfile"
  DROP COLUMN IF EXISTS "availabilityUpdatedAt",
  DROP COLUMN IF EXISTS "isOnline";
