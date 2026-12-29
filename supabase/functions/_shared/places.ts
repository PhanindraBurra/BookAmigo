export interface PlaceSuggestion {
  placeId: string;
  title: string;
  subtitle: string;
  fullAddress: string;
  line1: string;
  landmark: string;
  city: string;
  pincode: string;
  lat: number;
  lng: number;
}

const CURATED_RAJAHMUNDRY_PLACES: PlaceSuggestion[] = [
  {
    placeId: "rjy_devi_chowk",
    title: "Devi Chowk",
    subtitle: "Innespeta, Rajahmundry, Andhra Pradesh 533101",
    fullAddress: "Devi Chowk, Innespeta, Rajahmundry, Andhra Pradesh 533101",
    line1: "Devi Chowk, Main Road",
    landmark: "Near Devi Chowk Circle",
    city: "Rajahmundry",
    pincode: "533101",
    lat: 17.0046,
    lng: 81.7787,
  },
  {
    placeId: "rjy_danavaipeta",
    title: "Danavaipeta",
    subtitle: "Rajahmundry, Andhra Pradesh 533103",
    fullAddress: "Danavaipeta, Rajahmundry, Andhra Pradesh 533103",
    line1: "Danavaipeta 4th Line",
    landmark: "Near Kambala Park",
    city: "Rajahmundry",
    pincode: "533103",
    lat: 17.0067,
    lng: 81.7876,
  },
  {
    placeId: "rjy_kambala_park",
    title: "Kambala Park",
    subtitle: "Danavaipeta, Rajahmundry, Andhra Pradesh 533103",
    fullAddress: "Kambala Park Road, Danavaipeta, Rajahmundry, Andhra Pradesh 533103",
    line1: "Kambala Park Road",
    landmark: "Opposite Kambala Park",
    city: "Rajahmundry",
    pincode: "533103",
    lat: 17.0061,
    lng: 81.7892,
  },
  {
    placeId: "rjy_kotipalli",
    title: "Kotipalli Bus Stand",
    subtitle: "Gokavaram / T Nagar, Rajahmundry 533101",
    fullAddress: "Kotipalli Bus Stand, T Nagar, Rajahmundry, Andhra Pradesh 533101",
    line1: "Kotipalli Bus Stand Road",
    landmark: "Near Kotipalli Bus Stand",
    city: "Rajahmundry",
    pincode: "533101",
    lat: 17.0028,
    lng: 81.7764,
  },
  {
    placeId: "rjy_gokavaram",
    title: "Gokavaram Bus Stand",
    subtitle: "Rajahmundry, Andhra Pradesh 533101",
    fullAddress: "Gokavaram Bus Stand, Rajahmundry, Andhra Pradesh 533101",
    line1: "Gokavaram Bus Stand Road",
    landmark: "Near Gokavaram Bus Stand",
    city: "Rajahmundry",
    pincode: "533101",
    lat: 17.0085,
    lng: 81.7755,
  },
  {
    placeId: "rjy_prakasam_nagar",
    title: "Prakasam Nagar",
    subtitle: "Rajahmundry, Andhra Pradesh 533103",
    fullAddress: "Prakasam Nagar, Rajahmundry, Andhra Pradesh 533103",
    line1: "Prakasam Nagar Main Road",
    landmark: "Near Venkateswara Swamy Temple",
    city: "Rajahmundry",
    pincode: "533103",
    lat: 17.0112,
    lng: 81.7924,
  },
  {
    placeId: "rjy_tilak_road",
    title: "Tilak Road",
    subtitle: "Rajahmundry, Andhra Pradesh 533103",
    fullAddress: "Tilak Road, Rajahmundry, Andhra Pradesh 533103",
    line1: "Tilak Road",
    landmark: "Near Jampeta",
    city: "Rajahmundry",
    pincode: "533103",
    lat: 17.0091,
    lng: 81.7842,
  },
  {
    placeId: "rjy_morampudi",
    title: "Morampudi Junction",
    subtitle: "NH-16 Bypass, Rajahmundry 533107",
    fullAddress: "Morampudi Junction, Rajahmundry, Andhra Pradesh 533107",
    line1: "Morampudi Junction",
    landmark: "NH-16 Morampudi Flyover",
    city: "Rajahmundry",
    pincode: "533107",
    lat: 16.9935,
    lng: 81.8058,
  },
  {
    placeId: "rjy_ava_road",
    title: "AVA Road",
    subtitle: "Aryapuram / Kambala Cheruvu, Rajahmundry 533101",
    fullAddress: "AVA Road, Rajahmundry, Andhra Pradesh 533101",
    line1: "AVA Road",
    landmark: "Near Kambala Cheruvu",
    city: "Rajahmundry",
    pincode: "533101",
    lat: 17.0132,
    lng: 81.7834,
  },
  {
    placeId: "rjy_lalacheruvu",
    title: "Lalacheruvu",
    subtitle: "Rajahmundry, Andhra Pradesh 533106",
    fullAddress: "Lalacheruvu Junction, Rajahmundry, Andhra Pradesh 533106",
    line1: "Lalacheruvu Main Road",
    landmark: "Near Lalacheruvu Park",
    city: "Rajahmundry",
    pincode: "533106",
    lat: 17.0185,
    lng: 81.8045,
  },
  {
    placeId: "rjy_railway_station",
    title: "Rajamahendravaram Railway Station",
    subtitle: "Station Road, Rajahmundry 533101",
    fullAddress: "Rajamahendravaram Railway Station, Station Road, Rajahmundry 533101",
    line1: "Station Road",
    landmark: "Near Main Railway Station",
    city: "Rajahmundry",
    pincode: "533101",
    lat: 16.9854,
    lng: 81.7846,
  },
  {
    placeId: "rjy_diwancheruvu",
    title: "Diwancheruvu",
    subtitle: "Rajanagaram Road, East Godavari 533296",
    fullAddress: "Diwancheruvu, East Godavari, Andhra Pradesh 533296",
    line1: "Diwancheruvu Main Road",
    landmark: "Near Aryapuram Bank Road",
    city: "Rajahmundry",
    pincode: "533296",
    lat: 17.0432,
    lng: 81.8351,
  },
];

