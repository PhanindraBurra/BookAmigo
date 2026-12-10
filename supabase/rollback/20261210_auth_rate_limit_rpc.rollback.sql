-- Manual rollback only. Do not place this file under supabase/migrations.
drop function if exists public.bookamigo_check_auth_rate_limit(text, text, integer, integer, integer);
