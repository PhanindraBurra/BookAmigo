"use client";

import { useState, useTransition } from "react";
import { saveCoupon } from "./actions";

export type CouponFormValues = {
  id: string;
  code: string;
  type: string;
  value: number; // as typed: percent, or rupees
  minOrder: number; // rupees
  maxDiscount: number | null; // rupees
  usageLimit: number | null;
  perCustomerLimit: number | null;
  firstBookingOnly: boolean;
  validFrom: string; // yyyy-mm-dd
  validTo: string;
};

const INPUT = "rounded-lg border border-slate-300 px-3 py-2 text-sm";
const LABEL = "flex flex-col gap-1 text-xs text-slate-500";

export function CouponForm({ initial, onDone }: { initial?: CouponFormValues; onDone?: () => void }) {
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [pending, startTransition] = useTransition();
  const [formKey, setFormKey] = useState(0);

  function submit(formData: FormData) {
    setError(null);
    setSaved(false);
    startTransition(async () => {
      const res = await saveCoupon(initial?.id ?? null, formData);
      if (!res.ok) return setError(res.error);
      setSaved(true);
      if (!initial) setFormKey((k) => k + 1);
      onDone?.();
    });
  }

  return (
    <form key={formKey} action={submit} className="grid gap-2 sm:grid-cols-3">
      <label className={LABEL}>
        Code
        <input name="code" defaultValue={initial?.code} required className={`${INPUT} uppercase`} />
      </label>
      <label className={LABEL}>
        Type
        <select name="type" defaultValue={initial?.type ?? "percentage"} className={INPUT}>
          <option value="percentage">Percentage off</option>
          <option value="fixed">Fixed amount off (Rs)</option>
        </select>
      </label>
      <label className={LABEL}>
        Value (% or Rs)
        <input name="value" type="number" step="any" defaultValue={initial?.value} required className={INPUT} />
      </label>
      <label className={LABEL}>
        Min order (Rs)
        <input name="minOrder" type="number" step="any" defaultValue={initial?.minOrder ?? 0} className={INPUT} />
      </label>
      <label className={LABEL}>
        Max discount (Rs, optional)
        <input name="maxDiscount" type="number" defaultValue={initial?.maxDiscount ?? ""} className={INPUT} />
      </label>
      <label className={LABEL}>
        Total uses (optional)
        <input name="usageLimit" type="number" defaultValue={initial?.usageLimit ?? ""} className={INPUT} />
      </label>
      <label className={LABEL}>
        Uses per customer (optional)
        <input name="perCustomerLimit" type="number" defaultValue={initial?.perCustomerLimit ?? ""} className={INPUT} />
      </label>
      <label className={LABEL}>
        Valid from
        <input name="validFrom" type="date" defaultValue={initial?.validFrom} required className={INPUT} />
      </label>
      <label className={LABEL}>
        Valid to
        <input name="validTo" type="date" defaultValue={initial?.validTo} required className={INPUT} />
      </label>
      <label className="flex items-center gap-2 text-sm text-slate-700 sm:col-span-2">
        <input name="firstBookingOnly" type="checkbox" defaultChecked={initial?.firstBookingOnly} className="h-4 w-4 accent-teal-600" />
        First booking only
      </label>
      <div className="flex items-end justify-end gap-2">
        {onDone && initial && (
          <button type="button" onClick={onDone} className="rounded-lg border border-slate-300 px-4 py-2 text-sm">
            Cancel
          </button>
        )}
        <button disabled={pending} className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white disabled:opacity-60">
          {pending ? "Saving..." : initial ? "Save changes" : "Create"}
        </button>
      </div>
      {error && (
        <p role="alert" className="text-xs text-rose-600 sm:col-span-3">
          {error}
        </p>
      )}
      {saved && !error && !onDone && <p className="text-xs text-teal-700 sm:col-span-3">Saved.</p>}
    </form>
  );
}
