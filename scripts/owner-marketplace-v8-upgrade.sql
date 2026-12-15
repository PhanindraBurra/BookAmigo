-- BookAmigo Marketplace v8 owner migration.
-- Execute manually in Supabase SQL Editor only after reviewing the preflight.
-- Non-destructive: creates missing additive objects, replaces only the approved
-- function signatures from the local migration sources, and never writes Prisma
-- migration history.
begin;

-- Older production databases may predate the schedule-supporting Prisma
-- models. These are the repository's additive definitions.
create table if not exists public."AgentWeeklyHour" (
  "id" text primary key,
  "agentId" text not null references public."AgentProfile"("id") on delete cascade,
  "dayOfWeek" integer not null check ("dayOfWeek" between 0 and 6),
  "startTime" text not null,
  "endTime" text not null,
  "isClosed" boolean not null default false,
  constraint "AgentWeeklyHour_agent_day_key" unique ("agentId", "dayOfWeek")
);
create table if not exists public."AgentTimeOff" (
  "id" text primary key,
  "agentId" text not null references public."AgentProfile"("id") on delete cascade,
  "startAt" timestamptz not null,
  "endAt" timestamptz not null,
  "reason" text
);
create table if not exists public."AgentBreak" (
  "id" text primary key,
  "agentId" text not null references public."AgentProfile"("id") on delete cascade,
  "dayOfWeek" integer not null check ("dayOfWeek" between 0 and 6),
  "startTime" text not null check ("startTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "endTime" text not null check ("endTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "createdAt" timestamptz not null default now(),
  "updatedAt" timestamptz not null default now(),
  constraint "AgentBreak_time_order" check ("endTime" > "startTime")
);
create index if not exists "AgentBreak_agent_day_idx" on public."AgentBreak" ("agentId", "dayOfWeek");
create table if not exists public."BookingRequestIdempotency" (
  "key" text primary key,
  "customerId" text not null,
  "bookingId" text not null,
  "createdAt" timestamptz not null default now()
);
create table if not exists public."Favorite" (
  "id" text primary key default gen_random_uuid()::text,
  "userId" text not null references public."User"("id") on delete cascade,
  "agentId" text not null references public."AgentProfile"("id") on delete cascade,
  "createdAt" timestamptz not null default now(),
  constraint "Favorite_userId_agentId_key" unique ("userId", "agentId")
);
create index if not exists "Favorite_userId_createdAt_idx" on public."Favorite" ("userId", "createdAt");

create or replace function public.bookamigo_toggle_favorite(p_user_id text, p_agent_id text, p_favorite boolean)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_id text;
begin
  if not exists (select 1 from public."AgentProfile" where id=p_agent_id and status='APPROVED' and "verificationStatus"='APPROVED') then raise exception 'AGENT_NOT_APPROVED'; end if;
  if p_favorite then
    insert into public."Favorite" ("userId","agentId") values (p_user_id,p_agent_id) on conflict ("userId","agentId") do nothing returning id into v_id;
    select id into v_id from public."Favorite" where "userId"=p_user_id and "agentId"=p_agent_id;
  else delete from public."Favorite" where "userId"=p_user_id and "agentId"=p_agent_id; end if;
  return jsonb_build_object('favorite',p_favorite,'agentId',p_agent_id);
end; $$;
create or replace function public.bookamigo_submit_review(p_user_id text, p_booking_id text, p_rating integer, p_comment text)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v record; v_review text;
begin
  if p_rating < 1 or p_rating > 5 then raise exception 'INVALID_RATING'; end if;
  select b.* into v from public."Booking" b where b.id=p_booking_id and b."customerId"=p_user_id for update;
  if not found then raise exception 'BOOKING_NOT_OWNED'; end if;
  if v.status <> 'COMPLETED' then raise exception 'BOOKING_NOT_COMPLETED'; end if;
  select id into v_review from public."Review" where "bookingId"=p_booking_id;
  if v_review is null then insert into public."Review" (id,"bookingId","userId","agentId",rating,comment,"createdAt") values (gen_random_uuid()::text,p_booking_id,p_user_id,v."agentId",p_rating,p_comment,now()) returning id into v_review;
  else update public."Review" set rating=p_rating, comment=p_comment where id=v_review; end if;
  return jsonb_build_object('id',v_review,'bookingId',p_booking_id,'rating',p_rating,'comment',p_comment);
end; $$;
revoke all on function public.bookamigo_toggle_favorite(text,text,boolean), public.bookamigo_submit_review(text,text,integer,text) from public, anon, authenticated;
grant execute on function public.bookamigo_toggle_favorite(text,text,boolean), public.bookamigo_submit_review(text,text,integer,text) to service_role;

do $$
declare required text[] := array[
  'public."Booking"','public."User"','public."AgentProfile"',
  'public."CustomerProfile"','public."DeviceToken"','public."Notification"',
  'public."AgentWeeklyHour"','public."AgentBreak"','public."AgentTimeOff"',
  'public."AgentService"',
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

-- Shared professional lock boundary for every Booking and schedule writer.
create or replace function public.bookamigo_schedule_writer_lock()
returns trigger language plpgsql security definer set search_path=public as $$
begin
  perform pg_advisory_xact_lock(hashtext('agent:' || coalesce(new."agentId", old."agentId")));
  return coalesce(new, old);
end; $$;
drop trigger if exists bookamigo_weekly_writer_lock on public."AgentWeeklyHour";
create trigger bookamigo_weekly_writer_lock before insert or update or delete on public."AgentWeeklyHour" for each row execute function public.bookamigo_schedule_writer_lock();
drop trigger if exists bookamigo_break_writer_lock on public."AgentBreak";
create trigger bookamigo_break_writer_lock before insert or update or delete on public."AgentBreak" for each row execute function public.bookamigo_schedule_writer_lock();
drop trigger if exists bookamigo_timeoff_writer_lock on public."AgentTimeOff";
create trigger bookamigo_timeoff_writer_lock before insert or update or delete on public."AgentTimeOff" for each row execute function public.bookamigo_schedule_writer_lock();
revoke all on function public.bookamigo_schedule_writer_lock() from public, anon, authenticated;
grant execute on function public.bookamigo_schedule_writer_lock() to service_role;

create or replace function public.bookamigo_booking_writer_guard()
returns trigger language plpgsql security definer set search_path=public as $$
declare v_agent_status text; v_deleted boolean; v_suspended boolean; v_conflict boolean; v_day integer; v_start text; v_end text; v_closed boolean;
begin
  perform pg_advisory_xact_lock(hashtext('customer:' || new."customerId"));
  if new."agentId" is not null and (tg_op='INSERT' or new."customerId" is distinct from old."customerId" or new."agentId" is distinct from old."agentId" or new."serviceId" is distinct from old."serviceId" or new."scheduledAt" is distinct from old."scheduledAt" or new."durationMins" is distinct from old."durationMins") then
    perform pg_advisory_xact_lock(hashtext('agent:' || new."agentId"));
  end if;
  select "isDeleted", "isSuspended" into v_deleted, v_suspended from public."User" where id=new."customerId" for share;
  if coalesce(v_deleted,false) or coalesce(v_suspended,false) then raise exception 'CUSTOMER_INACTIVE'; end if;
  if tg_op='INSERT' or new."scheduledAt" is distinct from old."scheduledAt" then
    if new."scheduledAt" <= now() then raise exception 'BOOKING_IN_PAST'; end if;
  end if;
  if coalesce(new."durationMins",60) < 30 or coalesce(new."durationMins",60) > 480 then raise exception 'INVALID_DURATION'; end if;
  if new."agentId" is not null then
    select status into v_agent_status from public."AgentProfile" where id=new."agentId" and status='APPROVED' and "verificationStatus"='APPROVED';
    if v_agent_status is null then raise exception 'AGENT_NOT_APPROVED'; end if;
    if not exists (select 1 from public."AgentService" where "agentId"=new."agentId" and "serviceId"=new."serviceId" and "isActive"=true) then raise exception 'SERVICE_NOT_ELIGIBLE'; end if;
    v_day := extract(dow from new."scheduledAt" at time zone 'Asia/Kolkata')::integer;
    select "startTime", "endTime", "isClosed" into v_start, v_end, v_closed from public."AgentWeeklyHour" where "agentId"=new."agentId" and "dayOfWeek"=v_day;
    if v_closed is true or v_start is null or to_char(new."scheduledAt" at time zone 'Asia/Kolkata','HH24:MI') < v_start or to_char((new."scheduledAt" + make_interval(mins=>coalesce(new."durationMins",60))) at time zone 'Asia/Kolkata','HH24:MI') > v_end then raise exception 'OUTSIDE_WORKING_HOURS'; end if;
    if exists (select 1 from public."AgentBreak" br where br."agentId"=new."agentId" and br."dayOfWeek"=v_day and to_char(new."scheduledAt" at time zone 'Asia/Kolkata','HH24:MI') < br."endTime" and to_char((new."scheduledAt" + make_interval(mins=>coalesce(new."durationMins",60))) at time zone 'Asia/Kolkata','HH24:MI') > br."startTime") then raise exception 'BREAK_CONFLICT'; end if;
    if exists (select 1 from public."AgentTimeOff" off where off."agentId"=new."agentId" and off."startAt" < new."scheduledAt" + make_interval(mins=>coalesce(new."durationMins",60)) and off."endAt" > new."scheduledAt") then raise exception 'TIME_OFF_CONFLICT'; end if;
    select exists (select 1 from public."Booking" b where b."agentId"=new."agentId" and b.id<>new.id and b.status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS') and b."scheduledAt" < new."scheduledAt" + make_interval(mins=>coalesce(new."durationMins",60)) and b."scheduledAt" + make_interval(mins=>coalesce(b."durationMins",60)) > new."scheduledAt") into v_conflict;
    if v_conflict then raise exception 'SLOT_UNAVAILABLE'; end if;
  end if;
  return new;
end; $$;
drop trigger if exists bookamigo_booking_writer_guard on public."Booking";
create trigger bookamigo_booking_writer_guard before insert or update of "customerId","agentId","scheduledAt","durationMins","status" on public."Booking" for each row execute function public.bookamigo_booking_writer_guard();
revoke all on function public.bookamigo_booking_writer_guard() from public, anon, authenticated;
grant execute on function public.bookamigo_booking_writer_guard() to service_role;

commit;
