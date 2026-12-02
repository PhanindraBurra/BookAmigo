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
  brand: 'BookAmigo',
  legalName: 'BookAmigo Home Services',
  city: 'Rajahmundry',
  phone: '+91-0000000000',
  supportPhone: '+91-0000000000',
  supportHours: '9:00 AM – 8:00 PM IST',
  email: 'support@bookamigo.in',
  address: 'Rajahmundry, Andhra Pradesh, India',
  grievanceOfficer: 'Grievance Officer, BookAmigo Home Services',
  jurisdiction: 'Rajahmundry, Andhra Pradesh, India',
  lastUpdated: '2026-12-02',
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
