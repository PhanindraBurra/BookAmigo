-- Minimal durable dispatch contract for the confirmed production schema.
-- Owner approval and manual Supabase SQL Editor execution required.

begin;

create table if not exists public."DispatchOffer" (
  id text primary key default gen_random_uuid()::text,
  "bookingId" text not null references public."Booking"(id) on delete cascade,
  "agentId" text not null references public."AgentProfile"(id) on delete cascade,
  status text not null default 'OFFERED' check (status in ('OFFERED','ACCEPTED','REJECTED','EXPIRED')),
  "offeredAt" timestamptz not null default now(),
  "expiresAt" timestamptz not null,
  "respondedAt" timestamptz,
  unique ("bookingId", "agentId")
);
create index if not exists "DispatchOffer_expiry_idx" on public."DispatchOffer" (status, "expiresAt");
alter table public."DispatchOffer" enable row level security;
revoke all on table public."DispatchOffer" from public, anon, authenticated;
grant select, insert, update on table public."DispatchOffer" to service_role;

create or replace function public.bookamigo_dispatch_next(p_booking_id text)
returns jsonb language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_booking record; v_agent record; v_offer record;
begin
  perform pg_advisory_xact_lock(hashtext('bookamigo:booking:' || p_booking_id));
  select b.*, a.lat as customer_lat, a.lng as customer_lng into v_booking
  from public."Booking" b left join public."Address" a on a.id=b."addressId"
  where b.id=p_booking_id for update;
  if not found or v_booking.status not in ('AWAITING_AGENT','ASSIGNED') or v_booking."agentId" is not null then return jsonb_build_object('assigned',false,'reason','NOT_ELIGIBLE'); end if;
  select ap.id into v_agent
  from public."AgentProfile" ap
  join public."User" u on u.id=ap."userId" and u."isSuspended"=false and u."isDeleted"=false
  join public."AgentService" axs on axs."agentId"=ap.id and axs."serviceId"=v_booking."serviceId" and axs."isActive"=true
  where ap.status='APPROVED' and ap."verificationStatus"='APPROVED'
    and ap."baseLat" is not null and ap."baseLng" is not null
    and v_booking.customer_lat is not null and v_booking.customer_lng is not null
    and not exists (select 1 from public."DispatchOffer" d where d."bookingId"=p_booking_id and d."agentId"=ap.id)
    and not exists (select 1 from public."Booking" x where x."agentId"=ap.id and x.status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS') and x."scheduledAt" < v_booking."scheduledAt" + make_interval(mins=>coalesce(v_booking."durationMins",60)) and x."scheduledAt" + make_interval(mins=>coalesce(x."durationMins",60)) > v_booking."scheduledAt")
  order by (6371 * 2 * asin(sqrt(power(sin(radians(ap."baseLat"-v_booking.customer_lat)/2),2)+cos(radians(v_booking.customer_lat))*cos(radians(ap."baseLat"))*power(sin(radians(ap."baseLng"-v_booking.customer_lng)/2),2)))) asc
  limit 1;
  if not found then return jsonb_build_object('assigned',false,'reason','CANDIDATES_EXHAUSTED'); end if;
  perform pg_advisory_xact_lock(hashtext('bookamigo:agent:' || v_agent.id));
  insert into public."DispatchOffer" ("bookingId","agentId","expiresAt") values (p_booking_id,v_agent.id,now()+interval '10 minutes') returning * into v_offer;
  update public."Booking" set "agentId"=v_agent.id,status='AWAITING_AGENT',"updatedAt"=now() where id=p_booking_id;
  return jsonb_build_object('assigned',true,'offerId',v_offer.id,'agentId',v_agent.id,'expiresAt',v_offer."expiresAt");
end; $$;

create or replace function public.bookamigo_agent_offer_action(p_agent_user_id text, p_booking_id text, p_accept boolean, p_reason text default null)
returns jsonb language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_agent text; v_offer record; v_booking record;
begin
  select id into v_agent from public."AgentProfile" where "userId"=p_agent_user_id and status='APPROVED' and "verificationStatus"='APPROVED';
  if not found then raise exception 'AGENT_NOT_APPROVED'; end if;
  perform pg_advisory_xact_lock(hashtext('bookamigo:booking:' || p_booking_id));
  select * into v_offer from public."DispatchOffer" where "bookingId"=p_booking_id and "agentId"=v_agent and status='OFFERED' for update;
  if not found or v_offer."expiresAt" <= now() then raise exception 'OFFER_EXPIRED'; end if;
  select * into v_booking from public."Booking" where id=p_booking_id for update;
  if not found or v_booking.status <> 'AWAITING_AGENT' or v_booking."agentId" <> v_agent then raise exception 'JOB_NOT_AVAILABLE'; end if;
  if p_accept then
    update public."DispatchOffer" set status='ACCEPTED',"respondedAt"=now() where id=v_offer.id;
    update public."Booking" set status='ACCEPTED',"updatedAt"=now() where id=p_booking_id;
    return jsonb_build_object('id',p_booking_id,'status','ACCEPTED');
  end if;
  update public."DispatchOffer" set status='REJECTED',"respondedAt"=now() where id=v_offer.id;
  update public."Booking" set "agentId"=null,status='AWAITING_AGENT',"updatedAt"=now() where id=p_booking_id;
  return public.bookamigo_dispatch_next(p_booking_id);
end; $$;

create or replace function public.bookamigo_expire_dispatch_offers()
returns integer language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_offer record; v_count integer := 0;
begin
  for v_offer in select id,"bookingId" from public."DispatchOffer" where status='OFFERED' and "expiresAt" <= now() for update skip locked loop
    update public."DispatchOffer" set status='EXPIRED',"respondedAt"=now() where id=v_offer.id;
    update public."Booking" set "agentId"=null,status='AWAITING_AGENT',"updatedAt"=now() where id=v_offer."bookingId" and status='AWAITING_AGENT';
    perform public.bookamigo_dispatch_next(v_offer."bookingId");
    v_count := v_count + 1;
  end loop;
  return v_count;
end; $$;

revoke all on function public.bookamigo_dispatch_next(text), public.bookamigo_agent_offer_action(text,text,boolean,text), public.bookamigo_expire_dispatch_offers() from public, anon, authenticated;
grant execute on function public.bookamigo_dispatch_next(text), public.bookamigo_agent_offer_action(text,text,boolean,text), public.bookamigo_expire_dispatch_offers() to service_role;

commit;

-- Configure Supabase Scheduled Functions/pg_cron to invoke:
-- select public.bookamigo_expire_dispatch_offers(); every minute.
