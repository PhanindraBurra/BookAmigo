-- BookAmigo Four New Business Features Migration:
-- 1. Agent Work Type selection, Change Request workflow, History, & Future Commission Config boundary
-- 2. Super Admin hierarchy flag (`isSuperAdmin`) on User
-- 3. Customer Choose Best Agent SQL matching & rating sorting (`bookamigo_choose_best_agents`)
-- 4. Review timestamps & atomic `updatedAt` sync without altering rating formula

DO $$ BEGIN
  CREATE TYPE public."AgentWorkType" AS ENUM ('SERVICE_TO_SERVICE', 'HOURLY', 'WEEKLY', 'MONTHLY');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

DO $$ BEGIN
  CREATE TYPE public."WorkTypeRequestStatus" AS ENUM ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

ALTER TABLE public."User"
  ADD COLUMN IF NOT EXISTS "isSuperAdmin" boolean NOT NULL DEFAULT false;

-- Mark existing seeded platform administrator as Super Admin (never promotes regular/future admins automatically)
UPDATE public."User"
SET "isSuperAdmin" = true
WHERE email = 'admin@bookamigo.dev' AND role = 'ADMIN';

ALTER TABLE public."AgentProfile"
  ADD COLUMN IF NOT EXISTS "workType" public."AgentWorkType" NOT NULL DEFAULT 'SERVICE_TO_SERVICE',
  ADD COLUMN IF NOT EXISTS "workTypeUpdatedAt" timestamptz;

ALTER TABLE public."Review"
  ADD COLUMN IF NOT EXISTS "updatedAt" timestamp without time zone NOT NULL DEFAULT now();