function extractCityAndPincode(addr: Record<string, unknown> | undefined) {
  const city = String(
    addr?.city ?? addr?.town ?? addr?.village ?? addr?.city_district ?? addr?.state_district ?? "Rajahmundry",
  ).trim() || "Rajahmundry";
  const rawPin = String(addr?.postcode ?? "").replace(/\D/g, "");
  const pincode = rawPin.length === 6 ? rawPin : "533101";
  return { city, pincode };
}

function formatNominatimItem(item: Record<string, unknown>): PlaceSuggestion | null {
  const lat = Number(item.lat);
  const lng = Number(item.lon);
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return null;
  const addr = (item.address && typeof item.address === "object" ? item.address : undefined) as Record<string, unknown> | undefined;
  const displayName = String(item.display_name ?? "").trim();
  const named = String(item.name ?? addr?.road ?? addr?.suburb ?? addr?.neighbourhood ?? displayName.split(",")[0] ?? "").trim();
  const lineParts = [
    addr?.house_number,
    addr?.road,
    addr?.neighbourhood ?? addr?.suburb ?? addr?.residential,
  ]
    .map((v) => (typeof v === "string" ? v.trim() : ""))
    .filter(Boolean);
  const line1 = lineParts.join(", ") || named || displayName.split(",").slice(0, 2).join(", ").trim();
  const { city, pincode } = extractCityAndPincode(addr);
  const landmarkSource = String(addr?.suburb ?? addr?.neighbourhood ?? addr?.county ?? "").trim();
  const subtitleParts = [addr?.suburb ?? addr?.neighbourhood, city, addr?.state, pincode].filter((v) => typeof v === "string" && v.trim());
  return {
    placeId: `osm_${String(item.place_id ?? `${lat.toFixed(5)}_${lng.toFixed(5)}`)}`,
    title: named || line1,
    subtitle: subtitleParts.join(", ") || displayName,
    fullAddress: displayName || `${line1}, ${city} ${pincode}`,
    line1: line1.slice(0, 200),
    landmark: landmarkSource ? `Near ${landmarkSource}`.slice(0, 100) : "",
    city: city.slice(0, 80),
    pincode,
    lat,
    lng,
  };
}

