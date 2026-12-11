CREATE TABLE IF NOT EXISTS "LiveLocation" (
  "id" text PRIMARY KEY,
  "bookingId" text NOT NULL UNIQUE REFERENCES "Booking"("id") ON DELETE CASCADE,
  "agentId" text NOT NULL,
  "latitude" double precision NOT NULL,
  "longitude" double precision NOT NULL,
  "recordedAt" timestamptz NOT NULL,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS "LiveLocation_agentId_recordedAt_idx"
  ON "LiveLocation" ("agentId", "recordedAt");

REVOKE ALL ON TABLE "LiveLocation" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE "LiveLocation" TO service_role;
