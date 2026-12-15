select jsonb_build_object(
  'tables', jsonb_build_object(
    'LiveLocation', to_regclass('public."LiveLocation"') is not null,
    'NotificationPreference', to_regclass('public."NotificationPreference"') is not null,
    'SupportTicket', to_regclass('public."SupportTicket"') is not null
  ),
  'functions', jsonb_build_object(
    'delete_account', to_regprocedure('public.bookamigo_delete_account(text)') is not null,
    'publish_live_location', to_regprocedure('public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz)') is not null,
    'wallet_summary', to_regprocedure('public.bookamigo_wallet_summary(text)') is not null,
    'payout_summary', to_regprocedure('public.bookamigo_payout_summary(text)') is not null,
    'chat_notification', to_regprocedure('public.bookamigo_emit_chat_notification(text,text)') is not null
  ),
  'rls', (select jsonb_object_agg(relname, relrowsecurity) from pg_class where relnamespace='public'::regnamespace and relname in ('LiveLocation','NotificationPreference','SupportTicket')),
  'triggers', (select jsonb_agg(jsonb_build_object('table', event_object_table, 'trigger', trigger_name) order by event_object_table, trigger_name) from information_schema.triggers where trigger_schema='public' and (event_object_table in ('Booking','AgentWeeklyHour','AgentBreak','AgentTimeOff') or trigger_name like 'bookamigo%')),
  'grants', (select jsonb_agg(jsonb_build_object('routine', routine_name, 'grantee', grantee, 'privilege', privilege_type) order by routine_name, grantee) from information_schema.routine_privileges where routine_schema='public' and routine_name like 'bookamigo%')
) as marketplace_v8_verification;
