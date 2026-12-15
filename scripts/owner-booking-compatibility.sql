-- BookAmigo minimum booking contract for the existing production schema.
-- Owner approval and manual execution required. No destructive statements.
-- This contract creates a PENDING_PAYMENT booking only. Assignment must happen
-- after payment confirmation through the existing dispatch workflow.

begin;

alter table public."Booking" add column if not exists "idempotencyKey" text;
create unique index if not exists "Booking_customerId_idempotencyKey_key"
  on public."Booking" ("customerId", "idempotencyKey") where "idempotencyKey" is not null;

create table if not exists public."AgentBreak" (
  id text primary key default gen_random_uuid()::text,
  "agentId" text not null references public."AgentProfile"(id) on delete cascade,
  "dayOfWeek" integer not null check ("dayOfWeek" between 0 and 6),
  "startTime" time not null,
  "endTime" time not null,
  "createdAt" timestamptz not null default now(),
  "updatedAt" timestamptz not null default now(),
  check ("endTime" > "startTime")
);
create index if not exists "AgentBreak_agentId_dayOfWeek_idx" on public."AgentBreak" ("agentId", "dayOfWeek");
alter table public."AgentBreak" enable row level security;
revoke all on table public."AgentBreak" from public, anon, authenticated;
grant select, insert, update, delete on table public."AgentBreak" to service_role;

create table if not exists public."BookingRequestIdempotency" (
  "key" text primary key,
  "customerId" text not null,
  "bookingId" text not null,
  "payloadHash" text not null,
  "createdAt" timestamptz not null default now(),
  constraint "BookingRequestIdempotency_bookingId_fkey"
    foreign key ("bookingId") references public."Booking"(id) on delete cascade,
  constraint "BookingRequestIdempotency_customer_key_unique"
    unique ("customerId", "key")
);
alter table public."BookingRequestIdempotency" add column if not exists "payloadHash" text;
update public."BookingRequestIdempotency" set "payloadHash" = md5(concat_ws('|', "key", "customerId", "bookingId")) where "payloadHash" is null;
alter table public."BookingRequestIdempotency" alter column "payloadHash" set not null;

alter table public."BookingRequestIdempotency" enable row level security;
revoke all on table public."BookingRequestIdempotency" from public, anon, authenticated;
grant select, insert on table public."BookingRequestIdempotency" to service_role;

create or replace function public.bookamigo_create_booking(
  p_customer_id text, p_service_id text, p_agent_id text, p_address_id text,
  p_scheduled_at timestamptz, p_duration_mins integer, p_notes text,
  p_idempotency_key text
) returns jsonb
language plpgsql security definer set search_path = public, pg_catalog as $$
declare
  v_service record;
  v_booking record;
  v_existing record;
  v_total integer;
  v_rate integer;
  v_hash text := md5(concat_ws('|', p_service_id, coalesce(p_agent_id, '<auto>'), p_address_id, to_char(p_scheduled_at at time zone 'Asia/Kolkata', 'YYYY-MM-DD"T"HH24:MI:SSOF'), p_duration_mins::text, coalesce(p_notes, '')));
  v_day integer;
  v_start time;
  v_end time;
