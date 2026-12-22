-- Rollback for 20261227_support_notifications_profile_settings.sql
ALTER TABLE public."AgentProfile"
  DROP CONSTRAINT IF EXISTS "AgentProfile_preferredLanguage_check",
  DROP COLUMN IF EXISTS "preferredLanguage",
  DROP COLUMN IF EXISTS "verificationReason";

ALTER TABLE public."NotificationPreference"
  DROP CONSTRAINT IF EXISTS "NotificationPreference_preferredLanguage_check",
  DROP COLUMN IF EXISTS "rewardUpdates",
  DROP COLUMN IF EXISTS "preferredLanguage";

DROP INDEX IF EXISTS public."Notification_user_eventKey_key";
DROP INDEX IF EXISTS public."Notification_user_category_created_idx";
ALTER TABLE public."Notification"
  DROP COLUMN IF EXISTS "category",
  DROP COLUMN IF EXISTS "deepLinkScreen",
  DROP COLUMN IF EXISTS "bookingId",
  DROP COLUMN IF EXISTS "referenceCode",
  DROP COLUMN IF EXISTS "eventKey";

DROP INDEX IF EXISTS public."SupportTicket_user_idempotencyKey_key";
DROP INDEX IF EXISTS public."SupportTicket_caseReference_key";
ALTER TABLE public."SupportTicket"
  DROP CONSTRAINT IF EXISTS "SupportTicket_whatsappEscalationStatus_check",
  DROP COLUMN IF EXISTS "caseReference",
  DROP COLUMN IF EXISTS "userRole",
  DROP COLUMN IF EXISTS "category",
  DROP COLUMN IF EXISTS "paymentReference",
  DROP COLUMN IF EXISTS "transactionReference",
  DROP COLUMN IF EXISTS "evidencePaths",
  DROP COLUMN IF EXISTS "adminNote",
  DROP COLUMN IF EXISTS "whatsappEscalationStatus",
  DROP COLUMN IF EXISTS "whatsappMessageId",
  DROP COLUMN IF EXISTS "whatsappError",
  DROP COLUMN IF EXISTS "whatsappAttemptedAt",
  DROP COLUMN IF EXISTS "idempotencyKey";
