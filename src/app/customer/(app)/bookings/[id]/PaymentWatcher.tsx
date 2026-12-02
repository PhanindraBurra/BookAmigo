"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { isBookingPaid } from "./actions";

const POLL_MS = 4000;
const GIVE_UP_MS = 3 * 60_000;

// Shown while a booking's payment isn't confirmed yet (e.g. "Payment
// received, confirming..." or the customer closed Razorpay after paying in a
// UPI app). Refreshes the page as soon as the payment is confirmed, so the
// customer sees "Booking confirmed" without reloading.
export function PaymentWatcher({ bookingId }: { bookingId: string }) {
  const router = useRouter();

  useEffect(() => {
    const started = Date.now();
    const timer = setInterval(async () => {
      if (Date.now() - started > GIVE_UP_MS) return clearInterval(timer);
      if (await isBookingPaid(bookingId).catch(() => false)) {
        clearInterval(timer);
        router.refresh();
      }
    }, POLL_MS);
    return () => clearInterval(timer);
  }, [bookingId, router]);

  return null;
}
