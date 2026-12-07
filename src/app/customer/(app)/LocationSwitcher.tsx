"use client";

import Link from "next/link";
import { useTransition } from "react";
import { MapPin } from "lucide-react";
import { setNearAddress } from "./locationActions";

export type LocationOption = { id: string; label: string; city: string };

// Header control for which saved address listings are matched against.
export function LocationSwitcher({ options, currentId }: { options: LocationOption[]; currentId: string | null }) {
  const [pending, startTransition] = useTransition();

  if (options.length === 0) {
    return (
      <Link href="/customer/profile" className="flex items-center gap-1 text-sm text-teal-700">
        <MapPin className="h-4 w-4" /> Add address
      </Link>
    );
  }

  return (
    <label className="flex min-w-0 items-center gap-1 text-sm text-slate-600">
      <MapPin className="h-4 w-4 shrink-0 text-teal-600" />
      <span className="sr-only">Show professionals near</span>
      <select
        value={currentId ?? ""}
        disabled={pending}
        onChange={(e) => {
          const id = e.target.value;
          startTransition(async () => { await setNearAddress(id); });
        }}
        className="min-w-0 max-w-[10rem] truncate bg-transparent py-1 outline-none disabled:opacity-50"
      >
        {options.map((o) => (
          <option key={o.id} value={o.id}>
            {o.label} · {o.city}
          </option>
        ))}
      </select>
    </label>
  );
}
