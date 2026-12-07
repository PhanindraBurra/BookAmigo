"use client";

import { useState, useTransition } from "react";
import { Check } from "lucide-react";
import { LocationPicker } from "@/components/map/LocationPicker";
import { saveAddress } from "./actions";

export type EditableAddress = {
  id: string;
  label: string;
  houseNo: string;
  line1: string;
  landmark: string | null;
  city: string;
  contactName: string;
  contactPhone: string;
  latitude: number;
  longitude: number;
};

const INPUT = "rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500";

// Add a new address (initial unset) or edit one. Used on the profile page and
// inline on the booking page, so a customer can fix an address mid-booking.
export function AddressForm({
  initial,
  defaults,
  onDone,
  submitLabel = "Save address",
}: {
  initial?: EditableAddress;
  defaults: { contactName: string; contactPhone: string };
  onDone: (savedId: string | null) => void;
  submitLabel?: string;
}) {
  const isHome = !initial || initial.label === "Home";
  const [labelChoice, setLabelChoice] = useState<"Home" | "Other">(isHome ? "Home" : "Other");
  const [line1, setLine1] = useState(initial?.line1 ?? "");
  const [city, setCity] = useState(initial?.city ?? "");
  const [error, setError] = useState<string | null>(null);
  const [pending, startTransition] = useTransition();

  function submit(formData: FormData) {
    setError(null);
    startTransition(async () => {
      const res = await saveAddress(initial?.id ?? "", {
        label: String(formData.get("label") ?? "Home"),
        line1,
        city,
        pincode: String(formData.get("pincode") ?? "533101"),
        landmark: String(formData.get("landmark") ?? "") || undefined,
      });
      if (!res.ok) {
        setError(res.error);
        return;
      }
      onDone(initial?.id ?? null);
    });
  }

  return (
    <form action={submit} className="flex flex-col gap-2">
      <LocationPicker
        initial={initial ? { lat: initial.latitude, lng: initial.longitude } : null}
        onAddress={(a) => {
          if (a.city) setLine1(a.city);
          if (a.city) setCity(a.city);
        }}
      />
      <input
        name="houseNo"
        required
        defaultValue={initial?.houseNo ?? ""}
        placeholder="House / flat number *"
        className={INPUT}
      />
      <input
        name="line1"
        required
        value={line1}
        onChange={(e) => setLine1(e.target.value)}
        placeholder="Street or building *"
        className={INPUT}
      />
      <div className="grid grid-cols-2 gap-2">
        <input name="landmark" defaultValue={initial?.landmark ?? ""} placeholder="Landmark (optional)" className={INPUT} />
        <input
          name="city"
          required
          value={city}
          onChange={(e) => setCity(e.target.value)}
          placeholder="City *"
          className={INPUT}
        />
      </div>
      <div className="grid grid-cols-2 gap-2">
        <input
          name="contactName"
          required
          defaultValue={initial?.contactName || defaults.contactName}
          placeholder="Contact name *"
          className={INPUT}
        />
        <input
          name="contactPhone"
          required
          inputMode="tel"
          defaultValue={initial?.contactPhone || defaults.contactPhone}
          placeholder="Contact mobile *"
          className={INPUT}
        />
      </div>

      <fieldset className="flex flex-col gap-1.5">
        <legend className="mb-1 text-xs font-medium text-slate-600">Save as</legend>
        <div className="flex gap-2">
          {(["Home", "Other"] as const).map((choice) => (
            <label
              key={choice}
              className={`flex cursor-pointer items-center gap-1 rounded-lg border px-4 py-1.5 text-sm ${
                labelChoice === choice
                  ? "border-gold-500 bg-gold-50 font-semibold text-teal-700"
                  : "border-slate-300 text-slate-600"
              }`}
            >
              <input
                type="radio"
                name="label"
                value={choice}
                checked={labelChoice === choice}
                onChange={() => setLabelChoice(choice)}
                className="sr-only"
              />
              {labelChoice === choice && <Check className="h-3.5 w-3.5" aria-hidden />}
              {choice}
            </label>
          ))}
        </div>
        {labelChoice === "Other" && (
          <input
            name="otherLabel"
            defaultValue={isHome ? "" : initial?.label}
            placeholder="Name this address (e.g. Office, Mom's place)"
            className={INPUT}
          />
        )}
      </fieldset>

      {error && (
        <p role="alert" className="text-xs text-rose-600">
          {error}
        </p>
      )}
      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => onDone(null)}
          className="rounded-lg border border-slate-300 px-4 py-2 text-sm text-slate-600"
        >
          Cancel
        </button>
        <button
          disabled={pending}
          className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
        >
          {pending ? "Saving..." : submitLabel}
        </button>
      </div>
    </form>
  );
}
