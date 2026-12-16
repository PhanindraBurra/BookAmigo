-- BookAmigo durable refresh sessions. Owner approval required before execution.
-- Raw refresh tokens are never stored; tokenHash is SHA-256 of the token jti.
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

COMMIT;
