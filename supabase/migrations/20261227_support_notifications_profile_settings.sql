-- Screens 21, 22 & 23: Payment Support Assistant, Notifications Centre, Agent Profile & Settings
-- Additive, idempotent migration preserving all existing Customer, Agent, and Admin records.

-- 1. Screen 21: Structured Payment Support Cases & WhatsApp Escalation Audit
ALTER TABLE public."SupportTicket"
  ADD COLUMN IF NOT EXISTS "caseReference" TEXT,
  ADD COLUMN IF NOT EXISTS "userRole" TEXT NOT NULL DEFAULT 'CUSTOMER',
  ADD COLUMN IF NOT EXISTS "category" TEXT NOT NULL DEFAULT 'OTHER_PAYMENT_ISSUE',
  ADD COLUMN IF NOT EXISTS "paymentReference" TEXT,
  ADD COLUMN IF NOT EXISTS "transactionReference" TEXT,
  ADD COLUMN IF NOT EXISTS "evidencePaths" TEXT[] NOT NULL DEFAULT '{}'::TEXT[],
  ADD COLUMN IF NOT EXISTS "adminNote" TEXT,
  ADD COLUMN IF NOT EXISTS "whatsappEscalationStatus" TEXT NOT NULL DEFAULT 'NOT_CONFIGURED',
  ADD COLUMN IF NOT EXISTS "whatsappMessageId" TEXT,
  ADD COLUMN IF NOT EXISTS "whatsappError" TEXT,
  ADD COLUMN IF NOT EXISTS "whatsappAttemptedAt" TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS "idempotencyKey" TEXT;

UPDATE public."SupportTicket"
SET "caseReference" = 'SUP-' || UPPER(RIGHT("id", 6))
WHERE "caseReference" IS NULL;

ALTER TABLE public."SupportTicket"
  DROP CONSTRAINT IF EXISTS "SupportTicket_whatsappEscalationStatus_check";

ALTER TABLE public."SupportTicket"
  ADD CONSTRAINT "SupportTicket_whatsappEscalationStatus_check"
  CHECK ("whatsappEscalationStatus" IN ('NOT_CONFIGURED', 'SENT', 'FAILED', 'SKIPPED'));

CREATE UNIQUE INDEX IF NOT EXISTS "SupportTicket_caseReference_key"
  ON public."SupportTicket" ("caseReference")
  WHERE "caseReference" IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "SupportTicket_user_idempotencyKey_key"
  ON public."SupportTicket" ("userId", "idempotencyKey")
  WHERE "idempotencyKey" IS NOT NULL;

-- 2. Screen 22: Structured Notifications, Category Filters, Deep Links & Deduplication
ALTER TABLE public."Notification"
  ADD COLUMN IF NOT EXISTS "category" TEXT NOT NULL DEFAULT 'BOOKING',
  ADD COLUMN IF NOT EXISTS "deepLinkScreen" TEXT,
  ADD COLUMN IF NOT EXISTS "bookingId" TEXT,
  ADD COLUMN IF NOT EXISTS "referenceCode" TEXT,
  ADD COLUMN IF NOT EXISTS "eventKey" TEXT;

CREATE INDEX IF NOT EXISTS "Notification_user_category_created_idx"
  ON public."Notification" ("userId", "category", "createdAt" DESC);

CREATE UNIQUE INDEX IF NOT EXISTS "Notification_user_eventKey_key"
  ON public."Notification" ("userId", "eventKey")
  WHERE "eventKey" IS NOT NULL;

-- 3. Screen 23: Notification Preferences + English/Telugu Preference + Verification Reason
ALTER TABLE public."NotificationPreference"
  ADD COLUMN IF NOT EXISTS "rewardUpdates" BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN IF NOT EXISTS "preferredLanguage" TEXT NOT NULL DEFAULT 'en';

ALTER TABLE public."NotificationPreference"
  DROP CONSTRAINT IF EXISTS "NotificationPreference_preferredLanguage_check";

ALTER TABLE public."NotificationPreference"
  ADD CONSTRAINT "NotificationPreference_preferredLanguage_check"
  CHECK ("preferredLanguage" IN ('en', 'te'));

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "preferredLanguage" TEXT NOT NULL DEFAULT 'en',
  ADD COLUMN IF NOT EXISTS "verificationReason" TEXT;

ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_preferredLanguage_check";

ALTER TABLE public."AgentProfile"
  ADD CONSTRAINT "AgentProfile_preferredLanguage_check"
  CHECK ("preferredLanguage" IN ('en', 'te'));
