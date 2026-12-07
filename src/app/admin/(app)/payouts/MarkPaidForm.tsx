"use client";

import { useState, useTransition } from "react";
import { markPayoutPaid } from "./actions";

export function MarkPaidForm({ agentId, amount }: { agentId: string; amount: number }) {
  const [error, setError] = useState<string | null>(null);
  const [pending, startTransition] = useTransition();

  function submit(formData: FormData) {
    setError(null);
    startTransition(async () => {
      const res = await markPayoutPaid(formData);
      if (!res.ok) setError(res.error);
    });
  }

  return (
    <form action={submit} className="flex flex-col gap-1">
      <input type="hidden" name="agentId" value={agentId} />
      <input type="hidden" name="expectedAmount" value={amount} />
      <div className="flex gap-1.5">
        <input
          name="reference"
          required
          placeholder="Transaction ref (UTR)"
          className="w-40 rounded-lg border border-slate-300 px-2 py-1.5 text-xs outline-none focus:border-teal-500"
        />
        <button
          disabled={pending}
          className="whitespace-nowrap rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white disabled:opacity-60"
        >
          {pending ? "Saving..." : "Mark paid"}
        </button>
      </div>
      {error && <p className="text-xs text-rose-600">{error}</p>}
    </form>
  );
}
