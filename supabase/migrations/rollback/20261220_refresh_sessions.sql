-- Owner-approved rollback only. This removes refresh-session state and the table.
BEGIN;
REVOKE ALL ON TABLE IF EXISTS public."BookAmigoRefreshSession" FROM PUBLIC, anon, authenticated, service_role;
DROP TABLE IF EXISTS public."BookAmigoRefreshSession";
COMMIT;
