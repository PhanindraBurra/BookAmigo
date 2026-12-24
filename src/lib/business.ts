export const BUSINESS_INFO = {
  name: 'BookAmigo',
  tagline: 'Your City. Your Home. Your Amigo.',
  primaryCity: 'Rajahmundry',
  state: 'Andhra Pradesh',
  country: 'India',
  currency: 'INR',
  timezone: 'Asia/Kolkata',
  supportEmail: 'bookamigo.Support@gmail.com',
} as const;

export const BUSINESS = {
  ...BUSINESS_INFO,
  brand: 'BookAmigo',
  legalName: 'SAAWIKA TECHNOLOGIES PRIVATE LIMITED',
  city: 'Rajahmundry',
  phone: '7989322332',
  supportPhone: '7989322332',
  supportHours: '9:00 AM – 8:00 PM IST',
  email: 'bookamigo.Support@gmail.com',
  address: '1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296',
  grievanceOfficer: 'Amarnath Padala',
  grievanceEmail: 'Padalaamar@gmail.com',
  jurisdiction: 'Andhra Pradesh, India',
  lastUpdated: '2027-01-01',
  effectiveDateLabel: '1 January 2027',
  platformFeeRate: 0.15,
  providerCommissionRate: 0,
  settlementDay: 'Saturday',
  refundInitiationHours: 48,
  grievanceAckHours: 48,
  grievanceResolution: 'one month',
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
