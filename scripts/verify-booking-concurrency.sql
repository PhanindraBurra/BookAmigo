-- Read-only/integration verification script. Do not run against production.
-- Execute in a disposable development transaction with two concurrent sessions.
-- The RPC must serialize overlapping slots and return one success plus one
-- SLOT_UNAVAILABLE, while the idempotency key must return the same booking.

BEGIN;
SELECT public.bookamigo_create_booking(
  p_customer_id := '<customer-id>',
  p_service_id := '<service-id>',
  p_agent_id := '<agent-profile-id>',
  p_address_id := '<address-id>',
  p_scheduled_at := '2026-12-20T10:00:00+05:30',
  p_duration_mins := 60,
  p_notes := 'concurrency-test',
  p_idempotency_key := 'concurrency-test-key-001'
);
SELECT count(*) AS idempotent_rows
FROM public."Booking"
WHERE "customerId" = '<customer-id>' AND "idempotencyKey" = 'concurrency-test-key-001';
ROLLBACK;

-- Run the same booking call from two separate sessions at the same time.
-- Expected: exactly one booking and one SLOT_UNAVAILABLE response.
-- Also verify lifecycle conflicts serialize and reject stale transitions.
