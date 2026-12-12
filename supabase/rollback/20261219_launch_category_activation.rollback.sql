-- Owner approval required. Run only to reverse the forward migration.
begin;
update public."ServiceCategory" c
set name=b."previousName",slug=b."previousSlug",icon=b."previousIcon","group"=b."previousGroup","sortOrder"=b."previousSortOrder","isActive"=b."previousIsActive"
from public."BookAmigoLaunchCategoryActivationBackup" b
where b."categoryId"=c.id;
delete from public."ServiceCategory" c
where c.id in (select md5('bookamigo:service-category:'||x.canonical_slug) from (values ('electricians'),('plumbers'),('house-cleaning'),('home-cooks'),('elder-care'),('babysitters'),('handymen'),('gardening'),('tech-support'),('drivers'),('rent-a-car'),('packers-movers'),('tutors'),('personal-trainers'),('laundry'),('saree-draping'),('bridal-makeup'),('flower-decorations')) x(canonical_slug))
  and not exists (select 1 from public."Service" s where s."categoryId"=c.id);
drop trigger if exists bookamigo_reject_inactive_category_booking on public."Booking";
drop function if exists public.bookamigo_reject_inactive_category_booking();
drop table if exists public."BookAmigoLaunchCategoryActivationBackup";
commit;
