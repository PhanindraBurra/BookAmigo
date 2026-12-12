-- Owner approval required. Do not apply automatically.
begin;
create temporary table _bookamigo_launch_catalogue (canonical_name text, canonical_slug text, name_aliases text[], slug_aliases text[], icon text, sort_order integer) on commit drop;
insert into _bookamigo_launch_catalogue values
('Electricians','electricians',array['electrician','electricians','electrical services'],array['electrician','electricians','electrical'],'electrical',1),
('Plumbers','plumbers',array['plumber','plumbers','plumbing services'],array['plumber','plumbers','plumbing'],'plumbing',2),
('House Cleaning','house-cleaning',array['home cleaning','house cleaning','cleaning'],array['home-cleaning','house-cleaning','cleaning'],'cleaning',3),
('Home Cooks','home-cooks',array['home cook','home cooks'],array['home-cook','home-cooks'],'home-cooks',4),
('Elder Care','elder-care',array['elder care'],array['elder-care'],'elder-care',5),
('Babysitters','babysitters',array['babysitter','babysitters','baby sitters'],array['babysitter','babysitters','baby-sitters'],'babysitters',6),
('Handymen','handymen',array['handyman','handymen'],array['handyman','handymen'],'handymen',7),
('Gardening','gardening',array['gardening','garden maintenance'],array['gardening','garden-maintenance'],'gardening',8),
('Tech Support','tech-support',array['tech support','technology support'],array['tech-support','technology-support'],'tech-support',9),
('Drivers','drivers',array['driver','drivers'],array['driver','drivers'],'drivers',10),
('Rent a Car','rent-a-car',array['rent a car','car rental'],array['rent-a-car','car-rental'],'rent-a-car',11),
('Packers & Movers','packers-movers',array['packers & movers','packers and movers'],array['packers-movers','packers-and-movers'],'packers-movers',12),
('Tutors','tutors',array['tutor','tutors','tuition'],array['tutor','tutors','tuition'],'tutors',13),
('Personal Trainers','personal-trainers',array['personal trainer','personal trainers'],array['personal-trainer','personal-trainers'],'personal-trainers',14),
('Laundry','laundry',array['laundry'],array['laundry'],'laundry',15),
('Saree Draping','saree-draping',array['saree draping','sari draping'],array['saree-draping','sari-draping'],'saree-draping',16),
('Bridal Makeup','bridal-makeup',array['bridal makeup'],array['bridal-makeup'],'bridal-makeup',17),
('Flower Decorations','flower-decorations',array['flower decorations','floral decorations'],array['flower-decorations','floral-decorations'],'flower-decorations',18);
create table if not exists public."BookAmigoLaunchCategoryActivationBackup" ("categoryId" text primary key, "previousName" text not null, "previousSlug" text not null, "previousIcon" text, "previousGroup" text, "previousSortOrder" integer not null, "previousIsActive" boolean not null, "capturedAt" timestamptz not null default now());
alter table public."BookAmigoLaunchCategoryActivationBackup" enable row level security;
alter table public."BookAmigoLaunchCategoryActivationBackup" force row level security;
revoke all on table public."BookAmigoLaunchCategoryActivationBackup" from public, anon, authenticated;
grant select, insert, update, delete on table public."BookAmigoLaunchCategoryActivationBackup" to service_role;
do $$ declare item record; matches integer; begin
  for item in select * from _bookamigo_launch_catalogue loop
    select count(*) into matches from public."ServiceCategory" c where lower(c.name)=any(item.name_aliases) or lower(c.slug)=any(item.slug_aliases);
    if matches > 1 then raise exception 'LAUNCH_CATEGORY_AMBIGUOUS: %', item.canonical_name; end if;
  end loop;
end $$;
insert into public."BookAmigoLaunchCategoryActivationBackup" ("categoryId","previousName","previousSlug","previousIcon","previousGroup","previousSortOrder","previousIsActive")
select c.id,c.name,c.slug,c.icon,c."group",c."sortOrder",c."isActive" from public."ServiceCategory" c where not exists (select 1 from public."BookAmigoLaunchCategoryActivationBackup" b where b."categoryId"=c.id);
do $$ declare item record; existing public."ServiceCategory"; matches integer; begin
  for item in select * from _bookamigo_launch_catalogue loop
    select count(*) into matches from public."ServiceCategory" c where lower(c.name)=any(item.name_aliases) or lower(c.slug)=any(item.slug_aliases);
    if matches=1 then
      select c.* into existing from public."ServiceCategory" c where lower(c.name)=any(item.name_aliases) or lower(c.slug)=any(item.slug_aliases);
      update public."ServiceCategory" set name=item.canonical_name,slug=item.canonical_slug,icon=item.icon,"group"='Home Services',"sortOrder"=item.sort_order where id=existing.id;
    else
      insert into public."ServiceCategory" (id,name,slug,icon,"group","sortOrder","isActive") values (md5('bookamigo:service-category:'||item.canonical_slug),item.canonical_name,item.canonical_slug,item.icon,'Home Services',item.sort_order,false);
    end if;
  end loop;
end $$;
update public."ServiceCategory" set "isActive"=(slug in ('electricians','plumbers','house-cleaning'));
create or replace function public.bookamigo_reject_inactive_category_booking() returns trigger language plpgsql security definer set search_path=public as $$ begin
  if not exists (select 1 from public."Service" s join public."ServiceCategory" c on c.id=s."categoryId" where s.id=new."serviceId" and s."isActive"=true and c."isActive"=true) then raise exception 'CATEGORY_DISABLED'; end if;
  return new;
end; $$;
drop trigger if exists bookamigo_reject_inactive_category_booking on public."Booking";
create trigger bookamigo_reject_inactive_category_booking before insert on public."Booking" for each row execute function public.bookamigo_reject_inactive_category_booking();
revoke all on function public.bookamigo_reject_inactive_category_booking() from public;
grant execute on function public.bookamigo_reject_inactive_category_booking() to service_role;
commit;
