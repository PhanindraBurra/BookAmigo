-- Owner approval required. Run only if the forward migration must be reverted.
begin;
update public."ServiceCategory" c
set "isActive" = b."isActive"
from public."BookAmigoLaunchCategoryActivationBackup" b
where b."categoryId" = c.id;
drop trigger if exists bookamigo_reject_inactive_category_booking on public."Booking";
drop function if exists public.bookamigo_reject_inactive_category_booking();
drop table if exists public."BookAmigoLaunchCategoryActivationBackup";
commit;
