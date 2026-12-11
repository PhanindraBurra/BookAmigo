-- Owner approval required. Ordered after 20261211_marketplace_booking_rpc.sql.
create or replace function public.bookamigo_cancel_booking(p_actor_id text, p_booking_id text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v record;
begin
  perform pg_advisory_xact_lock(hashtext(p_actor_id || ':' || p_booking_id));
  select b.* into v from "Booking" b where b.id = p_booking_id and b."customerId" = p_actor_id for update;
  if not found then raise exception 'BOOKING_NOT_OWNED'; end if;
  if v.status not in ('PENDING','PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED') then raise exception 'INVALID_TRANSITION'; end if;
  update "Booking" set status = 'CANCELLED', "updatedAt" = now() where id = p_booking_id;
  insert into "BookingStatusEvent" (id,"bookingId","actorId",status,note,"createdAt") values (gen_random_uuid()::text,p_booking_id,p_actor_id,'CANCELLED','Cancelled by customer',now());
  return jsonb_build_object('id',p_booking_id,'status','CANCELLED');
end; $$;
revoke all on function public.bookamigo_cancel_booking(text,text) from public;
grant execute on function public.bookamigo_cancel_booking(text,text) to service_role;

create or replace function public.bookamigo_reschedule_booking(p_actor_id text, p_booking_id text, p_scheduled_at timestamptz)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v record; v_duration integer;
begin
  if p_scheduled_at <= now() then raise exception 'BOOKING_IN_PAST'; end if;
  perform pg_advisory_xact_lock(hashtext(p_actor_id || ':' || p_booking_id));
  select b.* into v from "Booking" b where b.id = p_booking_id and b."customerId" = p_actor_id for update;
  if not found then raise exception 'BOOKING_NOT_OWNED'; end if;
  if v.status not in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED') then raise exception 'INVALID_TRANSITION'; end if;
  v_duration := coalesce(v."durationMins",60);
  if v."agentId" is not null and exists (select 1 from "Booking" b where b."agentId" = v."agentId" and b.id <> v.id and b.status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS') and b."scheduledAt" < p_scheduled_at + make_interval(mins => v_duration) and b."scheduledAt" + make_interval(mins => coalesce(b."durationMins",60)) > p_scheduled_at) then raise exception 'SLOT_UNAVAILABLE'; end if;
  update "Booking" set "scheduledAt" = p_scheduled_at, "updatedAt" = now() where id = p_booking_id;
  insert into "BookingStatusEvent" (id,"bookingId","actorId",status,note,"createdAt") values (gen_random_uuid()::text,p_booking_id,p_actor_id,v.status,'Rescheduled by customer',now());
  return jsonb_build_object('id',p_booking_id,'scheduledAt',p_scheduled_at);
end; $$;
revoke all on function public.bookamigo_reschedule_booking(text,text,timestamptz) from public;
grant execute on function public.bookamigo_reschedule_booking(text,text,timestamptz) to service_role;

create or replace function public.bookamigo_agent_transition(p_agent_user_id text, p_booking_id text, p_next_status text, p_note text default null)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v record; v_agent text; v_allowed boolean := false;
begin
  select id into v_agent from "AgentProfile" where "userId" = p_agent_user_id and status = 'APPROVED' and "verificationStatus" = 'APPROVED';
  if not found then raise exception 'AGENT_NOT_APPROVED'; end if;
  select b.* into v from "Booking" b where b.id = p_booking_id and b."agentId" = v_agent for update;
  if not found then raise exception 'JOB_NOT_ASSIGNED'; end if;
  v_allowed := (v.status = 'ACCEPTED' and p_next_status = 'IN_PROGRESS') or (v.status = 'IN_PROGRESS' and p_next_status = 'COMPLETED') or (v.status = 'ASSIGNED' and p_next_status = 'IN_PROGRESS');
  if not v_allowed then raise exception 'INVALID_TRANSITION'; end if;
  update "Booking" set status = p_next_status::"BookingStatus", "updatedAt" = now() where id = p_booking_id;
  insert into "BookingStatusEvent" (id,"bookingId","actorId",status,note,"createdAt") values (gen_random_uuid()::text,p_booking_id,p_agent_user_id,p_next_status::"BookingStatus",p_note,now());
  return jsonb_build_object('id',p_booking_id,'status',p_next_status);
end; $$;
revoke all on function public.bookamigo_agent_transition(text,text,text,text) from public;
grant execute on function public.bookamigo_agent_transition(text,text,text,text) to service_role;
