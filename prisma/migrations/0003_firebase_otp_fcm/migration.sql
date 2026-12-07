-- Forward-only migration: Firebase Phone Auth UID + FCM DeviceToken with RLS

ALTER TABLE "User" ADD COLUMN IF NOT EXISTS "firebaseUid" TEXT;

CREATE UNIQUE INDEX IF NOT EXISTS "User_firebaseUid_key" ON "User"("firebaseUid");

CREATE TABLE IF NOT EXISTS "DeviceToken" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "token" TEXT NOT NULL,
    "platform" TEXT NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "DeviceToken_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX IF NOT EXISTS "DeviceToken_token_key" ON "DeviceToken"("token");
CREATE INDEX IF NOT EXISTS "DeviceToken_userId_idx" ON "DeviceToken"("userId");

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'DeviceToken_userId_fkey'
  ) THEN
    ALTER TABLE "DeviceToken"
      ADD CONSTRAINT "DeviceToken_userId_fkey"
      FOREIGN KEY ("userId") REFERENCES "User"("id")
      ON DELETE CASCADE ON UPDATE CASCADE;
  END IF;
END $$;

-- Row-Level Security (RLS) for DeviceToken
ALTER TABLE "DeviceToken" ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "DeviceToken_owner_select" ON "DeviceToken";
CREATE POLICY "DeviceToken_owner_select" ON "DeviceToken"
  FOR SELECT USING ("userId" = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS "DeviceToken_owner_insert" ON "DeviceToken";
CREATE POLICY "DeviceToken_owner_insert" ON "DeviceToken"
  FOR INSERT WITH CHECK ("userId" = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS "DeviceToken_owner_delete" ON "DeviceToken";
CREATE POLICY "DeviceToken_owner_delete" ON "DeviceToken"
  FOR DELETE USING ("userId" = current_setting('app.current_user_id', true));
