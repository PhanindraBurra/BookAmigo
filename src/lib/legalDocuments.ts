import { BUSINESS } from './business';

export const CURRENT_TERMS_VERSION = BUSINESS.lastUpdated; // "2027-01-01"
export const CURRENT_PRIVACY_VERSION = BUSINESS.lastUpdated; // "2027-01-01"

export interface LegalDocumentPayload {
  id: 'TERMS' | 'PRIVACY';
  version: string;
  title: string;
  lastUpdated: string;
  paragraphs: string[];
}

export function getCustomerTermsDocument(): LegalDocumentPayload {
  return {
    id: 'TERMS',
    version: CURRENT_TERMS_VERSION,
    title: 'Customer Terms & Conditions',
    lastUpdated: BUSINESS.lastUpdated,
    paragraphs: [
      `Operated by: ${BUSINESS.legalName}. Effective Date: ${BUSINESS.effectiveDateLabel}. Registered Office: ${BUSINESS.address}. You must accept these Terms & Conditions through the acceptance checkbox before registering or placing a booking.`,
      '1. About BookAmigo: BookAmigo is an online service-booking platform operated by SAAWIKA TECHNOLOGIES PRIVATE LIMITED connecting customers with independent service providers for home cleaning, plumbing, electrical work, appliance repair and other listed services. Unless expressly stated otherwise, actual services are performed by independent service providers and not directly by BookAmigo.',
      '2. Account Registration: Provide accurate, complete information and a valid mobile number. Keep login credentials and OTPs confidential. Do not impersonate another person. Notify BookAmigo of unauthorised access; accounts involved in fraud, abuse or prohibited activity may be restricted or suspended.',
      '3. Booking and Service Assignment: Select services and an available slot; bookings are subject to availability and confirmation. If an assigned provider cancels or becomes unavailable, BookAmigo may assign another available provider. If BookAmigo cannot arrange the booked service or an acceptable replacement, it will cancel the booking and refund the full amount paid, including the platform fee.',
      '4. Service Pricing and Platform Fees: Service prices are shown before confirmation. A customer-facing platform fee of 15% is calculated on the service price only, excluding spare parts, materials and taxes. Applicable tax on the platform fee is shown separately at checkout. Additional work, spare parts or materials require informing the customer and obtaining approval before extra charges are imposed.',
      '5. Payments: Pay the checkout total online via Razorpay (UPI, debit/credit cards, net banking) at the time of booking. Cash on Delivery is not available. Verified customer payments are held safely in the BookAmigo Admin escrow wallet until service completion, then automatically split (15% platform fee retained by BookAmigo, full service fee credited to the service provider). Do not make duplicate payments or share banking credentials/OTPs with providers. Report payment failures or disputes via official support.',
      '6. Cancellation and Rescheduling: Review the linked Cancellation and Refund Policy before confirming a booking. If customer cancellation charges apply, similar charges will be borne by BookAmigo when it unilaterally cancels a confirmed booking. Statutory consumer rights are unaffected.',
      '7. Refund Policy: Approved refunds are initiated within 48 hours, generally to the original payment method where supported. Actual credit time depends on the bank, payment gateway or payment method.',
      '8–9. Responsibilities: Customers must provide accurate details, reasonable access, safety disclosures, respectful conduct and authorised payments. Providers must perform work with reasonable care and skill, respect property, obtain approval for extra work and follow safety laws.',
      '10. Service Quality, Property Damage and Complaints: Inspect completed work and report concerns with photos, videos or receipts through official support. Existing damage, normal wear and concealed defects may be considered. Any warranty or rework commitment applies only where expressly offered.',
      '11. Additional Services and Off-Platform Transactions: Additional work must be recorded as an amendment or separate BookAmigo booking with prior customer approval. Separate arrangements made and paid directly outside BookAmigo are off-platform transactions; BookAmigo is not responsible for pricing, payment disputes, workmanship or damage from such separate off-platform arrangements, subject to applicable law.',
      '12–15. Safety, Privacy, Reviews & Suspension: Unlawful use, harassment, fake reviews, manipulation or unauthorised off-platform solicitation are prohibited. Personal information is handled under our Privacy Policy. Accounts may be suspended for repeated violations, fraud or misuse.',
      '16–19. Availability, Liability, Changes & Governing Law: BookAmigo is not automatically liable for independent provider acts, without excluding liability for its own negligence, fraud, wilful misconduct or statutory consumer rights. Terms are governed by the laws of India with jurisdiction of competent courts in Andhra Pradesh.',
      `20. Grievance Redressal & Customer Support: ${BUSINESS.legalName} · Support Email: ${BUSINESS.supportEmail} · Phone: ${BUSINESS.supportPhone} · Grievance Officer: ${BUSINESS.grievanceOfficer} (${BUSINESS.grievanceEmail}) · Address: ${BUSINESS.address}. Complaints are acknowledged within 48 hours with a tracking reference and redressed within one month of receipt.`,
    ],
  };
}

