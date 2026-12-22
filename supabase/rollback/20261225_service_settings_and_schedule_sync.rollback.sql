-- Rollback for 20261225_service_settings_and_schedule_sync.sql
DROP FUNCTION IF EXISTS public.bookamigo_save_weekly_schedule(TEXT, JSONB);
DROP INDEX IF EXISTS public."AgentTimeOff_agentId_startAt_endAt_idx";
ALTER TABLE public."AgentTimeOff"
  DROP CONSTRAINT IF EXISTS "AgentTimeOff_kind_check",
  DROP COLUMN IF EXISTS "kind",
  DROP COLUMN IF EXISTS "updatedAt";
