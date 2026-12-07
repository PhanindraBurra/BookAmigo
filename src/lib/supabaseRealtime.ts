import { getPublicEnv, getServerEnv } from './env';

export function bookingRealtimeChannel(bookingId: string): string {
  return `booking:${bookingId}`;
}

export type BookingRealtimeEvent =
  | 'chat.message'
  | 'booking.status_changed'
  | 'booking.rescheduled';

/**
 * Broadcasts an authorized booking event to Supabase Realtime channel `booking:<id>`.
 * Fails gracefully when Realtime keys are not configured.
 */
export async function broadcastBookingEvent(params: {
  bookingId: string;
  event: BookingRealtimeEvent;
  payload: Record<string, unknown>;
}): Promise<{ ok: boolean; reason?: 'PROVIDER_UNAVAILABLE' | 'SEND_FAILED' }> {
  const baseUrl = getPublicEnv().NEXT_PUBLIC_SUPABASE_URL;
  const srv = getServerEnv();
  const serviceKey = srv.SUPABASE_SECRET_KEY || srv.SUPABASE_SERVICE_ROLE_KEY;

  if (!baseUrl || !serviceKey) {
    return { ok: false, reason: 'PROVIDER_UNAVAILABLE' };
  }

  try {
    const res = await fetch(`${baseUrl}/realtime/v1/api/broadcast`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${serviceKey}`,
        apikey: serviceKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        messages: [
          {
            topic: bookingRealtimeChannel(params.bookingId),
            event: params.event,
            payload: params.payload,
          },
        ],
      }),
    });

    if (!res.ok) {
      return { ok: false, reason: 'SEND_FAILED' };
    }
    return { ok: true };
  } catch {
    return { ok: false, reason: 'SEND_FAILED' };
  }
}
