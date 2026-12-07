-- Forward-only migration: Distributed OTP rate limiting table with RLS

CREATE TABLE IF NOT EXISTS "OtpRateLimit" (
    "key" TEXT NOT NULL,
    "count" INTEGER NOT NULL DEFAULT 1,
    "windowStart" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "OtpRateLimit_pkey" PRIMARY KEY ("key")
);

ALTER TABLE "OtpRateLimit" ENABLE ROW LEVEL SECURITY;
