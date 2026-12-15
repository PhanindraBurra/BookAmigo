-- Read-only, row-oriented prerequisite report. Execute before the upgrade.
with expected(kind, name, signature) as (values
  ('table','AgentProfile',null),('table','AgentService',null),('table','AgentWeeklyHour',null),
  ('table','AgentBreak',null),('table','AgentTimeOff',null),('table','Address',null),
  ('table','BookingRequestIdempotency',null),('table','Favorite',null),('table','Notification',null),
  ('table','NotificationPreference',null),('table','SupportTicket',null),('table','LiveLocation',null),
  ('function','bookamigo_delete_account','text'),
  ('function','bookamigo_publish_live_location','text,text,double precision,double precision,timestamptz'),
  ('function','bookamigo_wallet_summary','text'),('function','bookamigo_payout_summary','text'),
  ('function','bookamigo_emit_chat_notification','text,text'),
  ('function','bookamigo_toggle_favorite','text,text,boolean'),
  ('function','bookamigo_submit_review','text,text,integer,text'),
  ('function','bookamigo_booking_writer_guard',''),('function','bookamigo_schedule_writer_lock','')
)
select kind, name, coalesce(signature,'') as signature,
       case when kind='table' then (to_regclass('public."' || name || '"') is not null)
            else (to_regprocedure('public.' || name || '(' || signature || ')') is not null) end as present,
       case when kind='table' then 'supabase/migrations/20261213-20261215 and 20261211/20261217 sources'
            else 'supabase/migrations/20261217_authoritative_mobile_contracts.sql or 20261218_booking_writer_guard.sql' end as authoritative_source
from expected order by kind, name;

select table_name, column_name, data_type, is_nullable
from information_schema.columns
where table_schema='public' and table_name in
  ('AgentProfile','AgentService','AgentWeeklyHour','AgentBreak','AgentTimeOff','Address',
   'BookingRequestIdempotency','Favorite','Notification','NotificationPreference','SupportTicket','LiveLocation')
order by table_name, ordinal_position;

select n.nspname as schemaname, c.relname as tablename,
       c.relrowsecurity as rowsecurity,
       c.relforcerowsecurity as forcerowsecurity
from pg_catalog.pg_class c
join pg_catalog.pg_namespace n on n.oid=c.relnamespace
where n.nspname='public' and c.relname in
  ('AgentProfile','AgentService','AgentWeeklyHour','AgentBreak','AgentTimeOff','Address',
   'BookingRequestIdempotency','Favorite','Notification','NotificationPreference','SupportTicket','LiveLocation')
order by tablename;

select event_object_table, trigger_name, action_statement
from information_schema.triggers
where trigger_schema='public'
  and (trigger_name like 'bookamigo%' or event_object_table in ('Booking','AgentWeeklyHour','AgentBreak','AgentTimeOff'))
order by event_object_table, trigger_name;
