"use client";

import dynamic from "next/dynamic";

// Client-only entry points for the Leaflet maps (Leaflet needs `window`).
const placeholder = () => <div className="h-64 w-full animate-pulse rounded-lg bg-slate-100" />;

export const PickerMap = dynamic(() => import("./LeafletMaps").then((m) => m.PickerMap), {
  ssr: false,
  loading: placeholder,
});

export const TrackingMap = dynamic(() => import("./LeafletMaps").then((m) => m.TrackingMap), {
  ssr: false,
  loading: placeholder,
});