CREATE TABLE IF NOT EXISTS public."WorkTypeChangeRequest" (
  id text PRIMARY KEY,
  "referenceCode" text NOT NULL UNIQUE,
  "agentId" text NOT NULL REFERENCES public."AgentProfile"(id) ON DELETE CASCADE,
  "currentWorkType" public."AgentWorkType" NOT NULL,
  "requestedWorkType" public."AgentWorkType" NOT NULL,
  reason text,
  status public."WorkTypeRequestStatus" NOT NULL DEFAULT 'PENDING',
  "rejectionReason" text,
  "decidedByAdminId" text REFERENCES public."User"(id) ON DELETE SET NULL,
  "decidedAt" timestamptz,
  "createdAt" timestamptz NOT NULL DEFAULT now(),
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS "WorkTypeChangeRequest_agent_status_idx"
  ON public."WorkTypeChangeRequest" ("agentId", status, "createdAt" DESC);

-- Prevent conflicting multiple PENDING requests per Agent at database level
CREATE UNIQUE INDEX IF NOT EXISTS "WorkTypeChangeRequest_one_pending_per_agent_uidx"
  ON public."WorkTypeChangeRequest" ("agentId")
  WHERE status = 'PENDING';

CREATE TABLE IF NOT EXISTS public."WorkTypeHistory" (
  id text PRIMARY KEY,
  "agentId" text NOT NULL REFERENCES public."AgentProfile"(id) ON DELETE CASCADE,
  "requestId" text REFERENCES public."WorkTypeChangeRequest"(id) ON DELETE SET NULL,
  "previousWorkType" public."AgentWorkType",
  "newWorkType" public."AgentWorkType" NOT NULL,
  source text NOT NULL DEFAULT 'REGISTRATION', -- REGISTRATION | SUPER_ADMIN_APPROVAL
  "actorUserId" text REFERENCES public."User"(id) ON DELETE SET NULL,
  note text,
  "createdAt" timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS "WorkTypeHistory_agent_created_idx"
  ON public."WorkTypeHistory" ("agentId", "createdAt" DESC);

-- Seed initial history rows for existing approved/legacy agents safely (idempotent)
INSERT INTO public."WorkTypeHistory" (id, "agentId", "previousWorkType", "newWorkType", source, note)
SELECT
  'wth-init-' || ap.id,
  ap.id,
  NULL,
  ap."workType",
  'INITIAL_MIGRATION',
  'Baseline work type recorded'
FROM public."AgentProfile" ap
WHERE NOT EXISTS (
  SELECT 1 FROM public."WorkTypeHistory" wth WHERE wth."agentId" = ap.id
);

-- Future work-type percentage rules boundary (NO invented or hardcoded percentages!)
CREATE TABLE IF NOT EXISTS public."WorkTypeCommissionConfig" (
  id text PRIMARY KEY,
  "workType" public."AgentWorkType" NOT NULL UNIQUE,
  "commissionPercent" numeric(5,2),
  "settlementCadenceNote" text,
  "isConfiguredByClient" boolean NOT NULL DEFAULT false,
  "updatedByAdminId" text REFERENCES public."User"(id) ON DELETE SET NULL,
  "updatedAt" timestamptz NOT NULL DEFAULT now()
);

INSERT INTO public."WorkTypeCommissionConfig" (id, "workType", "commissionPercent", "settlementCadenceNote", "isConfiguredByClient")
VALUES
  ('wtcc-service', 'SERVICE_TO_SERVICE', NULL, 'Individual job / service completion arrangement. Percentage rules pending client confirmation.', false),
  ('wtcc-hourly', 'HOURLY', NULL, 'Approved hourly service arrangement. Percentage rules pending client confirmation.', false),
  ('wtcc-weekly', 'WEEKLY', NULL, 'Approved weekly arrangement. Percentage rules pending client confirmation.', false),
  ('wtcc-monthly', 'MONTHLY', NULL, 'Approved monthly arrangement. Percentage rules pending client confirmation.', false)
ON CONFLICT ("workType") DO NOTHING;

-- Keep review updatedAt synchronized cleanly without altering review rating rules
CREATE OR REPLACE FUNCTION public.bookamigo_submit_review(p_user_id text, p_booking_id text, p_rating integer, p_comment text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare v record; v_review text;
begin
  if p_rating < 1 or p_rating > 5 then raise exception 'INVALID_RATING'; end if;
  select b.* into v from public."Booking" b where b.id = p_booking_id and b."customerId" = p_user_id for update;
  if not found then raise exception 'BOOKING_NOT_OWNED'; end if;
  if v.status <> 'COMPLETED' then raise exception 'BOOKING_NOT_COMPLETED'; end if;
  select id into v_review from public."Review" where "bookingId" = p_booking_id;
  if v_review is null then
    insert into public."Review" (id, "bookingId", "userId", "agentId", rating, comment, "createdAt", "updatedAt")
    values (gen_random_uuid()::text, p_booking_id, p_user_id, v."agentId", p_rating, p_comment, now(), now())
    returning id into v_review;
  else
    update public."Review" set rating = p_rating, comment = p_comment, "updatedAt" = now() where id = v_review;
  end if;
  return jsonb_build_object('id', v_review, 'bookingId', p_booking_id, 'rating', p_rating, 'comment', p_comment);
end;
$function$;

-- Authoritative Customer "Choose Best Agent" query sorted by highest verified average rating descending
-- Deterministic tie-break: averageRating DESC NULLS LAST, reviewCount DESC, experienceYears DESC NULLS LAST, id ASC
CREATE OR REPLACE FUNCTION public.bookamigo_choose_best_agents(
  p_category_id text DEFAULT NULL,
  p_service_id text DEFAULT NULL,
  p_customer_lat double precision DEFAULT NULL,
  p_customer_lng double precision DEFAULT NULL,
  p_scheduled_at timestamptz DEFAULT NULL,
  p_duration_mins integer DEFAULT 60
)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
DECLARE
  v_duration integer := greatest(15, coalesce(p_duration_mins, 60));
  v_has_coords boolean := (p_customer_lat IS NOT NULL AND p_customer_lng IS NOT NULL);
  v_start_local timestamp;
  v_end_local timestamp;
  v_same_local_day boolean;
  v_day integer;
  v_start_hm text;
  v_end_hm text;
  v_agents jsonb := '[]'::jsonb;
  v_row record;
BEGIN
  IF p_scheduled_at IS NOT NULL THEN
    v_start_local := p_scheduled_at AT TIME ZONE 'Asia/Kolkata';
    v_end_local := (p_scheduled_at + make_interval(mins => v_duration)) AT TIME ZONE 'Asia/Kolkata';
    v_same_local_day := (v_end_local::date = v_start_local::date);
    v_day := extract(dow FROM v_start_local)::integer;
    v_start_hm := to_char(v_start_local, 'HH24:MI');
    v_end_hm := to_char(v_end_local, 'HH24:MI');
  END IF;

  FOR v_row IN
    WITH review_agg AS (
      SELECT
        r."agentId",
        round(avg(r.rating)::numeric, 2)::double precision AS avg_rating,
        count(*)::integer AS review_count
      FROM public."Review" r
      JOIN public."Booking" rb ON rb.id = r."bookingId"
      WHERE r."agentId" IS NOT NULL
        AND rb.status = 'COMPLETED'
        AND r.rating BETWEEN 1 AND 5
      GROUP BY r."agentId"
    ),
    matched_services AS (
      SELECT
        ags."agentId",
        jsonb_agg(
          jsonb_build_object(
            'serviceId', s.id,
            'serviceName', s.name,
            'categoryId', s."categoryId",
            'pricePaise', ags.price
          )
          ORDER BY ags.price ASC, s.name ASC
        ) AS services_json,
        min(ags.price)::integer AS min_price_paise
      FROM public."AgentService" ags
      JOIN public."Service" s ON s.id = ags."serviceId"
      JOIN public."ServiceCategory" c ON c.id = s."categoryId"
      WHERE ags."isActive" = true
        AND s."isActive" = true
        AND c."isActive" = true
        AND (p_service_id IS NULL OR s.id = p_service_id)
        AND (p_category_id IS NULL OR s."categoryId" = p_category_id)
      GROUP BY ags."agentId"
    )
    SELECT
      ap.id,
      ap.name,
      ap.bio,
      ap."experienceYears",
      ap."experienceLabel",
      coalesce(ap.languages, ARRAY[]::text[]) AS languages,
      ap."profilePhotoPath",
      ap."workType"::text AS "workType",
      ap."coverageRadius",
      ap."isOnline",
      ms.services_json,
      ms.min_price_paise,
      ra.avg_rating,
      coalesce(ra.review_count, 0) AS review_count,
      CASE
        WHEN v_has_coords AND ap."baseLat" IS NOT NULL AND ap."baseLng" IS NOT NULL THEN
          2 * 6371.0 * asin(sqrt(
            power(sin(radians((p_customer_lat - ap."baseLat") / 2.0)), 2) +
            cos(radians(ap."baseLat")) * cos(radians(p_customer_lat)) *
            power(sin(radians((p_customer_lng - ap."baseLng") / 2.0)), 2)
          ))
        ELSE NULL
      END AS distance_km
    FROM public."AgentProfile" ap
    JOIN public."User" u ON u.id = ap."userId"
    JOIN matched_services ms ON ms."agentId" = ap.id
    LEFT JOIN review_agg ra ON ra."agentId" = ap.id
    WHERE ap.status = 'APPROVED'
      AND ap."verificationStatus" = 'APPROVED'
      AND ap."isOnline" = true
      AND u."isDeleted" = false
      AND u."isSuspended" = false
      AND (
        NOT (v_has_coords AND ap."baseLat" IS NOT NULL AND ap."baseLng" IS NOT NULL)
        OR (
          2 * 6371.0 * asin(sqrt(
            power(sin(radians((p_customer_lat - ap."baseLat") / 2.0)), 2) +
            cos(radians(ap."baseLat")) * cos(radians(p_customer_lat)) *
            power(sin(radians((p_customer_lng - ap."baseLng") / 2.0)), 2)
          )) <= coalesce(ap."coverageRadius", 10)
        )
      )
      AND (
        p_scheduled_at IS NULL
        OR (
          NOT EXISTS (
            SELECT 1 FROM public."Booking" other_b
            WHERE other_b."agentId" = ap.id
              AND other_b.status IN ('ACCEPTED', 'CONFIRMED', 'ASSIGNED', 'ON_THE_WAY', 'ARRIVED', 'IN_PROGRESS')
              AND (other_b."scheduledAt" AT TIME ZONE 'UTC') < p_scheduled_at + make_interval(mins => v_duration)
              AND (other_b."scheduledAt" AT TIME ZONE 'UTC') + make_interval(mins => coalesce(other_b."durationMins", 60)) > p_scheduled_at
          )
          AND NOT EXISTS (
            SELECT 1 FROM public."AgentTimeOff" off
            WHERE off."agentId" = ap.id
              AND (off."startAt" AT TIME ZONE 'UTC') < p_scheduled_at + make_interval(mins => v_duration)
              AND (off."endAt" AT TIME ZONE 'UTC') > p_scheduled_at
          )
          AND (
            NOT EXISTS (SELECT 1 FROM public."AgentWeeklyHour" any_wh WHERE any_wh."agentId" = ap.id)
            OR (
              v_same_local_day
              AND EXISTS (
                SELECT 1 FROM public."AgentWeeklyHour" wh
                WHERE wh."agentId" = ap.id
                  AND wh."dayOfWeek" = v_day
                  AND wh."isClosed" = false
                  AND v_start_hm >= wh."startTime"
                  AND v_end_hm <= wh."endTime"
              )
            )
          )
          AND NOT EXISTS (
            SELECT 1 FROM public."AgentBreak" br
            WHERE br."agentId" = ap.id
              AND br."dayOfWeek" = v_day
              AND v_start_hm < br."endTime"
              AND v_end_hm > br."startTime"
          )
        )
      )
    ORDER BY
      ra.avg_rating DESC NULLS LAST,
      coalesce(ra.review_count, 0) DESC,
      ap."experienceYears" DESC NULLS LAST,
      distance_km ASC NULLS LAST,
      ap.id ASC
    LIMIT 50
  LOOP
    v_agents := v_agents || jsonb_build_object(
      'id', v_row.id,
      'name', coalesce(nullif(trim(v_row.name), ''), 'BookAmigo Professional'),
      'bio', v_row.bio,
      'experienceYears', v_row."experienceYears",
      'experienceLabel', v_row."experienceLabel",
      'languages', v_row.languages,
      'profilePhotoPath', v_row."profilePhotoPath",
      'workType', v_row."workType",
      'coverageRadiusKm', coalesce(v_row."coverageRadius", 10),
      'isOnline', v_row."isOnline",
      'services', v_row.services_json,
      'hourlyRatePaise', v_row.min_price_paise,
      'rating', v_row.avg_rating,
      'reviewCount', v_row.review_count,
      'distanceKm', CASE WHEN v_row.distance_km IS NULL THEN NULL ELSE round(v_row.distance_km::numeric, 2)::double precision END
    );
  END LOOP;

  RETURN jsonb_build_object('agents', v_agents);
END;
$function$;

-- Also ensure Customer booking validation against specific agentId enforces Online + Approved + Services + Schedule cleanly
CREATE OR REPLACE FUNCTION public.bookamigo_approve_work_type_request(
  p_request_id text,
  p_admin_user_id text,
  p_decision text,
  p_rejection_reason text DEFAULT NULL
)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
DECLARE
  v_admin record;
  v_req record;
  v_decision text := upper(trim(coalesce(p_decision, '')));
  v_now timestamptz := now();
BEGIN
  SELECT id, role, "isSuperAdmin", "isSuspended", "isDeleted"
  INTO v_admin
  FROM public."User"
  WHERE id = p_admin_user_id;

  IF NOT FOUND OR v_admin.role <> 'ADMIN' OR coalesce(v_admin."isSuperAdmin", false) = false OR v_admin."isSuspended" = true OR v_admin."isDeleted" = true THEN
    RAISE EXCEPTION 'SUPER_ADMIN_REQUIRED';
  END IF;

  SELECT r.*, ap."userId" AS "agentUserId", ap."workType" AS "liveWorkType"
  INTO v_req
  FROM public."WorkTypeChangeRequest" r
  JOIN public."AgentProfile" ap ON ap.id = r."agentId"
  WHERE r.id = p_request_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'REQUEST_NOT_FOUND';
  END IF;

  IF v_req.status <> 'PENDING' THEN
    RAISE EXCEPTION 'REQUEST_ALREADY_PROCESSED';
  END IF;

  IF v_decision = 'APPROVE' THEN
    UPDATE public."WorkTypeChangeRequest"
    SET status = 'APPROVED',
        "decidedByAdminId" = p_admin_user_id,
        "decidedAt" = v_now,
        "updatedAt" = v_now
    WHERE id = p_request_id;

    UPDATE public."AgentProfile"
    SET "workType" = v_req."requestedWorkType",
        "workTypeUpdatedAt" = v_now,
        "updatedAt" = v_now
    WHERE id = v_req."agentId";

    INSERT INTO public."WorkTypeHistory" (id, "agentId", "requestId", "previousWorkType", "newWorkType", source, "actorUserId", note, "createdAt")
    VALUES (
      gen_random_uuid()::text,
      v_req."agentId",
      p_request_id,
      v_req."liveWorkType",
      v_req."requestedWorkType",
      'SUPER_ADMIN_APPROVAL',
      p_admin_user_id,
      v_req.reason,
      v_now
    );

    INSERT INTO public."AuditLog" (id, "actorId", action, entity, "entityId", "targetType", "targetId", metadata, "createdAt")
    VALUES (
      gen_random_uuid()::text,
      p_admin_user_id,
      'SUPER_ADMIN_WORK_TYPE_APPROVED',
      'WorkTypeChangeRequest',
      p_request_id,
      'AgentProfile',
      v_req."agentId",
      jsonb_build_object('previousWorkType', v_req."liveWorkType"::text, 'approvedWorkType', v_req."requestedWorkType"::text, 'referenceCode', v_req."referenceCode"),
      v_now
    );

    RETURN jsonb_build_object(
      'status', 'APPROVED',
      'requestId', p_request_id,
      'referenceCode', v_req."referenceCode",
      'agentId', v_req."agentId",
      'agentUserId', v_req."agentUserId",
      'approvedWorkType', v_req."requestedWorkType"::text
    );
  ELSIF v_decision = 'REJECT' THEN
    IF length(trim(coalesce(p_rejection_reason, ''))) < 3 THEN
      RAISE EXCEPTION 'REJECTION_REASON_REQUIRED';
    END IF;

    UPDATE public."WorkTypeChangeRequest"
    SET status = 'REJECTED',
        "rejectionReason" = trim(p_rejection_reason),
        "decidedByAdminId" = p_admin_user_id,
        "decidedAt" = v_now,
        "updatedAt" = v_now
    WHERE id = p_request_id;

    INSERT INTO public."AuditLog" (id, "actorId", action, entity, "entityId", "targetType", "targetId", reason, metadata, "createdAt")
    VALUES (
      gen_random_uuid()::text,
      p_admin_user_id,
      'SUPER_ADMIN_WORK_TYPE_REJECTED',
      'WorkTypeChangeRequest',
      p_request_id,
      'AgentProfile',
      v_req."agentId",
      trim(p_rejection_reason),
      jsonb_build_object('currentWorkType', v_req."liveWorkType"::text, 'requestedWorkType', v_req."requestedWorkType"::text, 'referenceCode', v_req."referenceCode"),
      v_now
    );

    RETURN jsonb_build_object(
      'status', 'REJECTED',
      'requestId', p_request_id,
      'referenceCode', v_req."referenceCode",
      'agentId', v_req."agentId",
      'agentUserId', v_req."agentUserId",
      'currentWorkType', v_req."liveWorkType"::text,
      'rejectionReason', trim(p_rejection_reason)
    );
  ELSE
    RAISE EXCEPTION 'INVALID_DECISION';
  END IF;
END;
$function$;
