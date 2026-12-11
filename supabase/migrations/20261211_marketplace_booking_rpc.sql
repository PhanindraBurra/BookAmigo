-- Owner approval required. Do not apply automatically.
create table if not exists public."BookingRequestIdempotency" (
  "key" text primary key,
  "customerId" text not null,
  "bookingId" text not null,
  "createdAt" timestamptz not null default now()
);

create or replace function public.bookamigo_create_booking(
  p_customer_id text, p_service_id text, p_agent_id text, p_address_id text,
  p_scheduled_at timestamptz, p_duration_mins integer, p_notes text, p_idempotency_key text
) returns jsonb language plpgsql security definer set search_path = public as $$
declare v_service record; v_booking record; v_total integer;
begin
  if p_scheduled_at <= now() then raise exception 'BOOKING_IN_PAST'; end if;
  perform pg_advisory_xact_lock(hashtext(p_customer_id || ':' || coalesce(p_agent_id,'')));
  if p_duration_mins < 30 or p_duration_mins > 480 then raise exception 'INVALID_DURATION'; end if;
  if exists (select 1 from "BookingRequestIdempotency" where "key" = p_idempotency_key and "customerId" = p_customer_id) then
    select b.* into v_booking from "Booking" b join "BookingRequestIdempotency" i on i."bookingId" = b.id where i."key" = p_idempotency_key and i."customerId" = p_customer_id;
    return to_jsonb(v_booking);
  end if;
  select s.* into v_service from "Service" s where s.id = p_service_id and s."isActive" = true for share;
  if not found then raise exception 'SERVICE_NOT_FOUND'; end if;
  if not exists (select 1 from "Address" a where a.id = p_address_id and a."userId" = p_customer_id) then raise exception 'ADDRESS_NOT_OWNED'; end if;
  if p_agent_id is not null and not exists (select 1 from "AgentProfile" a where a.id = p_agent_id and a.status = 'APPROVED' and a."verificationStatus" = 'APPROVED') then raise exception 'AGENT_NOT_APPROVED'; end if;
  v_total := round(v_service."basePrice" * p_duration_mins / 60.0);
  if p_agent_id is not null and exists (select 1 from "Booking" b where b."agentId" = p_agent_id and b.status in ('PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS') and b."scheduledAt" < p_scheduled_at + make_interval(mins => p_duration_mins) and b."scheduledAt" + make_interval(mins => coalesce(b."durationMins",60)) > p_scheduled_at) then raise exception 'SLOT_UNAVAILABLE'; end if;
  insert into "Booking" (id,"customerId","agentId","serviceId","addressId","scheduledAt","durationMins",status,"totalAmount","hourlyRate",notes,"createdAt","updatedAt") values (gen_random_uuid()::text,p_customer_id,p_agent_id,p_service_id,p_address_id,p_scheduled_at,p_duration_mins,'PENDING_PAYMENT',v_total,v_service."basePrice",p_notes,now(),now()) returning * into v_booking;
  insert into "BookingRequestIdempotency" ("key","customerId","bookingId") values (p_idempotency_key,p_customer_id,v_booking.id);
  return to_jsonb(v_booking);
end; $$;
revoke all on function public.bookamigo_create_booking(text,text,text,text,timestamptz,integer,text,text) from public;
grant execute on function public.bookamigo_create_booking(text,text,text,text,timestamptz,integer,text,text) to service_role;
