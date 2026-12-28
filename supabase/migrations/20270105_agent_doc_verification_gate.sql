-- Owner approval required before applying to production.
-- Additive migration: Track explicit Admin/Super Admin verification of Agent ID documents
-- before granting approval into the Agent Dashboard.

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "verificationDocVerified" boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS "verificationDocVerifiedAt" timestamptz,
  ADD COLUMN IF NOT EXISTS "verificationDocVerifiedBy" text;
