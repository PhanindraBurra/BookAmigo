-- Rollback for 20270105_agent_doc_verification_gate.sql

ALTER TABLE public."AgentProfile"
  DROP COLUMN IF EXISTS "verificationDocVerifiedBy",
  DROP COLUMN IF EXISTS "verificationDocVerifiedAt",
  DROP COLUMN IF EXISTS "verificationDocVerified";
