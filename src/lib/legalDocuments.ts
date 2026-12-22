import { BUSINESS } from './business';

export const CURRENT_TERMS_VERSION = BUSINESS.lastUpdated; // "2026-12-02"
export const CURRENT_PRIVACY_VERSION = BUSINESS.lastUpdated; // "2026-12-02"

export interface LegalDocumentPayload {
  id: 'TERMS' | 'PRIVACY';
  version: string;
  title: string;
  lastUpdated: string;
  paragraphs: string[];
}

/**
 * Authoritative legal content synchronized verbatim with
 * `src/app/(legal)/terms/page.tsx` and `src/app/(legal)/privacy/page.tsx`.
 */
export function getApprovedLegalDocuments(): {
  terms: LegalDocumentPayload;
  privacy: LegalDocumentPayload;
} {
  return {
    terms: {
      id: 'TERMS',
      version: CURRENT_TERMS_VERSION,
      title: 'Terms of Service',
      lastUpdated: BUSINESS.lastUpdated,
      paragraphs: [
        `Last updated: ${BUSINESS.lastUpdated}. These terms govern your use of the ${BUSINESS.brand} website and Android app. By creating an account or making a booking you agree to them.`,
        `What ${BUSINESS.brand} is: ${BUSINESS.brand} is an online marketplace that connects customers with independent service professionals for home and lifestyle services, booked by the hour. The professionals are independent providers, not our employees. We verify them before they are listed, but the service itself is performed by the professional.`,
        'Accounts: You must be at least 18 years old and give accurate information. You are responsible for activity on your account. Keep access to your phone or email secure. We may suspend accounts involved in fraud, abuse, or breach of these terms.',
        "Bookings and pricing: The price shown before you confirm includes the professional's hourly rate for the chosen duration, a platform fee, and applicable taxes, less any coupon or wallet credit.",
        'Bookings are paid online when you book. A booking is sent to the professional only after payment succeeds. The professional may accept or decline it; if declined, you receive a full refund.',
        'Payments: Online payments are processed securely by Razorpay (UPI, cards, net banking and wallets). Cancellations and refunds follow our Refund & Cancellation Policy.',
        'Conduct: Treat professionals and customers with respect; harassment or unsafe behaviour leads to removal. Do not arrange to take bookings off the platform to avoid fees. Reviews must be honest and about a real booking.',
        'Disputes: If something goes wrong with a booking, contact us through the contact page. We will review the booking record and chat history and work towards a fair resolution, including a refund where appropriate.',
        'Liability: To the extent permitted by law, our liability for any claim relating to a booking is limited to the amount you paid for that booking. We are not liable for indirect or consequential losses.',
        `Governing law: These terms are governed by the laws of India. Courts at ${BUSINESS.jurisdiction} have exclusive jurisdiction.`,
        `Contact: ${BUSINESS.legalName}, ${BUSINESS.address}. Email: ${BUSINESS.supportEmail}. Phone: ${BUSINESS.supportPhone}.`,
      ],
    },
    privacy: {
      id: 'PRIVACY',
      version: CURRENT_PRIVACY_VERSION,
      title: 'Privacy Policy',
      lastUpdated: BUSINESS.lastUpdated,
      paragraphs: [
        `Last updated: ${BUSINESS.lastUpdated}. This policy explains what personal data we collect when you use the ${BUSINESS.brand} website and Android app, why we collect it, and the choices you have. It is published under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.`,
        'Account details: Your mobile number or email address, and your name. Service professionals also provide a bio, experience, languages spoken and service area.',
        "Addresses and location: The service addresses you save, including their map coordinates, so we can show professionals who serve your area and so the professional can reach you. We read your device's location only when you tap \"Use my current location\" while adding an address.",
        'Professionals’ live location: While a professional has a job marked "On the way" and keeps the job page open, their device location is shared with that job’s customer so they can follow the arrival on a map. Sharing stops, and the stored position is cleared, when the professional marks themselves as arrived. Professionals also save a work location and travel distance.',
        'Bookings: The services you book, dates and times, prices, coupons, cancellations, reviews and ratings, and chat messages exchanged with the professional about a booking.',
        'Payments: Payments are processed by Razorpay. We receive and store the payment and refund reference IDs and amounts, and your in-app wallet balance. We never see or store your card number, CVV, UPI PIN or net-banking password.',
        'Technical data: A login session token that keeps you signed in. We do not use advertising or third-party analytics trackers.',
        'How we use it: To create and secure your account and sign you in with a one-time password; to match you with professionals, fulfil bookings and send booking updates; to process payments, refunds, wallet credits and professional payouts; to handle support requests, disputes and fraud prevention; and to meet legal, tax and accounting obligations.',
        "Who we share it with: The professional you book sees your name, the booking details and the service address. Customers see a professional's public profile, ratings and reviews. Razorpay Software Pvt. Ltd. processes payments and refunds under its own privacy policy. Infrastructure providers store data on our behalf. OpenStreetMap serves map images and address searches. Government or law-enforcement authorities where required by law. We do not sell your personal data.",
        'Retention: We keep your data while your account is active. When you delete your account we erase or anonymise your personal data within 30 days, except booking and payment records that we must keep for up to 8 years under Indian tax and accounting law.',
        'Your rights: You can access and correct your profile in the app, and you can ask us for a copy of your data, a correction, or its erasure via our account deletion page.',
        'Security: All traffic is encrypted with HTTPS, sessions are signed, and access to personal data is restricted to staff who need it to run the service.',
        `Children: ${BUSINESS.brand} is meant for users aged 18 and over. We do not knowingly collect data from children.`,
        `Grievance officer: ${BUSINESS.grievanceOfficer}, ${BUSINESS.legalName}, ${BUSINESS.address}. Email: ${BUSINESS.supportEmail}. We acknowledge grievances within 48 hours and resolve them within 30 days.`,
      ],
    },
  };
}
