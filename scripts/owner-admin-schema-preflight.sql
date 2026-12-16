-- Read-only preflight for the existing BOOKAMIGO database.
-- Execute before the additive compatibility sequence; this returns rows only.
select
  required.object_name,
  required.object_type,
  case
    when required.object_type = 'column' then exists (
      select 1 from information_schema.columns c
      where c.table_schema='public' and c.table_name=required.table_name and c.column_name=required.object_name
    )
    when required.object_type = 'table' then to_regclass('public."' || required.table_name || '"') is not null
  end as present
from (values
  ('User','table','User'),
  ('User','column','isDeleted'),
  ('NotificationPreference','table','NotificationPreference'),
  ('SupportTicket','table','SupportTicket'),
  ('LiveLocation','table','LiveLocation'),
  ('AgentBreak','table','AgentBreak'),
  ('Favorite','table','Favorite'),
  ('BookingRequestIdempotency','table','BookingRequestIdempotency')
) as required(table_name, object_type, object_name)
order by object_type, object_name;
