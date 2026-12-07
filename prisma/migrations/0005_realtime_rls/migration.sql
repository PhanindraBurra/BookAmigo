-- Forward-only migration: Realtime private-channel RLS for booking:<id>
-- Uses realtime.topic() and JWT string claims (compatible with BookAmigo CUID User.id)

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM information_schema.tables
    WHERE table_schema = 'realtime' AND table_name = 'messages'
  ) THEN
    DROP POLICY IF EXISTS "realtime_booking_participants_select" ON realtime.messages;
    CREATE POLICY "realtime_booking_participants_select" ON realtime.messages
      FOR SELECT
      TO authenticated
      USING (
        realtime.topic() LIKE 'booking:%'
        AND EXISTS (
          SELECT 1
          FROM public."Booking" b
          LEFT JOIN public."AgentProfile" ap ON ap.id = b."agentId"
          WHERE b.id = split_part(realtime.topic(), ':', 2)
            AND (
              b."customerId" = COALESCE(
                NULLIF(auth.jwt() ->> 'userId', ''),
                NULLIF(auth.jwt() ->> 'sub', '')
              )
              OR ap."userId" = COALESCE(
                NULLIF(auth.jwt() ->> 'userId', ''),
                NULLIF(auth.jwt() ->> 'sub', '')
              )
            )
        )
      );
  END IF;
END $$;
