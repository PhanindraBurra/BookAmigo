-- BookAmigo durable refresh sessions. Owner approval required before execution.
-- Raw refresh tokens are never stored; tokenHash is SHA-256 of the signed refresh JWT.
BEGIN;

CREATE TABLE IF NOT EXISTS public."BookAmigoRefreshSession" (
  "id" text PRIMARY KEY,
  "userId" text NOT NULL REFERENCES public."User"("id") ON DELETE CASCADE,
  "familyId" text NOT NULL,
  "tokenHash" text NOT NULL UNIQUE,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "expiresAt" timestamptz NOT NULL,
  "rotatedAt" timestamptz,
  "revokedAt" timestamptz,
  "revocationReason" text,
  "replacedById" text REFERENCES public."BookAmigoRefreshSession"("id") ON DELETE SET NULL,
  CONSTRAINT "BookAmigoRefreshSession_expiry_check" CHECK ("expiresAt" > "createdAt"),
  CONSTRAINT "BookAmigoRefreshSession_revocation_check" CHECK (("revokedAt" IS NULL) OR ("revocationReason" IS NOT NULL))
);

CREATE INDEX IF NOT EXISTS "BookAmigoRefreshSession_userId_idx" ON public."BookAmigoRefreshSession" ("userId");
CREATE INDEX IF NOT EXISTS "BookAmigoRefreshSession_familyId_idx" ON public."BookAmigoRefreshSession" ("familyId");
CREATE INDEX IF NOT EXISTS "BookAmigoRefreshSession_expiresAt_idx" ON public."BookAmigoRefreshSession" ("expiresAt");

ALTER TABLE public."BookAmigoRefreshSession" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."BookAmigoRefreshSession" FORCE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public."BookAmigoRefreshSession" FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public."BookAmigoRefreshSession" TO service_role;

CREATE OR REPLACE FUNCTION public.bookamigo_create_refresh_session(
  p_id text, p_user_id text, p_family_id text, p_token_hash text, p_expires_at timestamptz
) RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  INSERT INTO public."BookAmigoRefreshSession" ("id", "userId", "familyId", "tokenHash", "expiresAt")
  VALUES (p_id, p_user_id, p_family_id, p_token_hash, p_expires_at);
END; $$;

CREATE OR REPLACE FUNCTION public.bookamigo_rotate_refresh_session(
  p_old_hash text, p_new_id text, p_new_hash text, p_new_expires_at timestamptz
) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE current_session public."BookAmigoRefreshSession"%ROWTYPE;
BEGIN
  SELECT * INTO current_session FROM public."BookAmigoRefreshSession" WHERE "tokenHash" = p_old_hash FOR UPDATE;
  IF NOT FOUND THEN RETURN jsonb_build_object('ok', false, 'code', 'REFRESH_NOT_FOUND'); END IF;
  IF current_session."revokedAt" IS NOT NULL OR current_session."rotatedAt" IS NOT NULL OR current_session."expiresAt" <= now() THEN
    UPDATE public."BookAmigoRefreshSession" SET "revokedAt" = COALESCE("revokedAt", now()), "revocationReason" = COALESCE("revocationReason", 'REFRESH_REPLAY')
    WHERE "familyId" = current_session."familyId" AND "revokedAt" IS NULL;
    RETURN jsonb_build_object('ok', false, 'code', 'REFRESH_REPLAY');
  END IF;
  UPDATE public."BookAmigoRefreshSession" SET "rotatedAt" = now(), "replacedById" = p_new_id WHERE "id" = current_session."id";
  INSERT INTO public."BookAmigoRefreshSession" ("id", "userId", "familyId", "tokenHash", "expiresAt")
  VALUES (p_new_id, current_session."userId", current_session."familyId", p_new_hash, p_new_expires_at);
  RETURN jsonb_build_object('ok', true);
END; $$;

CREATE OR REPLACE FUNCTION public.bookamigo_revoke_refresh_session(p_token_hash text, p_reason text DEFAULT 'LOGOUT')
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  UPDATE public."BookAmigoRefreshSession" SET "revokedAt" = COALESCE("revokedAt", now()), "revocationReason" = COALESCE("revocationReason", p_reason)
  WHERE "tokenHash" = p_token_hash;
  RETURN FOUND;
END; $$;

REVOKE ALL ON FUNCTION public.bookamigo_create_refresh_session(text,text,text,text,timestamptz) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.bookamigo_rotate_refresh_session(text,text,text,timestamptz) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.bookamigo_revoke_refresh_session(text,text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.bookamigo_create_refresh_session(text,text,text,text,timestamptz) TO service_role;
GRANT EXECUTE ON FUNCTION public.bookamigo_rotate_refresh_session(text,text,text,timestamptz) TO service_role;
GRANT EXECUTE ON FUNCTION public.bookamigo_revoke_refresh_session(text,text) TO service_role;

COMMIT;
