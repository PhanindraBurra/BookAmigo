-- Rollback helper for Screen 12 & Screen 13 lifecycle migration.
-- Note: PostgreSQL does not support dropping enum labels without recreating the enum type.
-- Restores previous transition guard (ACCEPTED/ASSIGNED -> IN_PROGRESS -> COMPLETED).

CREATE OR REPLACE FUNCTION public.bookamigo_agent_transition(
  p_agent_user_id text,
  p_booking_id text,
  p_next_status text,
  p_note text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v record;
  v_agent text;
  v_allowed boolean := false;
BEGIN
  SELECT id INTO v_agent FROM public."AgentProfile"
  WHERE "userId" = p_agent_user_id AND status = 'APPROVED' AND "verificationStatus" = 'APPROVED';
  IF NOT FOUND THEN RAISE EXCEPTION 'AGENT_NOT_APPROVED'; END IF;

  SELECT b.* INTO v FROM public."Booking" b WHERE b.id = p_booking_id AND b."agentId" = v_agent FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'JOB_NOT_ASSIGNED'; END IF;

  v_allowed := (v.status = 'ACCEPTED' AND p_next_status = 'IN_PROGRESS')
    OR (v.status = 'IN_PROGRESS' AND p_next_status = 'COMPLETED')
    OR (v.status = 'ASSIGNED' AND p_next_status = 'IN_PROGRESS');
  IF NOT v_allowed THEN RAISE EXCEPTION 'INVALID_TRANSITION'; END IF;

  UPDATE public."Booking" SET status = p_next_status::"BookingStatus", "updatedAt" = now() WHERE id = p_booking_id;
  INSERT INTO public."BookingStatusEvent" (id,"bookingId","actorId",status,note,"createdAt")
  VALUES (gen_random_uuid()::text, p_booking_id, p_agent_user_id, p_next_status::"BookingStatus", p_note, now());

  RETURN jsonb_build_object('id', p_booking_id, 'status', p_next_status);
END;
$$;
