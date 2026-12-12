-- Owner approval required. Do not apply automatically.
-- Launch scope: Electricians, Plumbers and House Cleaning.
begin;

create table if not exists public."BookAmigoLaunchCategoryActivationBackup" (
  "categoryId" text primary key,
  "isActive" boolean not null,
  "capturedAt" timestamptz not null default now()
);

insert into public."BookAmigoLaunchCategoryActivationBackup" ("categoryId", "isActive")
select id, "isActive" from public."ServiceCategory"
on conflict ("categoryId") do nothing;

do $$
begin
  if not exists (
    select 1 from public."ServiceCategory"
    where lower(slug) in ('electrician','electricians','electrical')
       or lower(name) in ('electrician','electricians','electrical services')
  ) then raise exception 'LAUNCH_CATEGORY_MISSING: electrician'; end if;
  if not exists (
    select 1 from public."ServiceCategory"
    where lower(slug) in ('plumber','plumbers','plumbing')
       or lower(name) in ('plumber','plumbers','plumbing services')
  ) then raise exception 'LAUNCH_CATEGORY_MISSING: plumber'; end if;
  if not exists (
    select 1 from public."ServiceCategory"
    where lower(slug) in ('home-cleaning','house-cleaning','cleaning')
       or lower(name) in ('home cleaning','house cleaning','cleaning')
  ) then raise exception 'LAUNCH_CATEGORY_MISSING: house cleaning'; end if;
end $$;

update public."ServiceCategory"
set "isActive" = case
  when lower(slug) in ('electrician','electricians','electrical','plumber','plumbers','plumbing','home-cleaning','house-cleaning','cleaning')
    or lower(name) in ('electrician','electricians','electrical services','plumber','plumbers','plumbing services','home cleaning','house cleaning','cleaning')
  then true else false end;

create or replace function public.bookamigo_reject_inactive_category_booking()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from public."Service" s
    join public."ServiceCategory" c on c.id = s."categoryId"
    where s.id = new."serviceId" and s."isActive" = true and c."isActive" = true
  ) then
    raise exception 'CATEGORY_DISABLED';
  end if;
  return new;
end;
$$;

drop trigger if exists bookamigo_reject_inactive_category_booking on public."Booking";
create trigger bookamigo_reject_inactive_category_booking
before insert on public."Booking"
for each row execute function public.bookamigo_reject_inactive_category_booking();

revoke all on function public.bookamigo_reject_inactive_category_booking() from public;
grant execute on function public.bookamigo_reject_inactive_category_booking() to service_role;

commit;
