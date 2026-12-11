-- Owner-run disposable development verification. Never run in production.
-- First select an eligible service/professional and two approved development
-- customers. Confirm the interval has no existing active booking.
-- Session A and Session B must run concurrently in separate SQL sessions.
BEGIN;
SELECT public.bookamigo_create_booking('<customer-a>','<service-id>','<agent-profile-id>','<address-a>', '2026-12-20T10:00:00+05:30', 60, 'bookamigo-fixture-a', 'bookamigo-fixture-a-key');
COMMIT;
BEGIN;
SELECT public.bookamigo_create_booking('<customer-b>','<service-id>','<agent-profile-id>','<address-b>', '2026-12-20T10:30:00+05:30', 60, 'bookamigo-fixture-b', 'bookamigo-fixture-b-key');
COMMIT;
-- Expected: one committed booking and one SLOT_UNAVAILABLE.
-- Then replay fixture-a with the identical payload: same booking, no duplicate.
-- Replay fixture-a with a changed payload: must be rejected as a key/payload
-- conflict, not create a second booking. Record the actual error code.
-- In a third session, run bookamigo_copy_schedule against the same professional
-- while the booking sessions run; the shared agent lock must serialize writers.
-- Capture output first. Cleanup is explicit and exact-match only:
-- BEGIN;
-- DELETE FROM public."BookingRequestIdempotency"
-- WHERE key IN ('bookamigo-fixture-a-key','bookamigo-fixture-b-key');
-- DELETE FROM public."Booking"
-- WHERE notes IN ('bookamigo-fixture-a','bookamigo-fixture-b');
-- COMMIT;
