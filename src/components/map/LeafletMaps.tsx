"use client";

import "leaflet/dist/leaflet.css";
import { useEffect } from "react";
import L from "leaflet";
import { Circle, MapContainer, Marker, TileLayer, useMap, useMapEvents } from "react-leaflet";
import type { LatLng } from "@/lib/geo";

// Leaflet touches `window` at import time, so this module is only ever loaded
// through the ssr:false wrappers in ./index.tsx.

const TILE_URL = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png";
const ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors';

export const DEFAULT_CENTER: LatLng = { lat: 12.9716, lng: 77.5946 }; // Bengaluru

// CSS-only pins: Leaflet's default marker images don't resolve through the
// bundler, and a colour per role reads better anyway.
function pin(color: string, label?: string) {
  return L.divIcon({
    className: "",
    iconSize: [28, 28],
    iconAnchor: [14, 28],
    html: `<div style="width:28px;height:28px;border-radius:50% 50% 50% 0;transform:rotate(-45deg);background:${color};border:3px solid #fff;box-shadow:0 1px 4px rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center"><span style="transform:rotate(45deg);color:#fff;font:600 11px sans-serif">${label ?? ""}</span></div>`,
  });
}
const PIN_PLACE = pin("#0d9488");
const PIN_AGENT = pin("#f59e0b");

// Follows the chosen point, zooming in to street level (never out) so the pin
// can be fine-tuned.
function Recenter({ to }: { to: LatLng }) {
  const map = useMap();
  useEffect(() => {
    map.setView([to.lat, to.lng], Math.max(map.getZoom(), 16));
  }, [map, to.lat, to.lng]);
  return null;
}

function ClickToMove({ onChange }: { onChange: (p: LatLng) => void }) {
  useMapEvents({ click: (e) => onChange({ lat: e.latlng.lat, lng: e.latlng.lng }) });
  return null;
}

export function PickerMap({
  value,
  onChange,
  radiusKm,
}: {
  value: LatLng | null;
  onChange: (p: LatLng) => void;
  radiusKm?: number;
}) {
  const center = value ?? DEFAULT_CENTER;
  return (
    <MapContainer
      center={[center.lat, center.lng]}
      zoom={value ? 15 : 11}
      scrollWheelZoom={false}
      className="h-64 w-full rounded-lg"
    >
      <TileLayer url={TILE_URL} attribution={ATTRIBUTION} />
      <ClickToMove onChange={onChange} />
      {value && (
        <>
          <Recenter to={value} />
          <Marker
            position={[value.lat, value.lng]}
            icon={PIN_PLACE}
            draggable
            eventHandlers={{
              dragend: (e) => {
                const p = (e.target as L.Marker).getLatLng();
                onChange({ lat: p.lat, lng: p.lng });
              },
            }}
          />
          {radiusKm ? (
            <Circle
              center={[value.lat, value.lng]}
              radius={radiusKm * 1000}
              pathOptions={{ color: "#0d9488", weight: 1, fillOpacity: 0.08 }}
            />
          ) : null}
        </>
      )}
    </MapContainer>
  );
}

function FitBoth({ a, b }: { a: LatLng; b: LatLng | null }) {
  const map = useMap();
  useEffect(() => {
    if (b) map.fitBounds(L.latLngBounds([a.lat, a.lng], [b.lat, b.lng]), { padding: [40, 40], maxZoom: 16 });
    else map.setView([a.lat, a.lng], 15);
  }, [map, a.lat, a.lng, b?.lat, b?.lng, b]);
  return null;
}

export function TrackingMap({ destination, agent }: { destination: LatLng; agent: LatLng | null }) {
  return (
    <MapContainer
      center={[destination.lat, destination.lng]}
      zoom={14}
      scrollWheelZoom={false}
      className="h-64 w-full rounded-lg"
    >
      <TileLayer url={TILE_URL} attribution={ATTRIBUTION} />
      <FitBoth a={destination} b={agent} />
      <Marker position={[destination.lat, destination.lng]} icon={PIN_PLACE} />
      {agent && <Marker position={[agent.lat, agent.lng]} icon={PIN_AGENT} />}
    </MapContainer>
  );
}
