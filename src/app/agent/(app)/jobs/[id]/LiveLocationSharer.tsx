"use client";

import { useEffect, useRef, useState } from "react";
import { Radio } from "lucide-react";
import { reportLiveLocation } from "../actions";

const MIN_SEND_INTERVAL_MS = 10_000;

// Shares the agent's position with the customer while this job is ON_THE_WAY.
// Web pages can't track in the background, so sharing runs only while this
// page stays open on the agent's phone.
export function LiveLocationSharer({ bookingId }: { bookingId: string }) {
  const [state, setState] = useState<"starting" | "sharing" | "denied" | "unavailable">("starting");
  const lastSent = useRef(0);

  useEffect(() => {
    if (!navigator.geolocation) {
      queueMicrotask(() => setState("unavailable"));
      return;
    }
    const watchId = navigator.geolocation.watchPosition(
      (pos) => {
        setState("sharing");
        const now = Date.now();
        if (now - lastSent.current < MIN_SEND_INTERVAL_MS) return;
        lastSent.current = now;
        reportLiveLocation(bookingId, pos.coords.latitude, pos.coords.longitude)
          .then((res) => {
            if (!res.ok && "stop" in res && res.stop) navigator.geolocation.clearWatch(watchId);
          })
          .catch(() => {});
      },
      (err) => setState(err.code === err.PERMISSION_DENIED ? "denied" : "unavailable"),
      { enableHighAccuracy: true, maximumAge: 5_000, timeout: 30_000 }
    );
    return () => navigator.geolocation.clearWatch(watchId);
  }, [bookingId]);

  const text = {
    starting: "Starting live location…",
    sharing: "Sharing your live location with the customer. Keep this page open until you arrive.",
    denied: "Location permission is off, so the customer can't see you on the map. Allow location for this app to share it.",
    unavailable: "Couldn't get your location. The customer won't see you on the map until it's available.",
  }[state];

  return (
    <div
      className={`flex items-start gap-2 rounded-xl border p-3 text-sm ${
        state === "sharing" ? "border-teal-200 bg-teal-50 text-teal-800" : "border-amber-200 bg-amber-50 text-amber-800"
      }`}
    >
      <Radio className={`mt-0.5 h-4 w-4 shrink-0 ${state === "sharing" ? "animate-pulse" : ""}`} />
      <span>{text}</span>
    </div>
  );
}
