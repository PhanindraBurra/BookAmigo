-- Owner approval required. Atomically copies weekly hours and persisted breaks.
create or replace function public.bookamigo_copy_schedule(
  p_agent_id text,
  p_source_day integer,
  p_target_days integer[]
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  source_hours public."AgentWeeklyHour"%rowtype;
  target_day integer;
begin
  perform pg_advisory_xact_lock(hashtext('agent:' || p_agent_id));
  if p_source_day < 0 or p_source_day > 6 then raise exception 'INVALID_DAY'; end if;
  select * into source_hours from public."AgentWeeklyHour"
    where "agentId" = p_agent_id and "dayOfWeek" = p_source_day for update;
  if not found then raise exception 'SOURCE_SCHEDULE_NOT_FOUND'; end if;
  foreach target_day in array p_target_days loop
    if target_day < 0 or target_day > 6 or target_day = p_source_day then raise exception 'INVALID_TARGET_DAY'; end if;
    insert into public."AgentWeeklyHour" ("id", "agentId", "dayOfWeek", "startTime", "endTime", "isClosed")
      values (gen_random_uuid()::text, p_agent_id, target_day, source_hours."startTime", source_hours."endTime", source_hours."isClosed")
      on conflict ("agentId", "dayOfWeek") do update set
        "startTime" = excluded."startTime", "endTime" = excluded."endTime", "isClosed" = excluded."isClosed";
    delete from public."AgentBreak" where "agentId" = p_agent_id and "dayOfWeek" = target_day;
    insert into public."AgentBreak" ("id", "agentId", "dayOfWeek", "startTime", "endTime")
      select gen_random_uuid()::text, p_agent_id, target_day, "startTime", "endTime"
      from public."AgentBreak" where "agentId" = p_agent_id and "dayOfWeek" = p_source_day;
  end loop;
  return jsonb_build_object('copiedDays', p_target_days);
end;
$$;
revoke all on function public.bookamigo_copy_schedule(text, integer, integer[]) from public, anon, authenticated;
grant execute on function public.bookamigo_copy_schedule(text, integer, integer[]) to service_role;
