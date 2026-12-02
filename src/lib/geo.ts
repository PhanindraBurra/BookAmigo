export interface Coordinates {
  lat: number;
  lng: number;
}

export type LatLng = Coordinates;

export interface GeocodeResult {
  lat: number;
  lng: number;
  label: string;
  city?: string;
  pincode?: string;
}

export const RAJAHMUNDRY_CENTER: Coordinates = {
  lat: 17.0005,
  lng: 81.804,
};

export const RAJAHMUNDRY_LOCALITIES = [
  'Danavaipeta',
  'T. Nagar',
  'Prakash Nagar',
  'Aryapuram',
  'Morampudi',
  'Bommuru',
  'Diwancheruvu',
  'Lalacheruvu',
  'Kambala Cheruvu',
] as const;

export function isValidCoordinates(lat: number, lng: number): boolean {
  return (
    Number.isFinite(lat) &&
    Number.isFinite(lng) &&
    lat >= -90 &&
    lat <= 90 &&
    lng >= -180 &&
    lng <= 180
  );
}

export function haversineDistanceKm(a: Coordinates, b: Coordinates): number {
  if (!isValidCoordinates(a.lat, a.lng) || !isValidCoordinates(b.lat, b.lng)) {
    throw new Error('Invalid coordinates provided.');
  }
  const R = 6371;
  const dLat = ((b.lat - a.lat) * Math.PI) / 180;
  const dLng = ((b.lng - a.lng) * Math.PI) / 180;
  const sinLat = Math.sin(dLat / 2);
  const sinLng = Math.sin(dLng / 2);
  const h =
    sinLat * sinLat +
    Math.cos((a.lat * Math.PI) / 180) *
      Math.cos((b.lat * Math.PI) / 180) *
      sinLng *
      sinLng;
  return 2 * R * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}
