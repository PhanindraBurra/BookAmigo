-- BookAmigo additive schema repair. Owner approval required.
-- Excludes 20261220_refresh_sessions.sql and does not invent Prisma history.
BEGIN;

-- Fail closed if a target object already exists with an incompatible shape.
-- CREATE TABLE IF NOT EXISTS alone would otherwise hide a production drift.
DO $$
DECLARE
  target_table text;
  required_column text;
  required_columns jsonb := jsonb_build_object(
    'AgentBreak', jsonb_build_array('id','agentId','dayOfWeek','startTime','endTime','createdAt','updatedAt'),
    'LiveLocation', jsonb_build_array('id','bookingId','agentId','latitude','longitude','recordedAt','createdAt','updatedAt'),
    'NotificationPreference', jsonb_build_array('id','userId','bookingUpdates','chatMessages','marketing','updatedAt'),
    'SupportTicket', jsonb_build_array('id','userId','bookingId','subject','message','status','createdAt','updatedAt'),
    'Favorite', jsonb_build_array('id','userId','agentId','createdAt'),
    'BookingRequestIdempotency', jsonb_build_array('key','customerId','bookingId','createdAt')
  );
BEGIN
  IF to_regclass('public."AgentProfile"') IS NULL THEN
    RAISE EXCEPTION 'BOOKAMIGO_SCHEMA_PREREQUISITE_MISSING: public."AgentProfile"';
  END IF;
  IF to_regclass('public."Booking"') IS NULL THEN
    RAISE EXCEPTION 'BOOKAMIGO_SCHEMA_PREREQUISITE_MISSING: public."Booking"';
  END IF;
  FOR target_table IN SELECT jsonb_object_keys(required_columns) LOOP
    IF to_regclass(format('public.%I', target_table)) IS NOT NULL THEN
      FOR required_column IN
        SELECT jsonb_array_elements_text(required_columns -> target_table)
      LOOP
        IF NOT EXISTS (
          SELECT 1
          FROM information_schema.columns
          WHERE table_schema = 'public'
            AND table_name = target_table
            AND column_name = required_column
        ) THEN
          RAISE EXCEPTION 'BOOKAMIGO_SCHEMA_CONFLICT: public.% is missing column %', target_table, required_column;
        END IF;
      END LOOP;
    END IF;
  END LOOP;
END $$;

ALTER TABLE public."User"
  ADD COLUMN IF NOT EXISTS "isDeleted" boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN public."User"."isDeleted" IS 'Tombstone used to reject future authentication while retaining financial records.';

CREATE TABLE IF NOT EXISTS public."AgentBreak" (
  "id" text PRIMARY KEY,
  "agentId" text NOT NULL REFERENCES public."AgentProfile"("id") ON DELETE CASCADE,
  "dayOfWeek" integer NOT NULL CHECK ("dayOfWeek" BETWEEN 0 AND 6),
  "startTime" text NOT NULL CHECK ("startTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "endTime" text NOT NULL CHECK ("endTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT "AgentBreak_time_order" CHECK ("endTime" > "startTime")
);
CREATE INDEX IF NOT EXISTS "AgentBreak_agent_day_idx" ON public."AgentBreak" ("agentId", "dayOfWeek");

CREATE TABLE IF NOT EXISTS public."LiveLocation" (
  "id" text PRIMARY KEY,
  "bookingId" text NOT NULL UNIQUE REFERENCES public."Booking"("id") ON DELETE CASCADE,
  "agentId" text NOT NULL,
  "latitude" double precision NOT NULL,
  "longitude" double precision NOT NULL,
  "recordedAt" timestamptz NOT NULL,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS "LiveLocation_agentId_recordedAt_idx" ON public."LiveLocation" ("agentId", "recordedAt");

CREATE TABLE IF NOT EXISTS public."NotificationPreference" (
  "id" text PRIMARY KEY,
  "userId" text NOT NULL UNIQUE REFERENCES public."User"("id") ON DELETE CASCADE,
  "bookingUpdates" boolean NOT NULL DEFAULT true,
  "chatMessages" boolean NOT NULL DEFAULT true,
  "marketing" boolean NOT NULL DEFAULT false,
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public."SupportTicket" (
  "id" text PRIMARY KEY,
  "userId" text NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "bookingId" text,
  "subject" text NOT NULL,
  "message" text NOT NULL,
  "status" text NOT NULL DEFAULT 'OPEN',
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS "SupportTicket_userId_createdAt_idx" ON public."SupportTicket" ("userId", "createdAt");

CREATE TABLE IF NOT EXISTS public."Favorite" (
  "id" text PRIMARY KEY DEFAULT gen_random_uuid()::text,
  "userId" text NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "agentId" text NOT NULL REFERENCES public."AgentProfile"("id") ON DELETE CASCADE,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  UNIQUE ("userId", "agentId")
);

CREATE TABLE IF NOT EXISTS public."BookingRequestIdempotency" (
  "key" text NOT NULL,
  "customerId" text NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "bookingId" text NOT NULL UNIQUE REFERENCES public."Booking"("id") ON DELETE CASCADE,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY ("key", "customerId")
);

REVOKE ALL ON TABLE public."AgentBreak", public."LiveLocation", public."NotificationPreference", public."SupportTicket", public."Favorite", public."BookingRequestIdempotency" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public."AgentBreak", public."LiveLocation", public."NotificationPreference", public."SupportTicket", public."Favorite", public."BookingRequestIdempotency" TO service_role;
ALTER TABLE public."AgentBreak" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."LiveLocation" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."NotificationPreference" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."SupportTicket" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."Favorite" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."BookingRequestIdempotency" ENABLE ROW LEVEL SECURITY;

COMMIT;

-- Post-execution verification; run separately after the transaction commits.
SELECT object_name, object_type, present FROM (
  SELECT 'User.isDeleted' AS object_name, 'column' AS object_type,
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name='User' AND column_name='isDeleted') AS present
  UNION ALL
  SELECT n, 'table', to_regclass('public."' || n || '"') IS NOT NULL
  FROM unnest(ARRAY['AgentBreak','BookingRequestIdempotency','Favorite','LiveLocation','NotificationPreference','SupportTicket']) AS t(n)
) v ORDER BY object_type, object_name;
