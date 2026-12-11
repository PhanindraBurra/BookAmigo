-- Owner approval required. Additive guard covering every Booking writer,
-- including direct Next.js Prisma writes and Edge/RPC writes.
CREATE OR REPLACE FUNCTION public.bookamigo_booking_writer_guard()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_agent_status text; v_user_deleted boolean; v_suspended boolean; v_conflict boolean;
BEGIN
  PERFORM pg_advisory_xact_lock(hashtext('customer:' || NEW."customerId"));
  IF NEW."agentId" IS NOT NULL THEN
    PERFORM pg_advisory_xact_lock(hashtext('agent:' || NEW."agentId"));
  END IF;
  SELECT "isDeleted", "isSuspended" INTO v_user_deleted, v_suspended
    FROM public."User" WHERE id=NEW."customerId" FOR SHARE;
  IF coalesce(v_user_deleted,false) OR coalesce(v_suspended,false) THEN RAISE EXCEPTION 'CUSTOMER_INACTIVE'; END IF;
  IF TG_OP='INSERT' OR NEW."scheduledAt" IS DISTINCT FROM OLD."scheduledAt" THEN
    IF NEW."scheduledAt" <= now() THEN RAISE EXCEPTION 'BOOKING_IN_PAST'; END IF;
  END IF;
  IF coalesce(NEW."durationMins",60) < 30 OR coalesce(NEW."durationMins",60) > 480 THEN RAISE EXCEPTION 'INVALID_DURATION'; END IF;
  IF NEW."agentId" IS NOT NULL THEN
    SELECT status INTO v_agent_status FROM public."AgentProfile" WHERE id=NEW."agentId" AND status='APPROVED' AND "verificationStatus"='APPROVED';
    IF v_agent_status IS NULL THEN RAISE EXCEPTION 'AGENT_NOT_APPROVED'; END IF;
    SELECT EXISTS (
      SELECT 1 FROM public."Booking" b
      WHERE b."agentId"=NEW."agentId" AND b.id<>NEW.id
        AND b.status IN ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS')
        AND b."scheduledAt" < NEW."scheduledAt" + make_interval(mins=>coalesce(NEW."durationMins",60))
        AND b."scheduledAt" + make_interval(mins=>coalesce(b."durationMins",60)) > NEW."scheduledAt"
    ) INTO v_conflict;
    IF v_conflict THEN RAISE EXCEPTION 'SLOT_UNAVAILABLE'; END IF;
  END IF;
  RETURN NEW;
END; $$;
DROP TRIGGER IF EXISTS bookamigo_booking_writer_guard ON public."Booking";
CREATE TRIGGER bookamigo_booking_writer_guard BEFORE INSERT OR UPDATE OF "customerId","agentId","scheduledAt","durationMins","status" ON public."Booking"
FOR EACH ROW EXECUTE FUNCTION public.bookamigo_booking_writer_guard();
REVOKE ALL ON FUNCTION public.bookamigo_booking_writer_guard() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_booking_writer_guard() TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_wallet_summary(p_user_id text)
RETURNS jsonb LANGUAGE sql SECURITY DEFINER SET search_path=public AS $$
  SELECT jsonb_build_object('balancePaise', coalesce(sum(CASE WHEN type='DEBIT' THEN -amount ELSE amount END),0))
  FROM public."WalletTransaction" WHERE "userId"=p_user_id;
$$;
REVOKE ALL ON FUNCTION public.bookamigo_wallet_summary(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_wallet_summary(text) TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_payout_summary(p_agent_id text)
RETURNS jsonb LANGUAGE sql SECURITY DEFINER SET search_path=public AS $$
  SELECT jsonb_build_object('payoutCount', count(*), 'totalAmount', coalesce(sum(amount),0))
  FROM public."Payout" WHERE "agentId"=p_agent_id;
$$;
REVOKE ALL ON FUNCTION public.bookamigo_payout_summary(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_payout_summary(text) TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_emit_chat_notification(p_booking_id text, p_sender_id text)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path=public AS $$
DECLARE v_recipient text;
BEGIN
  SELECT CASE WHEN "customerId"=p_sender_id THEN (SELECT "userId" FROM public."AgentProfile" WHERE id=b."agentId") ELSE "customerId" END INTO v_recipient
  FROM public."Booking" b WHERE b.id=p_booking_id;
  IF v_recipient IS NOT NULL AND coalesce((SELECT "chatMessages" FROM public."NotificationPreference" WHERE "userId"=v_recipient),true) THEN
    INSERT INTO public."Notification"(id,"userId",title,body,"isRead","createdAt") VALUES (gen_random_uuid()::text,v_recipient,'New booking message','You have a new booking message.',false,now());
  END IF;
END; $$;
REVOKE ALL ON FUNCTION public.bookamigo_emit_chat_notification(text,text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_emit_chat_notification(text,text) TO service_role;
