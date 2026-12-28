-- Rollback for 20270104_fixed_price_service_clusters.sql
-- Removes added index/columns if desired (does not delete booking records).

DROP INDEX IF EXISTS public."Service_categoryId_cluster_idx";

ALTER TABLE public."Service"
  DROP COLUMN IF EXISTS "isPricePending",
  DROP COLUMN IF EXISTS "pricingMode",
  DROP COLUMN IF EXISTS "cluster";
