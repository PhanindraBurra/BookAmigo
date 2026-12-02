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
      let outcome = "payment_cancelled";
      try {
        const result = await openRazorpayCheckout(res.checkout, () => isBookingPaid(bookingId));
        if (result.status === "confirmed_by_server") {
          outcome = "confirmed";
        } else if (result.status === "paid") {
          const { razorpay_order_id, razorpay_payment_id, razorpay_signature } = result.response;
          const confirmed = await confirmPayment(razorpay_order_id, razorpay_payment_id, razorpay_signature);
          outcome = confirmed.ok ? "confirmed" : "processing";
        } else if (result.status === "failed") {
          outcome = "payment_failed";
          await reportCheckoutProblem(bookingId, "payment_failed", result.reason).catch(() => {});
        } else {
          await reportCheckoutProblem(bookingId, "payment_cancelled").catch(() => {});
        }
      } catch (err) {
        const message = err instanceof Error ? err.message : "Payment could not be started.";
        setError(message);
        await reportCheckoutProblem(bookingId, "payment_error", message).catch(() => {});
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
