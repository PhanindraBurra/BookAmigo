"use client";

import { useState, useTransition } from "react";
import { LocationPicker } from "@/components/map/LocationPicker";
import type { LatLng } from "@/lib/geo";
import { updateBaseLocation } from "./actions";

const RADIUS_OPTIONS = [3, 5, 10, 15, 20, 30];

export function BaseLocationForm({ initial, radiusKm }: { initial: LatLng | null; radiusKm: number }) {
  const [radius, setRadius] = useState(radiusKm);
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [pending, startTransition] = useTransition();

  function submit(formData: FormData) {
    setMessage(null);
    startTransition(async () => {
      const res = await updateBaseLocation(
        String(formData.get("latitude") ?? initial?.lat ?? 0),
        Number(formData.get("longitude") ?? initial?.lng ?? 0),
        radius
      );
      setMessage(res.ok ? { ok: true, text: "Saved." } : { ok: false, text: res.error });
    });
  }

  return (
    <form action={submit} className="flex flex-col gap-3">
      <p className="text-sm text-slate-500">
        Customers see you only if their address is within your travel distance of this point.
      </p>
      <LocationPicker initial={initial} radiusKm={radius} />
      <label className="flex items-center gap-2 text-sm text-slate-700">
        I travel up to
        <select
          name="serviceRadiusKm"
          value={radius}
          onChange={(e) => setRadius(Number(e.target.value))}
          className="rounded-lg border border-slate-300 px-2 py-1.5 text-sm"
        >
          {RADIUS_OPTIONS.map((km) => (
            <option key={km} value={km}>
              {km} km
            </option>
          ))}
        </select>
      </label>
      {message && <p className={`text-xs ${message.ok ? "text-teal-700" : "text-rose-600"}`}>{message.text}</p>}
      <button
        disabled={pending}
        className="self-start rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Saving..." : "Save location"}
      </button>
    </form>
  );
}
