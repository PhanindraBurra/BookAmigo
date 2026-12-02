"use client";

import { useState } from "react";
import { LocateFixed, Search } from "lucide-react";
import { PickerMap } from "@/components/map";
import type { GeocodeResult, LatLng } from "@/lib/geo";

// Pick a point by searching an address, using the device's location, or
// dragging/tapping the pin. Writes the point to hidden `latitude`/`longitude`
// inputs for the surrounding <form>, and reports the looked-up address so the
// form can prefill its text fields.
export function LocationPicker({
  initial,
  radiusKm,
  onAddress,
  onChange,
}: {
  initial?: LatLng | null;
  radiusKm?: number;
  onAddress?: (a: GeocodeResult) => void;
  onChange?: (p: LatLng) => void;
}) {
  const [point, setPoint] = useState<LatLng | null>(initial ?? null);
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<GeocodeResult[]>([]);
  const [busy, setBusy] = useState<null | "search" | "locate">(null);
  const [message, setMessage] = useState<string | null>(null);

  async function geocode(params: string) {
    const res = await fetch(`/api/geocode?${params}`);
    const data = (await res.json()) as { results?: GeocodeResult[]; error?: string };
    if (!res.ok) throw new Error(data.error ?? "Address lookup failed");
    return data.results ?? [];
  }

  function move(p: LatLng, lookup = true) {
    setPoint(p);
    onChange?.(p);
    if (lookup && onAddress) {
      geocode(`lat=${p.lat}&lng=${p.lng}`)
        .then((r) => r[0] && onAddress(r[0]))
        .catch(() => {});
    }
  }

  async function search() {
    if (query.trim().length < 3) return;
    setBusy("search");
    setMessage(null);
    try {
      const r = await geocode(`q=${encodeURIComponent(query)}`);
      setResults(r);
      if (r.length === 0) setMessage("No matches. Try a landmark or area name, then drag the pin to the exact spot.");
    } catch (e) {
      setMessage(e instanceof Error ? e.message : "Search failed");
    } finally {
      setBusy(null);
    }
  }

  function choose(r: GeocodeResult) {
    setResults([]);
    move({ lat: r.lat, lng: r.lng }, false);
    onAddress?.(r);
  }

  function locate() {
    if (!navigator.geolocation) {
      setMessage("Location isn't available on this device.");
      return;
    }
    setBusy("locate");
    setMessage(null);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setBusy(null);
        move({ lat: pos.coords.latitude, lng: pos.coords.longitude });
      },
      (err) => {
        setBusy(null);
        setMessage(
          err.code === err.PERMISSION_DENIED
            ? "Location permission was denied. Search for the address or tap the map instead."
            : "Couldn't get your location. Search for the address or tap the map instead."
        );
      },
      { enableHighAccuracy: true, timeout: 15000 }
    );
  }

  return (
    <div className="flex flex-col gap-2">
      <div className="flex gap-2">
        <input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") {
              e.preventDefault();
              search();
            }
          }}
          placeholder="Search area, street or landmark"
          className="min-w-0 flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <button
          type="button"
          onClick={search}
          disabled={busy !== null}
          aria-label="Search address"
          className="rounded-lg border border-slate-300 px-3 text-slate-600 disabled:opacity-50"
        >
          <Search className="h-4 w-4" />
        </button>
      </div>

      {results.length > 0 && (
        <ul className="overflow-hidden rounded-lg border border-slate-200 bg-white text-sm">
          {results.map((r) => (
            <li key={`${r.lat},${r.lng}`}>
              <button
                type="button"
                onClick={() => choose(r)}
                className="w-full border-b border-slate-100 px-3 py-2 text-left text-slate-700 last:border-0 hover:bg-teal-50"
              >
                {r.label}
              </button>
            </li>
          ))}
        </ul>
      )}

      <button
        type="button"
        onClick={locate}
        disabled={busy !== null}
        className="flex items-center justify-center gap-1.5 rounded-lg border border-teal-600 px-3 py-2 text-sm font-medium text-teal-700 hover:bg-teal-50 disabled:opacity-50"
      >
        <LocateFixed className="h-4 w-4" />
        {busy === "locate" ? "Finding you..." : "Use my current location"}
      </button>

      {message && <p className="text-xs text-amber-700">{message}</p>}

      <PickerMap value={point} onChange={(p) => move(p)} radiusKm={radiusKm} />
      <p className="text-xs text-slate-400">
        {point ? "Drag the pin or tap the map to fine-tune the exact spot." : "Tap the map to drop a pin."}
      </p>

      <input type="hidden" name="latitude" value={point?.lat ?? ""} />
      <input type="hidden" name="longitude" value={point?.lng ?? ""} />
    </div>
  );
}
