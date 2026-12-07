"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { confirmPayment, isBookingPaid, reportCheckoutProblem, startPayment } from "./actions";
import { openRazorpayCheckout } from "@/lib/razorpayCheckout";
import { formatRs } from "@/lib/money";

export function PayNowButton({ bookingId, amount }: { bookingId: string; amount: number }) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [error, setError] = useState<string | null>(null);

  function pay() {
    setError(null);
    startTransition(async () => {
      const res = await startPayment(bookingId);
      if (!res.ok) {
        setError(res.error);
        router.refresh();
        return;
      }
      const outcome = "payment_cancelled";
      try {
        const result = await openRazorpayCheckout({
          orderId: res.orderId,
          key: "",
          amountPaise: 0,
          currency: "INR",
          name: "BookAmigo",
          description: `Booking #${bookingId.slice(-8).toUpperCase()}`,
        });
        if (result.status === "UNAVAILABLE") {
          setError(result.message);
          await reportCheckoutProblem(bookingId, result.message).catch(() => {});
          return router.refresh();
        }
      } catch (err) {
        const message = err instanceof Error ? err.message : "Payment could not be started.";
        setError(message);
        await reportCheckoutProblem(bookingId, message).catch(() => {});
        return router.refresh();
      }
      router.replace(`/customer/bookings/${bookingId}?result=${outcome}`);
      router.refresh();
    });
  }

  return (
    <div className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm">
      <p className="mb-3 text-amber-800">
        Payment pending. Your booking is sent to the professional once payment is complete.
      </p>
      {error && <p className="mb-2 text-xs text-rose-700">{error}</p>}
      <button
        onClick={pay}
        disabled={pending}
        className="w-full rounded-lg bg-teal-600 px-4 py-2.5 font-semibold text-white transition hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Opening payment..." : `Pay ${formatRs(amount)}`}
      </button>
    </div>
  );
}
