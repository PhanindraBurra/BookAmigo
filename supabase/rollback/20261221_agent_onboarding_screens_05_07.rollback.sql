-- Rollback for 20261221_agent_onboarding_screens_05_07.sql

REVOKE ALL ON FUNCTION public.bookamigo_save_agent_services(TEXT, INTEGER, INTEGER, JSONB) FROM service_role;
DROP FUNCTION IF EXISTS public.bookamigo_save_agent_services(TEXT, INTEGER, INTEGER, JSONB);

DROP TABLE IF EXISTS public."AgentLegalAcceptance";

ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_hourlyRateInr_positive";

ALTER TABLE public."AgentProfile"
  DROP COLUMN IF EXISTS "hourlyRateInr",
  DROP COLUMN IF EXISTS "profilePhotoPath",
  DROP COLUMN IF EXISTS "experienceLabel",
  DROP COLUMN IF EXISTS "languages";
