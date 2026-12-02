"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { formatRs } from "@/lib/money";
import { cancelBooking } from "./actions";

export function CancelButton({ bookingId, fee: initialFee, paid }: { bookingId: string; fee: number; paid: boolean }) {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  // The fee the customer is confirming; the server refuses a higher one.
  const [fee, setFee] = useState(initialFee);
  const [pending, startTransition] = useTransition();
  const [error, setError] = useState<string | null>(null);

  if (!open) {
    return (
      <button
        onClick={() => setOpen(true)}
        className="w-full rounded-lg border border-rose-200 px-4 py-2.5 text-sm font-medium text-rose-600 hover:bg-rose-50"
      >
        Cancel booking
      </button>
    );
  }

  return (
    <div className="rounded-xl border border-rose-200 bg-rose-50 p-3">
      <p className="mb-2 text-xs text-rose-700">
        {fee > 0
          ? `A cancellation fee of ${formatRs(fee)} applies. The rest of what you paid is refunded.`
          : paid
          ? "Free cancellation. You get a full refund."
          : "Free cancellation."}
      </p>
      <input
        value={reason}
        onChange={(e) => setReason(e.target.value)}
        placeholder="Reason for cancelling"
        className="mb-2 w-full rounded-lg border border-rose-200 px-3 py-2 text-sm outline-none"
      />
      {error && (
        <p role="alert" className="mb-2 text-xs text-rose-700">
          {error}
        </p>
      )}
      <div className="flex gap-2">
        <button
          onClick={() => setOpen(false)}
          className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          Never mind
        </button>
        <button
          disabled={pending || !reason.trim()}
          onClick={() =>
            startTransition(async () => {
              const res = await cancelBooking(bookingId, reason, fee);
              if (res.ok) return router.refresh();
              setError(res.error ?? "Could not cancel.");
              if ("fee" in res && typeof res.fee === "number") setFee(res.fee);
            })
          }
          className="flex-1 rounded-lg bg-rose-600 px-3 py-2 text-sm font-medium text-white disabled:opacity-60"
        >
          {pending ? "Cancelling..." : "Confirm cancel"}
        </button>
      </div>
    </div>
  );
}
