-- Rollback for 20270102_extra_work_reports_and_agent_deductions.sql
DROP FUNCTION IF EXISTS public.bookamigo_report_extra_work(text, text, text, integer);
DROP TABLE IF EXISTS public."ExtraWorkReport";
ALTER TABLE public."AgentProfile"
  DROP COLUMN IF EXISTS "verificationDocPath";
