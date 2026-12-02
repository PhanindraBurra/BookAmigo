import { z } from 'zod';
import { isValidCoordinates } from './geo';

export const addressInputSchema = z.object({
  label: z.string().min(1).max(40),
  line1: z.string().min(3).max(200),
  landmark: z.string().max(120).optional(),
  city: z.string().min(2).max(80),
  pincode: z.string().regex(/^\d{6}$/, 'Pincode must be 6 digits'),
  lat: z.number().optional(),
  lng: z.number().optional(),
  isDefault: z.boolean().optional(),
});

export type AddressInput = z.infer<typeof addressInputSchema>;

export function validateAddressInput(input: unknown): AddressInput {
  const parsed = addressInputSchema.parse(input);
  if (parsed.lat !== undefined && parsed.lng !== undefined) {
    if (!isValidCoordinates(parsed.lat, parsed.lng)) {
      throw new Error('Invalid address coordinates.');
    }
  }
  return parsed;
}

export function formatAddress(addr: {
  line1: string;
  landmark?: string | null;
  city: string;
  pincode: string;
}): string {
  return [addr.line1, addr.landmark, addr.city, addr.pincode].filter(Boolean).join(', ');
}
