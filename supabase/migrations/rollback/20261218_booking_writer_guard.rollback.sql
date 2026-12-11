DROP TRIGGER IF EXISTS bookamigo_booking_writer_guard ON public."Booking";
DROP FUNCTION IF EXISTS public.bookamigo_booking_writer_guard();
DROP TRIGGER IF EXISTS bookamigo_weekly_writer_lock ON public."AgentWeeklyHour";
DROP TRIGGER IF EXISTS bookamigo_break_writer_lock ON public."AgentBreak";
DROP TRIGGER IF EXISTS bookamigo_timeoff_writer_lock ON public."AgentTimeOff";
DROP FUNCTION IF EXISTS public.bookamigo_schedule_writer_lock();
DROP FUNCTION IF EXISTS public.bookamigo_wallet_summary(text);
DROP FUNCTION IF EXISTS public.bookamigo_payout_summary(text);
DROP FUNCTION IF EXISTS public.bookamigo_emit_chat_notification(text,text);