export async function searchCustomerPlaces(queryText: string): Promise<{ suggestions: PlaceSuggestion[] }> {
  const q = queryText.trim();
  if (q.length < 2) return { suggestions: CURATED_RAJAHMUNDRY_PLACES.slice(0, 6) };

  const qLower = q.toLowerCase();
  const curatedMatches = CURATED_RAJAHMUNDRY_PLACES.filter(
    (p) =>
      p.title.toLowerCase().includes(qLower) ||
      p.subtitle.toLowerCase().includes(qLower) ||
      p.line1.toLowerCase().includes(qLower),
  );

  let remoteMatches: PlaceSuggestion[] = [];
  try {
    const url =
      `https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&countrycodes=in&limit=6` +
      `&viewbox=81.65,17.15,81.95,16.85&q=${encodeURIComponent(q)}`;
    const res = await fetch(url, {
      headers: {
        "User-Agent": "BookAmigo-Marketplace/1.0 (https://bookamigo.in)",
        "Accept-Language": "en",
      },
      signal: AbortSignal.timeout(4000),
    });
    if (res.ok) {
      const payload = await res.json();
      if (Array.isArray(payload)) {
        remoteMatches = payload
          .map((item) => formatNominatimItem(item as Record<string, unknown>))
          .filter((item): item is PlaceSuggestion => item !== null);
      }
    }
  } catch {
    // Graceful fallback to curated matches on upstream Nominatim timeout
  }

  const seen = new Set<string>();
  const combined: PlaceSuggestion[] = [];
  for (const item of [...curatedMatches, ...remoteMatches]) {
    const key = `${item.title.toLowerCase()}|${item.city.toLowerCase()}|${item.lat.toFixed(3)}|${item.lng.toFixed(3)}`;
    if (!seen.has(key)) {
      seen.add(key);
      combined.push(item);
    }
    if (combined.length >= 8) break;
  }
  return { suggestions: combined };
}

export async function reverseCustomerPlace(lat: number, lng: number): Promise<PlaceSuggestion> {
  let nearest = CURATED_RAJAHMUNDRY_PLACES[0];
  let bestDist = Number.POSITIVE_INFINITY;
  for (const p of CURATED_RAJAHMUNDRY_PLACES) {
    const d = Math.hypot(p.lat - lat, p.lng - lng);
    if (d < bestDist) {
      bestDist = d;
      nearest = p;
    }
  }
  try {
    const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&lat=${encodeURIComponent(String(lat))}&lon=${encodeURIComponent(String(lng))}`;
    const res = await fetch(url, {
      headers: {
        "User-Agent": "BookAmigo-Marketplace/1.0 (https://bookamigo.in)",
        "Accept-Language": "en",
      },
      signal: AbortSignal.timeout(4000),
    });
    if (res.ok) {
      const payload = await res.json() as Record<string, unknown>;
      const parsed = formatNominatimItem({ ...payload, lat, lon: lng });
      if (parsed) return parsed;
    }
  } catch {
    // Fallback below
  }
  if (bestDist < 0.08) {
    return { ...nearest, lat, lng };
  }
  return {
    placeId: `pin_${lat.toFixed(5)}_${lng.toFixed(5)}`,
    title: "Pinned Street Location",
    subtitle: `${lat.toFixed(5)}, ${lng.toFixed(5)}`,
    fullAddress: `Pinned location (${lat.toFixed(5)}, ${lng.toFixed(5)})`,
    line1: "Pinned Street Location",
    landmark: "",
    city: "Rajahmundry",
    pincode: "533101",
    lat,
    lng,
  };
}
