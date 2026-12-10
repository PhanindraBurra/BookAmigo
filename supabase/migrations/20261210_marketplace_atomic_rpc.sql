-- Owner approval required. Forward migration for default-address selection and
-- booking transaction primitives; do not apply automatically.
create or replace function public.bookamigo_set_default_address(p_user_id text, p_address_id text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from "Address" where id = p_address_id and "userId" = p_user_id) then
    raise exception 'ADDRESS_NOT_OWNED';
  end if;
  update "Address" set "isDefault" = false where "userId" = p_user_id;
  update "Address" set "isDefault" = true where id = p_address_id and "userId" = p_user_id;
end;
$$;
revoke all on function public.bookamigo_set_default_address(text, text) from public;
grant execute on function public.bookamigo_set_default_address(text, text) to service_role;
