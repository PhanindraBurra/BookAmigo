-- Approval required: do not apply automatically.
create or replace function public.bookamigo_check_otp_rate_limit(p_key text, p_window_seconds integer default 60, p_max_attempts integer default 10)
returns boolean language plpgsql security definer set search_path = public as $$
declare current_count integer;
begin
  insert into public."OtpRateLimit" ("key", "count", "windowStart") values (p_key, 1, now())
  on conflict ("key") do update
    set "count" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then 1 else public."OtpRateLimit"."count" + 1 end,
        "windowStart" = case when public."OtpRateLimit"."windowStart" < now() - make_interval(secs => p_window_seconds) then now() else public."OtpRateLimit"."windowStart" end
  returning "count" into current_count;
  return current_count <= p_max_attempts;
end; $$;
revoke all on function public.bookamigo_check_otp_rate_limit(text, integer, integer) from public;
revoke all on function public.bookamigo_check_otp_rate_limit(text, integer, integer) from anon;
revoke all on function public.bookamigo_check_otp_rate_limit(text, integer, integer) from authenticated;
grant execute on function public.bookamigo_check_otp_rate_limit(text, integer, integer) to service_role;
