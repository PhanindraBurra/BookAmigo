"use client";

import { useState } from "react";
import { overrideBookingStatus } from "./actions";

const STATUSES = [
  "PENDING_PAYMENT",
  "AWAITING_AGENT",
  "ACCEPTED",
  "ON_THE_WAY",
  "ARRIVED",
  "IN_PROGRESS",
  "COMPLETED",
  "REJECTED",
  "CANCELLED",
  "DISPUTED",
  "REFUND_PENDING",
  "REFUNDED",
];

export function OverrideForm({ bookingId, currentStatus }: { bookingId: string; currentStatus: string }) {
  const [open, setOpen] = useState(false);

  if (!open) {
    return (
      <button onClick={() => setOpen(true)} className="text-xs font-medium text-teal-600 hover:underline">
        Override
      </button>
    );
  }

  return (
    <form
      action={overrideBookingStatus.bind(null, bookingId)}
      className="flex flex-col gap-1.5"
      onSubmit={() => setOpen(false)}
    >
      <select name="status" defaultValue={currentStatus} className="rounded border border-slate-300 px-1.5 py-1 text-xs">
        {STATUSES.map((s) => (
          <option key={s} value={s}>
            {s}
          </option>
        ))}
      </select>
      <input name="reason" required placeholder="Reason (audit note)" className="rounded border border-slate-300 px-1.5 py-1 text-xs" />
      <div className="flex gap-1">
        <button type="submit" className="rounded bg-slate-900 px-2 py-1 text-xs text-white">
          Apply
        </button>
        <button type="button" onClick={() => setOpen(false)} className="rounded border border-slate-300 px-2 py-1 text-xs">
          Cancel
        </button>
      </div>
    </form>
  );
}
