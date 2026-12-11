DROP TRIGGER IF EXISTS bookamigo_booking_writer_guard ON public."Booking";
DROP FUNCTION IF EXISTS public.bookamigo_booking_writer_guard();
DROP FUNCTION IF EXISTS public.bookamigo_wallet_summary(text);
DROP FUNCTION IF EXISTS public.bookamigo_payout_summary(text);
DROP FUNCTION IF EXISTS public.bookamigo_emit_chat_notification(text,text);
