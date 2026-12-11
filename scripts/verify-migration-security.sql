-- Read-only owner verification. Do not run migrations or modify grants here.
SELECT version FROM supabase_migrations.schema_migrations ORDER BY version;
SELECT version, count(*) AS version_rows
FROM supabase_migrations.schema_migrations
GROUP BY version
HAVING count(*) > 1
ORDER BY version;
SELECT n.nspname AS schema_name, c.relname AS table_name, c.relrowsecurity AS rls_enabled
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relname IN ('LiveLocation','NotificationPreference','SupportTicket','Booking','User','Favorite','BookingRequestIdempotency');
SELECT table_name, grantee, privilege_type FROM information_schema.role_table_grants
WHERE table_schema = 'public' AND table_name IN ('LiveLocation','NotificationPreference','SupportTicket','Favorite','BookingRequestIdempotency')
ORDER BY table_name, grantee, privilege_type;
SELECT routine_name, grantee, privilege_type FROM information_schema.routine_privileges
WHERE routine_schema = 'public' AND routine_name LIKE 'bookamigo_%' ORDER BY routine_name, grantee;
