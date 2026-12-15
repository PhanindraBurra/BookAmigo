-- BookAmigo Marketplace v8 owner migration.
-- Execute manually in Supabase SQL Editor only after reviewing the preflight.
-- Non-destructive: creates missing additive objects, replaces only the approved
-- function signatures from the local migration sources, and never writes Prisma
-- migration history.
begin;

do $$
declare required text[] := array[
  'public."Booking"','public."User"','public."AgentProfile"',
  'public."CustomerProfile"','public."DeviceToken"','public."Notification"',
  'public."AgentWeeklyHour"','public."AgentBreak"','public."AgentTimeOff"',
  'public."WalletTransaction"','public."Payout"','public."Favorite"',
  'public."BookingRequestIdempotency"'
]; item text;
begin
  foreach item in array required loop
    if to_regclass(item) is null then
      raise exception 'BOOKAMIGO_SCHEMA_PREREQUISITE_MISSING: %', item;
    end if;
  end loop;
end $$;

create table if not exists public."LiveLocation" (
  "id" text primary key,
  "bookingId" text not null unique references public."Booking"("id") on delete cascade,
  "agentId" text not null,
  "latitude" double precision not null,
  "longitude" double precision not null,
  "recordedAt" timestamptz not null,
  "createdAt" timestamptz not null default now(),
  "updatedAt" timestamptz not null default now()
);
create index if not exists "LiveLocation_agentId_recordedAt_idx" on public."LiveLocation" ("agentId", "recordedAt");

create table if not exists public."NotificationPreference" (
  "id" text primary key,
  "userId" text not null unique references public."User"("id") on delete cascade,
  "bookingUpdates" boolean not null default true,
  "chatMessages" boolean not null default true,
  "marketing" boolean not null default false,
  "updatedAt" timestamptz not null default now()
);

create table if not exists public."SupportTicket" (
  "id" text primary key,
  "userId" text not null references public."User"("id") on delete cascade,
  "bookingId" text,
  "subject" text not null,
  "message" text not null,
  "status" text not null default 'OPEN',
  "createdAt" timestamptz not null default now(),
  "updatedAt" timestamptz not null default now()
);
create index if not exists "SupportTicket_userId_createdAt_idx" on public."SupportTicket" ("userId", "createdAt");

create or replace function public.bookamigo_publish_live_location(
  p_agent_user_id text, p_booking_id text, p_latitude double precision,
  p_longitude double precision, p_recorded_at timestamptz
) returns jsonb language plpgsql security definer set search_path = public as $$
declare v_agent text; v_old timestamptz; v_status text;
begin
  if p_recorded_at > now() + interval '60 seconds' or p_recorded_at < now() - interval '10 minutes' then raise exception 'LOCATION_TIMESTAMP_INVALID'; end if;
  if p_latitude not between -90 and 90 or p_longitude not between -180 and 180 then raise exception 'INVALID_COORDINATES'; end if;
  select id into v_agent from public."AgentProfile" where "userId"=p_agent_user_id and status='APPROVED' and "verificationStatus"='APPROVED' for update;
  if not found then raise exception 'AGENT_NOT_APPROVED'; end if;
  select status into v_status from public."Booking" where id=p_booking_id and "agentId"=v_agent for update;
  if v_status is null or v_status not in ('ASSIGNED','IN_PROGRESS') then raise exception 'NOT_ELIGIBLE'; end if;
  select "recordedAt" into v_old from public."LiveLocation" where "bookingId"=p_booking_id for update;
  if v_old is not null and v_old >= p_recorded_at then return jsonb_build_object('accepted',false,'reason','STALE_UPDATE'); end if;
  insert into public."LiveLocation" (id,"bookingId","agentId",latitude,longitude,"recordedAt","createdAt","updatedAt")
  values (gen_random_uuid()::text,p_booking_id,p_agent_user_id,p_latitude,p_longitude,p_recorded_at,now(),now())
  on conflict ("bookingId") do update set "agentId"=excluded."agentId",latitude=excluded.latitude,longitude=excluded.longitude,"recordedAt"=excluded."recordedAt","updatedAt"=now();
  return jsonb_build_object('accepted',true,'recordedAt',p_recorded_at);
end; $$;

create or replace function public.bookamigo_delete_account(p_user_id text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_active integer;
begin
  perform pg_advisory_xact_lock(hashtext('customer:' || p_user_id));
  select count(*) into v_active from public."Booking"
    where ("customerId"=p_user_id or "agentId" in (select id from public."AgentProfile" where "userId"=p_user_id))
      and status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS');
  if v_active > 0 then raise exception 'ACTIVE_BOOKINGS'; end if;
  update public."User" set email=null, phone=null, "firebaseUid"=null, "passwordHash"=null, name='Deleted account', "isDeleted"=true where id=p_user_id;
  delete from public."DeviceToken" where "userId"=p_user_id;
  update public."CustomerProfile" set name=null, phone=null where "userId"=p_user_id;
  update public."AgentProfile" set name='Deleted account', bio=null where "userId"=p_user_id;
  return jsonb_build_object('deleted',true);
end; $$;

create or replace function public.bookamigo_wallet_summary(p_user_id text)
returns jsonb language sql security definer set search_path=public as $$
  select jsonb_build_object('balancePaise', coalesce(sum(case when type='DEBIT' then -amount else amount end),0))
  from public."WalletTransaction" where "userId"=p_user_id;
$$;

create or replace function public.bookamigo_payout_summary(p_agent_id text)
returns jsonb language sql security definer set search_path=public as $$
  select jsonb_build_object('payoutCount', count(*), 'totalAmount', coalesce(sum(amount),0)) from public."Payout" where "agentId"=p_agent_id;
$$;

create or replace function public.bookamigo_emit_chat_notification(p_booking_id text, p_sender_id text)
returns void language plpgsql security definer set search_path=public as $$
declare v_recipient text;
begin
  select case when "customerId"=p_sender_id then (select "userId" from public."AgentProfile" where id=b."agentId") else "customerId" end into v_recipient from public."Booking" b where b.id=p_booking_id;
  if v_recipient is not null and coalesce((select "chatMessages" from public."NotificationPreference" where "userId"=v_recipient),true) then
    insert into public."Notification"(id,"userId",title,body,"isRead","createdAt") values (gen_random_uuid()::text,v_recipient,'New booking message','You have a new booking message.',false,now());
  end if;
end; $$;

revoke all on table public."LiveLocation", public."NotificationPreference", public."SupportTicket" from public, anon, authenticated;
grant select, insert, update, delete on table public."LiveLocation", public."NotificationPreference", public."SupportTicket" to service_role;
revoke all on function public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz), public.bookamigo_delete_account(text), public.bookamigo_wallet_summary(text), public.bookamigo_payout_summary(text), public.bookamigo_emit_chat_notification(text,text) from public, anon, authenticated;
grant execute on function public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz), public.bookamigo_delete_account(text), public.bookamigo_wallet_summary(text), public.bookamigo_payout_summary(text), public.bookamigo_emit_chat_notification(text,text) to service_role;

commit;
