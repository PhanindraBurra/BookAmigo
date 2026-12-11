"use client";

import { useState, useTransition } from "react";
export type PayoutDetails = { upiId?: string | null; bankAccount?: string | null; bankIfsc?: string | null; bankName?: string | null };
import { updatePayoutDetails } from "./actions";

const INPUT = "rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500";

export function PayoutDetailsForm({ initial }: { initial: PayoutDetails }) {
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [pending, startTransition] = useTransition();

  function submit(formData: FormData) {
    setMessage(null);
    startTransition(async () => {
      const res = await updatePayoutDetails(
        String(formData.get("upiId") ?? "").trim() || String(formData.get("accountNumber") ?? "").trim(),
        String(formData.get("ifsc") ?? "")
      );
      setMessage(res.ok ? { ok: true, text: "Saved." } : { ok: false, text: res.error });
    });
  }

  return (
    <form action={submit} className="flex flex-col gap-3">
      <p className="text-sm text-slate-500">
        Your earnings from online bookings are sent here. Add a UPI ID, a bank account, or both (UPI is used first).
      </p>
      <input name="upiId" defaultValue={initial.upiId ?? ""} placeholder="UPI ID (e.g. name@okaxis)" className={INPUT} />
      <p className="text-xs font-medium uppercase text-slate-400">Bank account</p>
      <input
        name="accountName"
        defaultValue={initial.bankName ?? ""}
        placeholder="Account holder name"
        className={INPUT}
      />
      <div className="grid grid-cols-2 gap-2">
        <input
          name="accountNumber"
          inputMode="numeric"
          defaultValue={initial.bankAccount ?? ""}
          placeholder="Account number"
          className={INPUT}
        />
        <input
          name="confirmAccountNumber"
          inputMode="numeric"
          defaultValue={initial.bankAccount ?? ""}
          placeholder="Re-enter account number"
          className={INPUT}
        />
      </div>
      <input
        name="ifsc"
        defaultValue={initial.bankIfsc ?? ""}
        placeholder="IFSC code (e.g. SBIN0001234)"
        className={`${INPUT} uppercase`}
      />
      {message && <p className={`text-xs ${message.ok ? "text-teal-700" : "text-rose-600"}`}>{message.text}</p>}
      <button
        disabled={pending}
        className="self-start rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Saving..." : "Save payout details"}
      </button>
    </form>
  );
}
