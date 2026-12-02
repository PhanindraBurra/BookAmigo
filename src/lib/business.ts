export const BUSINESS_INFO = {
  name: 'BookAmigo',
  tagline: 'Your City. Your Home. Your Amigo.',
  primaryCity: 'Rajahmundry',
  state: 'Andhra Pradesh',
  country: 'India',
  currency: 'INR',
  timezone: 'Asia/Kolkata',
  supportEmail: 'support@bookamigo.in',
} as const;

export const BUSINESS = {
  ...BUSINESS_INFO,
  legalName: 'BookAmigo Home Services',
  city: 'Rajahmundry',
  phone: '+91-0000000000',
  email: 'support@bookamigo.in',
  address: 'Rajahmundry, Andhra Pradesh, India',
} as const;

/**
 * Unresolved business rules (e.g. commission %, cancellation fee, tax rate)
 * must be explicitly configured and approved by the owner before use.
 */
export function requireConfiguredPolicy<T>(value: T | undefined, policyName: string): T {
  if (value === undefined || value === null) {
    throw new Error(`Business policy "${policyName}" is not configured or approved.`);
  }
  return value;
}
