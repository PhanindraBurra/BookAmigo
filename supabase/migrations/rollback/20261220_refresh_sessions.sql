-- Owner-approved rollback only. This removes refresh-session state and the table.
BEGIN;
DROP FUNCTION IF EXISTS public.bookamigo_revoke_refresh_session(text, text);
DROP FUNCTION IF EXISTS public.bookamigo_rotate_refresh_session(text, text, text, timestamptz);
DROP FUNCTION IF EXISTS public.bookamigo_create_refresh_session(text, text, text, text, timestamptz);
REVOKE ALL ON TABLE IF EXISTS public."BookAmigoRefreshSession" FROM PUBLIC, anon, authenticated, service_role;
DROP TABLE IF EXISTS public."BookAmigoRefreshSession";
COMMIT;
