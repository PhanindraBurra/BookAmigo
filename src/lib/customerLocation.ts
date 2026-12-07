import { isValidCoordinates } from './geo';

export interface CustomerLocation {
  city: string;
  locality?: string;
  lat: number;
  lng: number;
  current?: { lat: number; lng: number; label?: string } | null;
}

export function validateCustomerLocation(loc: CustomerLocation): CustomerLocation {
  if (!loc.city || loc.city.trim().length < 2) {
    throw new Error('City is required.');
  }
  if (!isValidCoordinates(loc.lat, loc.lng)) {
    throw new Error('Invalid coordinates.');
  }
  return {
    city: loc.city.trim(),
    locality: loc.locality?.trim(),
    lat: loc.lat,
    lng: loc.lng,
  };
}

export async function getCustomerLocation(): Promise<CustomerLocation | null> {
  return null;
}