begin
  if p_scheduled_at <= now() and not exists (select 1 from public."BookingRequestIdempotency" where "customerId" = p_customer_id and "key" = p_idempotency_key) then raise exception 'BOOKING_IN_PAST'; end if;
  if p_duration_mins < 30 or p_duration_mins > 480 then raise exception 'INVALID_DURATION'; end if;
  if p_idempotency_key is null or length(trim(p_idempotency_key)) < 16 then raise exception 'INVALID_IDEMPOTENCY_KEY'; end if;

  -- Customer lock serializes same-customer retries; agent locks serialize every
  -- writer that supplies the same professional.
  perform pg_advisory_xact_lock(hashtext('bookamigo:customer:' || p_customer_id));
  if p_agent_id is not null then
    perform pg_advisory_xact_lock(hashtext('bookamigo:agent:' || p_agent_id));
  end if;

  select b.*, i."payloadHash" into v_existing
  from public."BookingRequestIdempotency" i
  join public."Booking" b on b.id = i."bookingId"
  where i."customerId" = p_customer_id and i."key" = p_idempotency_key
  for update;
  if found then
    if v_existing."payloadHash" is distinct from v_hash then raise exception 'IDEMPOTENCY_PAYLOAD_CONFLICT'; end if;
    -- Return only the booking row; never expose the internal fingerprint.
    return to_jsonb(v_existing) - 'payloadHash';
  end if;

  select s.* into v_service from public."Service" s
  join public."ServiceCategory" c on c.id = s."categoryId" and c."isActive" = true
  where s.id = p_service_id and s."isActive" = true for share;
  if not found then raise exception 'SERVICE_NOT_FOUND'; end if;
  if not exists (select 1 from public."Address" a where a.id = p_address_id and a."userId" = p_customer_id) then raise exception 'ADDRESS_NOT_OWNED'; end if;
  if p_agent_id is not null and not exists (
    select 1 from public."AgentProfile" a join public."User" u on u.id = a."userId"
    where a.id = p_agent_id and a.status = 'APPROVED' and a."verificationStatus" = 'APPROVED' and u."isSuspended" = false
  ) then raise exception 'AGENT_NOT_APPROVED'; end if;
  if p_agent_id is not null and not exists (select 1 from public."AgentService" x where x."agentId" = p_agent_id and x."serviceId" = p_service_id and x."isActive" = true) then raise exception 'SERVICE_NOT_ELIGIBLE'; end if;
  if p_agent_id is not null then
    v_day := extract(dow from (p_scheduled_at at time zone 'Asia/Kolkata'))::integer;
    v_start := (p_scheduled_at at time zone 'Asia/Kolkata')::time;
    v_end := v_start + make_interval(mins => p_duration_mins);
    if not exists (
      select 1 from public."AgentWeeklyHour" h
      where h."agentId" = p_agent_id and h."dayOfWeek" = v_day and h."isClosed" = false
        and v_start >= h."startTime"::time and v_end <= h."endTime"::time
    ) then raise exception 'OUTSIDE_WORKING_HOURS'; end if;
    if exists (
      select 1 from public."AgentTimeOff" t
      where t."agentId" = p_agent_id
        and t."startAt" < p_scheduled_at + make_interval(mins => p_duration_mins)
        and t."endAt" > p_scheduled_at
    ) then raise exception 'TIME_OFF_CONFLICT'; end if;
    if v_end <= v_start then raise exception 'SCHEDULE_CROSSES_MIDNIGHT'; end if;
    if exists (
      select 1 from public."AgentBreak" br
      where br."agentId" = p_agent_id and br."dayOfWeek" = v_day
        and br."startTime" < v_end and br."endTime" > v_start
    ) then raise exception 'BREAK_CONFLICT'; end if;
  end if;

  select coalesce((select x.price from public."AgentService" x where x."agentId" = p_agent_id and x."serviceId" = p_service_id and x."isActive" = true limit 1), v_service."basePrice") into v_rate;
  v_total := round(v_rate * p_duration_mins / 60.0);
  if p_agent_id is not null and exists (
    select 1 from public."Booking" b where b."agentId" = p_agent_id
      and b.status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS')
      and b."scheduledAt" < p_scheduled_at + make_interval(mins => p_duration_mins)
      and b."scheduledAt" + make_interval(mins => coalesce(b."durationMins",60)) > p_scheduled_at
  ) then raise exception 'SLOT_UNAVAILABLE'; end if;

  insert into public."Booking" (id,"customerId","agentId","serviceId","addressId","scheduledAt","durationMins",status,"totalAmount","hourlyRate",notes,"idempotencyKey","createdAt","updatedAt")
  values (gen_random_uuid()::text,p_customer_id,p_agent_id,p_service_id,p_address_id,p_scheduled_at,p_duration_mins,'PENDING_PAYMENT',v_total,v_rate,p_notes,p_idempotency_key,now(),now())
  returning * into v_booking;
  insert into public."BookingRequestIdempotency" ("key","customerId","bookingId","payloadHash") values (p_idempotency_key,p_customer_id,v_booking.id,v_hash) on conflict ("key") do nothing;
  return to_jsonb(v_booking);
end; $$;

revoke all on function public.bookamigo_create_booking(text,text,text,text,timestamptz,integer,text,text) from public, anon, authenticated;
grant execute on function public.bookamigo_create_booking(text,text,text,text,timestamptz,integer,text,text) to service_role;

commit;

-- Follow-up owner work is still required before claiming full dispatch acceptance:
-- apply the existing approved dispatch/fallback contract after payment confirmation,
-- and add AgentBreak before exposing duration-aware availability to customers.
