-- Forward-only migration: Realtime private-channel RLS for booking:<id>

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM information_schema.tables
    WHERE table_schema = 'realtime' AND table_name = 'messages'
  ) THEN
    ALTER TABLE realtime.messages ENABLE ROW LEVEL SECURITY;

    DROP POLICY IF EXISTS "realtime_booking_participants_select" ON realtime.messages;
    CREATE POLICY "realtime_booking_participants_select" ON realtime.messages
      FOR SELECT
      TO authenticated
      USING (
        topic LIKE 'booking:%'
        AND EXISTS (
          SELECT 1
          FROM public."Booking" b
          LEFT JOIN public."AgentProfile" ap ON ap.id = b."agentId"
          WHERE b.id = split_part(topic, ':', 2)
            AND (
              b."customerId" = auth.uid()::text
              OR ap."userId" = auth.uid()::text
            )
        )
      );
  END IF;
END $$;
