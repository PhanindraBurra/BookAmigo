select jsonb_build_object(
  'tables', jsonb_build_object(
    'LiveLocation', to_regclass('public."LiveLocation"') is not null,
    'NotificationPreference', to_regclass('public."NotificationPreference"') is not null,
    'SupportTicket', to_regclass('public."SupportTicket"') is not null,
    'AgentWeeklyHour', to_regclass('public."AgentWeeklyHour"') is not null,
    'AgentBreak', to_regclass('public."AgentBreak"') is not null,
    'AgentTimeOff', to_regclass('public."AgentTimeOff"') is not null,
    'BookingRequestIdempotency', to_regclass('public."BookingRequestIdempotency"') is not null
    , 'Favorite', to_regclass('public."Favorite"') is not null
  ),
  'functions', jsonb_build_object(
    'delete_account', to_regprocedure('public.bookamigo_delete_account(text)') is not null,
    'publish_live_location', to_regprocedure('public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz)') is not null,
    'wallet_summary', to_regprocedure('public.bookamigo_wallet_summary(text)') is not null,
    'payout_summary', to_regprocedure('public.bookamigo_payout_summary(text)') is not null,
    'chat_notification', to_regprocedure('public.bookamigo_emit_chat_notification(text,text)') is not null,
    'schedule_writer_lock', to_regprocedure('public.bookamigo_schedule_writer_lock()') is not null,
    'booking_writer_guard', to_regprocedure('public.bookamigo_booking_writer_guard()') is not null
    , 'toggle_favorite', to_regprocedure('public.bookamigo_toggle_favorite(text,text,boolean)') is not null
    , 'submit_review', to_regprocedure('public.bookamigo_submit_review(text,text,integer,text)') is not null
  ),
  'required_columns', (
    select jsonb_agg(jsonb_build_object('table', table_name, 'column', column_name, 'type', data_type) order by table_name, ordinal_position)
    from information_schema.columns
    where table_schema='public' and (
      (table_name='AgentBreak' and column_name in ('id','agentId','dayOfWeek','startTime','endTime')) or
      (table_name='AgentWeeklyHour' and column_name in ('id','agentId','dayOfWeek','startTime','endTime','isClosed')) or
      (table_name='AgentTimeOff' and column_name in ('id','agentId','startAt','endAt')) or
      (table_name='BookingRequestIdempotency' and column_name in ('key','customerId','bookingId','createdAt')) or
      (table_name='LiveLocation' and column_name in ('id','bookingId','agentId','latitude','longitude','recordedAt')) or
      (table_name='NotificationPreference' and column_name in ('id','userId','bookingUpdates','chatMessages','marketing')) or
      (table_name='SupportTicket' and column_name in ('id','userId','bookingId','subject','message','status'))
    )
  ),
  'rls', (select jsonb_object_agg(c.relname, jsonb_build_object('rowsecurity', c.relrowsecurity, 'forcerowsecurity', c.relforcerowsecurity)) from pg_catalog.pg_class c join pg_catalog.pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('AgentBreak','Favorite','BookingRequestIdempotency','LiveLocation','NotificationPreference','SupportTicket')),
  'triggers', (select jsonb_agg(jsonb_build_object('table', event_object_table, 'trigger', trigger_name) order by event_object_table, trigger_name) from information_schema.triggers where trigger_schema='public' and (event_object_table in ('Booking','AgentWeeklyHour','AgentBreak','AgentTimeOff') or trigger_name like 'bookamigo%')),
  'grants', (select jsonb_agg(jsonb_build_object('routine', routine_name, 'grantee', grantee, 'privilege', privilege_type) order by routine_name, grantee) from information_schema.routine_privileges where routine_schema='public' and routine_name like 'bookamigo%')
) as marketplace_v8_verification;
