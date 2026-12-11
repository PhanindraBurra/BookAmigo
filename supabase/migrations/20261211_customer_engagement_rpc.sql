-- Owner approval required. Additive customer engagement boundaries.
create table if not exists public."Favorite" (
  id text primary key default gen_random_uuid()::text,
  "userId" text not null references public."User"(id) on delete cascade,
  "agentId" text not null references public."AgentProfile"(id) on delete cascade,
  "createdAt" timestamptz not null default now(),
  unique ("userId", "agentId")
);

create or replace function public.bookamigo_toggle_favorite(p_user_id text, p_agent_id text, p_favorite boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_id text;
begin
  if not exists (select 1 from public."AgentProfile" where id = p_agent_id and status = 'APPROVED' and "verificationStatus" = 'APPROVED') then raise exception 'AGENT_NOT_APPROVED'; end if;
  if p_favorite then
    insert into public."Favorite" ("userId", "agentId") values (p_user_id, p_agent_id) on conflict ("userId", "agentId") do nothing returning id into v_id;
    select id into v_id from public."Favorite" where "userId" = p_user_id and "agentId" = p_agent_id;
  else
    delete from public."Favorite" where "userId" = p_user_id and "agentId" = p_agent_id;
  end if;
  return jsonb_build_object('favorite', p_favorite, 'agentId', p_agent_id);
end; $$;

create or replace function public.bookamigo_submit_review(p_user_id text, p_booking_id text, p_rating integer, p_comment text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v record; v_review text;
begin
  if p_rating < 1 or p_rating > 5 then raise exception 'INVALID_RATING'; end if;
  select b.* into v from public."Booking" b where b.id = p_booking_id and b."customerId" = p_user_id for update;
  if not found then raise exception 'BOOKING_NOT_OWNED'; end if;
  if v.status <> 'COMPLETED' then raise exception 'BOOKING_NOT_COMPLETED'; end if;
  select id into v_review from public."Review" where "bookingId" = p_booking_id;
  if v_review is null then
    insert into public."Review" (id, "bookingId", "userId", "agentId", rating, comment, "createdAt") values (gen_random_uuid()::text, p_booking_id, p_user_id, v."agentId", p_rating, p_comment, now()) returning id into v_review;
  else
    update public."Review" set rating = p_rating, comment = p_comment where id = v_review;
  end if;
  return jsonb_build_object('id', v_review, 'bookingId', p_booking_id, 'rating', p_rating, 'comment', p_comment);
end; $$;

revoke all on function public.bookamigo_toggle_favorite(text,text,boolean) from public;
revoke all on function public.bookamigo_submit_review(text,text,integer,text) from public;
grant execute on function public.bookamigo_toggle_favorite(text,text,boolean) to service_role;
grant execute on function public.bookamigo_submit_review(text,text,integer,text) to service_role;
