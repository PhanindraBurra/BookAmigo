CREATE TABLE IF NOT EXISTS "NotificationPreference" (
  "id" text PRIMARY KEY,
  "userId" text NOT NULL UNIQUE REFERENCES "User"("id") ON DELETE CASCADE,
  "bookingUpdates" boolean NOT NULL DEFAULT true,
  "chatMessages" boolean NOT NULL DEFAULT true,
  "marketing" boolean NOT NULL DEFAULT false,
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);
REVOKE ALL ON TABLE "NotificationPreference" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE "NotificationPreference" TO service_role;
