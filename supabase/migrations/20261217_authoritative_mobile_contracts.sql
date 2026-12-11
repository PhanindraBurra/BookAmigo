-- Owner approval required. Additive corrective RPCs for hosted mobile APIs.
CREATE OR REPLACE FUNCTION public.bookamigo_publish_live_location(
  p_agent_user_id text, p_booking_id text, p_latitude double precision,
  p_longitude double precision, p_recorded_at timestamptz
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_agent text; v_old timestamptz; v_status text;
BEGIN
  IF p_recorded_at > now() + interval '60 seconds' OR p_recorded_at < now() - interval '10 minutes' THEN RAISE EXCEPTION 'LOCATION_TIMESTAMP_INVALID'; END IF;
  IF p_latitude NOT BETWEEN -90 AND 90 OR p_longitude NOT BETWEEN -180 AND 180 THEN RAISE EXCEPTION 'INVALID_COORDINATES'; END IF;
  SELECT id INTO v_agent FROM public."AgentProfile" WHERE "userId"=p_agent_user_id AND status='APPROVED' AND "verificationStatus"='APPROVED' FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'AGENT_NOT_APPROVED'; END IF;
  SELECT status INTO v_status FROM public."Booking" WHERE id=p_booking_id AND "agentId"=v_agent FOR UPDATE;
  IF v_status IS NULL OR v_status NOT IN ('ASSIGNED','IN_PROGRESS') THEN RAISE EXCEPTION 'NOT_ELIGIBLE'; END IF;
  SELECT "recordedAt" INTO v_old FROM public."LiveLocation" WHERE "bookingId"=p_booking_id FOR UPDATE;
  IF v_old IS NOT NULL AND v_old >= p_recorded_at THEN RETURN jsonb_build_object('accepted',false,'reason','STALE_UPDATE'); END IF;
  INSERT INTO public."LiveLocation" (id,"bookingId","agentId",latitude,longitude,"recordedAt","createdAt","updatedAt")
  VALUES (gen_random_uuid()::text,p_booking_id,p_agent_user_id,p_latitude,p_longitude,p_recorded_at,now(),now())
  ON CONFLICT ("bookingId") DO UPDATE SET "agentId"=excluded."agentId",latitude=excluded.latitude,longitude=excluded.longitude,"recordedAt"=excluded."recordedAt","updatedAt"=now();
  RETURN jsonb_build_object('accepted',true,'recordedAt',p_recorded_at);
END; $$;
REVOKE ALL ON FUNCTION public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz) TO service_role;

REVOKE ALL ON TABLE public."Favorite", public."BookingRequestIdempotency" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, DELETE ON TABLE public."Favorite" TO service_role;
GRANT SELECT, INSERT ON TABLE public."BookingRequestIdempotency" TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_delete_account(p_user_id text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_active integer;
BEGIN
  PERFORM pg_advisory_xact_lock(hashtext('customer:' || p_user_id));
  SELECT count(*) INTO v_active FROM public."Booking"
    WHERE ("customerId"=p_user_id OR "agentId" IN (SELECT id FROM public."AgentProfile" WHERE "userId"=p_user_id))
      AND status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS');
  IF v_active > 0 THEN RAISE EXCEPTION 'ACTIVE_BOOKINGS'; END IF;
  UPDATE public."User" SET email=NULL, phone=NULL, "firebaseUid"=NULL, "passwordHash"=NULL, name='Deleted account', "isDeleted"=true WHERE id=p_user_id;
  DELETE FROM public."DeviceToken" WHERE "userId"=p_user_id;
  UPDATE public."CustomerProfile" SET name=NULL, phone=NULL WHERE "userId"=p_user_id;
  UPDATE public."AgentProfile" SET name='Deleted account', bio=NULL WHERE "userId"=p_user_id;
  RETURN jsonb_build_object('deleted',true);
END; $$;
REVOKE ALL ON FUNCTION public.bookamigo_delete_account(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_delete_account(text) TO service_role;
