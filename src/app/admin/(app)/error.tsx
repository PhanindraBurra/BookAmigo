"use client";

import { AlertTriangle, RotateCcw } from "lucide-react";

export default function AdminRouteError({ reset }: { error: Error & { digest?: string }; reset: () => void }) {
  return (
    <div className="flex min-h-[50vh] items-center justify-center px-6 py-12">
      <div className="w-full max-w-md rounded-3xl border border-[#EDE4D3] bg-white p-8 text-center shadow-[0_18px_50px_rgba(11,23,57,0.08)]">
        <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-[#FFF2C7] text-[#9B6A00]">
          <AlertTriangle aria-hidden="true" className="h-5 w-5" />
        </span>
        <h1 className="mt-5 text-xl font-semibold text-[#0B1739]">This workspace section is unavailable</h1>
        <p className="mt-2 text-sm leading-6 text-slate-500">The section could not load its current data. Your administrator session is unchanged.</p>
        <button type="button" onClick={() => reset()} className="mt-6 inline-flex items-center gap-2 rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#132352]">
          <RotateCcw aria-hidden="true" className="h-4 w-4" /> Try again
        </button>
      </div>
    </div>
  );
}
