-- Owner-run disposable development verification. Do not run in production.
-- Session A and Session B must run concurrently.
BEGIN;
SELECT public.bookamigo_create_booking('<customer-a>','<service-id>','<agent-profile-id>','<address-a>', '2026-12-20T10:00:00+05:30', 60, 'fixture-a', 'fixture-key-a');
COMMIT;
BEGIN;
SELECT public.bookamigo_create_booking('<customer-b>','<service-id>','<agent-profile-id>','<address-b>', '2026-12-20T10:30:00+05:30', 60, 'fixture-b', 'fixture-key-b');
COMMIT;
-- Expected: one committed booking and one SLOT_UNAVAILABLE.
-- Repeat fixture-key-a with identical payload: same booking, no duplicate row.
-- Repeat fixture-key-a with changed payload: payload conflict, not new booking.
-- Run bookamigo_copy_schedule concurrently with the overlap calls; shared
-- agent advisory locking must serialize the schedule/booking writers.
-- Cleanup fixtures only after evidence:
-- DELETE FROM public."Booking" WHERE notes IN ('fixture-a','fixture-b');
-- DELETE FROM public."BookingRequestIdempotency" WHERE key IN ('fixture-key-a','fixture-key-b');
