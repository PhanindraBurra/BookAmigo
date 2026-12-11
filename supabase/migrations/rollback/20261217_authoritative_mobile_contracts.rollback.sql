-- Owner-approved rollback only; do not run automatically.
DROP FUNCTION IF EXISTS public.bookamigo_publish_live_location(text,text,double precision,double precision,timestamptz);
DROP FUNCTION IF EXISTS public.bookamigo_delete_account(text);
REVOKE SELECT, INSERT, DELETE ON TABLE public."Favorite" FROM service_role;
REVOKE SELECT, INSERT ON TABLE public."BookingRequestIdempotency" FROM service_role;
