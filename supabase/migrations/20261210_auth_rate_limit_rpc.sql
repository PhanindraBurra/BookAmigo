-- Approval required: additive distributed limits for email/password and OTP.
-- The Edge function supplies non-secret, normalized account and coarse IP keys.
create or replace function public.bookamigo_check_auth_rate_limit(
  p_account_key text,
  p_ip_key text,
  p_window_seconds integer default 60,
  p_account_max integer default 10,
  p_ip_max integer default 30
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  account_count integer;
  ip_count integer;
begin
  if p_account_key is null or p_ip_key is null or p_window_seconds < 1
     or p_account_max < 1 or p_ip_max < 1 then
    return false;
  end if;

  insert into public."OtpRateLimit" ("key", "count", "windowStart")
  values ('auth:account:' || p_account_key, 1, now())
  on conflict ("key") do update
    set "count" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then 1 else public."OtpRateLimit"."count" + 1 end,
        "windowStart" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then now() else public."OtpRateLimit"."windowStart" end
  returning "count" into account_count;

  insert into public."OtpRateLimit" ("key", "count", "windowStart")
  values ('auth:ip:' || p_ip_key, 1, now())
  on conflict ("key") do update
    set "count" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then 1 else public."OtpRateLimit"."count" + 1 end,
        "windowStart" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then now() else public."OtpRateLimit"."windowStart" end
  returning "count" into ip_count;

  return account_count <= p_account_max and ip_count <= p_ip_max;
end;
$$;

revoke all on function public.bookamigo_check_auth_rate_limit(text, text, integer, integer, integer) from public, anon, authenticated;
grant execute on function public.bookamigo_check_auth_rate_limit(text, text, integer, integer, integer) to service_role;