/**
 * Authoritative legal documents for Service Provider onboarding (Screens 03/05).
 * Synchronized with `BookAmigo_Service_Provider_Terms.docx` and `src/app/(legal)/privacy/page.tsx`.
 */
export function getApprovedLegalDocuments(): {
  terms: LegalDocumentPayload;
  privacy: LegalDocumentPayload;
} {
  return {
    terms: {
      id: 'TERMS',
      version: CURRENT_TERMS_VERSION,
      title: 'Service Provider Terms & Conditions',
      lastUpdated: BUSINESS.lastUpdated,
      paragraphs: [
        `Operated by: ${BUSINESS.legalName}. Effective Date: ${BUSINESS.effectiveDateLabel}. Registered Office: ${BUSINESS.address}. You must accept these Terms & Conditions through the acceptance checkbox before completing provider registration or accepting bookings.`,
        '1. About BookAmigo: BookAmigo is an online service-booking platform operated by SAAWIKA TECHNOLOGIES PRIVATE LIMITED connecting customers with independent service providers for cleaning, plumbing, electrical work, appliance repair and other listed services.',
        '2. Service Provider Registration: Submit accurate personal, business, identity, address, bank/UPI, photo and qualification details. Documents must be genuine and valid. Notify BookAmigo of changes. Approval does not guarantee minimum bookings or income. Never share credentials or allow unauthorised persons to use your account.',
        '3. Independent Service Provider Relationship: Providers use BookAmigo as independent service providers — not employees, partners, joint venturers or agents. Providers remain responsible for applicable taxes, licences, registrations and statutory obligations.',
        '4. Booking Assignment and Acceptance: Review category, location, time and scope before accepting. Attend confirmed bookings on time and promptly notify BookAmigo if unable to attend. Repeated cancellations, unjustified refusals or no-shows may result in restrictions.',
        '5. Service Standards and Responsibilities: Perform services with reasonable care, skill and diligence; arrive within the confirmed slot; perform only booked or separately approved work; use safe tools; follow safety standards; protect customer property; and report incidents promptly.',
        '6. Pricing and Additional Charges: Follow BookAmigo pricing. Never increase agreed prices independently. Additional work, spare parts or materials must be disclosed and approved by the customer through BookAmigo before starting. Do not demand unauthorised tips or cash payments.',
        '7. Platform Fee, Commission and Deductions: BookAmigo currently charges its platform fee to customers and does not deduct any commission from provider payouts (0% provider commission). Any future provider commission or fee must be disclosed and agreed in advance. Only agreed fees, statutory taxes, verified provider-related refunds/reversals or genuine overpayment recoveries may adjust payouts.',
        '8. Provider Payments and Weekly Settlements: Customer online payments are processed securely through authorised payment gateways such as Razorpay. Eligible completed bookings are settled every Saturday via the provider’s registered bank account or UPI details. Disputed amounts may be temporarily held with notice of reason and review date; undisputed amounts remain payable in the normal weekly settlement.',
        '9–10. Cancellations, No-Shows, Property Damage & Complaints: Do not cancel accepted bookings without valid reason or ask customers to cancel to arrange direct work. Report pre-existing damage before starting and report accidental damage immediately. Cooperate with investigations.',
        '11. Additional Services and Off-Platform Transactions: Do not divert customers to personal phone numbers, private accounts or off-platform arrangements to avoid BookAmigo bookings or fees. Additional work must be amended/booked through BookAmigo with customer approval. Violations may result in warnings, suspension or removal.',
        '12. Customer Information and Confidentiality: Use customer contact details and addresses solely to perform accepted BookAmigo bookings. Never sell, share, retain or use customer data to solicit private bookings. Confidentiality continues after leaving the platform.',
        '13–17. Safety, Tools, Reviews, Verification & Suspension: Harassment, theft, fraud, impairment, fake completion records, unauthorised helpers, review manipulation or false documents are prohibited and may lead to warnings, restriction, suspension or termination.',
        '18–20. Liability, Changes & Governing Law: Providers remain responsible for their own service performance, conduct and legal compliance, without excluding BookAmigo’s own negligence, fraud, wilful misconduct or non-excludable legal obligations. Governed by the laws of India with jurisdiction of competent courts in Andhra Pradesh.',
        `21. Provider Support & Grievance Redressal: ${BUSINESS.legalName} · Support Email: ${BUSINESS.supportEmail} · Phone: ${BUSINESS.supportPhone} · Grievance Officer: ${BUSINESS.grievanceOfficer} (${BUSINESS.grievanceEmail}) · Address: ${BUSINESS.address}. Complaints are acknowledged within 48 hours with a reference number and aimed to be resolved within one month.`,
      ],
    },
    privacy: {
      id: 'PRIVACY',
      version: CURRENT_PRIVACY_VERSION,
      title: 'Privacy Policy',
      lastUpdated: BUSINESS.lastUpdated,
      paragraphs: [
        `Operated by: ${BUSINESS.legalName}. Effective Date: ${BUSINESS.effectiveDateLabel}. This policy explains what personal data we collect when you use the ${BUSINESS.brand} website and mobile apps, why we collect it, and your rights under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.`,
        'Account details: Your mobile number or email address, and your name. Service professionals also provide a bio, experience, languages spoken, service area, bank/UPI settlement details and verification documents.',
        'Addresses and location: Service addresses and map coordinates are used to match nearby professionals and fulfil bookings. Professionals’ live location is shared with an active job’s customer while en route and stops once service finishes or is marked arrived.',
        'Bookings and chat: Services booked, dates and times, prices, approved additional work, cancellations, reviews, ratings and chat messages exchanged about a booking.',
        'Payments: Payments are processed by Razorpay. We receive and store payment and refund reference IDs and amounts, and never see or store card numbers, CVVs, UPI PINs or net-banking passwords.',
        'Who we share it with: Assigned professionals see booking details and the service address; customers see a provider’s public profile, ratings and reviews. Razorpay processes payments, and infrastructure providers store data on our behalf. We do not sell personal data.',
        'Retention and rights: Data is retained while your account is active. Upon account deletion, personal data is erased or anonymised within 30 days, except booking and payment records retained up to 8 years under Indian tax and accounting law.',
        'Security: All traffic uses HTTPS, sessions are signed, tokens are stored in encrypted device storage (Android Keystore / iOS Keychain), and access is restricted to authorised personnel.',
        `Grievance Officer: ${BUSINESS.grievanceOfficer} · ${BUSINESS.legalName}, ${BUSINESS.address} · Grievance Email: ${BUSINESS.grievanceEmail} · Support: ${BUSINESS.supportEmail} / ${BUSINESS.supportPhone}. We acknowledge grievances within 48 hours and redress them within one month.`,
      ],
    },
  };
}
