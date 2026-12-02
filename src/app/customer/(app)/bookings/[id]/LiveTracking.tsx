"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { TrackingMap } from "@/components/map";
import { distanceKm, formatKm, type LatLng } from "@/lib/geo";
import { getLiveTracking } from "./actions";

const POLL_MS = 10_000;

type Live = { lat: number; lng: number; at: string } | null;

export function LiveTracking({
  bookingId,
  destination,
  agentName,
  initial,
}: {
  bookingId: string;
  destination: LatLng;
  agentName: string;
  initial: Live;
}) {
  const router = useRouter();
  const [live, setLive] = useState<Live>(initial);
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const timer = setInterval(async () => {
      setNow(Date.now());
      const res = await getLiveTracking(bookingId).catch(() => null);
      if (!res) return;
      if (res.status !== "ON_THE_WAY") {
        clearInterval(timer);
        router.refresh();
        return;
      }
      setLive(res.live);
    }, POLL_MS);
    return () => clearInterval(timer);
  }, [bookingId, router]);

  const agent = live ? { lat: live.lat, lng: live.lng } : null;
  const secondsAgo = live ? Math.max(0, Math.round((now - new Date(live.at).getTime()) / 1000)) : 0;

  return (
    <section className="flex flex-col gap-2">
      <h2 className="font-semibold text-slate-900">{agentName} is on the way</h2>
      <TrackingMap destination={destination} agent={agent} />
      <p className="text-xs text-slate-500">
        {agent
          ? `${formatKm(distanceKm(agent, destination))} away (straight line) · updated ${
              secondsAgo < 60 ? `${secondsAgo}s` : `${Math.round(secondsAgo / 60)} min`
            } ago`
          : "Waiting for the professional's live location…"}
      </p>
    </section>
  );
}
