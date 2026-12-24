import type { Metadata } from "next";
import Link from "next/link";
import { BUSINESS } from "@/lib/business";

export const metadata: Metadata = { title: "Privacy Policy — BookAmigo" };

export default function PrivacyPage() {
  return (
    <>
      <h1>Privacy Policy</h1>
      <p className="text-xs text-slate-400">
        Operated by {BUSINESS.legalName} &middot; Effective Date: {BUSINESS.effectiveDateLabel}
      </p>

      <p>
        This policy explains
        what personal data we collect when you use the {BUSINESS.brand} website and Android app, why we collect it, and
        the choices you have. It is published under the Information Technology Act, 2000 and the Digital Personal Data
        Protection Act, 2023.
      </p>

      <h2>Data we collect</h2>
      <ul>
        <li>
          <strong>Account details:</strong> your mobile number or email address, and your name. Service professionals
          also provide a bio, experience, languages spoken and service area.
        </li>
        <li>
          <strong>Addresses and location:</strong> the service addresses you save, including their map coordinates,
          so we can show professionals who serve your area and so the professional can reach you. We read your
          device&rsquo;s location only when you tap &ldquo;Use my current location&rdquo; while adding an address.
        </li>
        <li>
          <strong>Professionals&rsquo; live location:</strong> while a professional has a job marked &ldquo;On the
          way&rdquo; and keeps the job page open, their device location is shared with that job&rsquo;s customer so
          they can follow the arrival on a map. Sharing stops, and the stored position is cleared, when the
          professional marks themselves as arrived. Professionals also save a work location and travel distance.
        </li>
        <li>
          <strong>Bookings:</strong> the services you book, dates and times, prices, coupons, cancellations, reviews and
          ratings, and chat messages exchanged with the professional about a booking.
        </li>
        <li>
          <strong>Payments:</strong> payments are processed by Razorpay. We receive and store the payment and refund
          reference IDs and amounts, and your in-app wallet balance. We never see or store your card number, CVV, UPI
          PIN or net-banking password.
        </li>
        <li>
          <strong>Technical data:</strong> a login session cookie that keeps you signed in. We do not use advertising
          or third-party analytics trackers.
        </li>
      </ul>

      <h2>How we use it</h2>
      <ul>
        <li>To create and secure your account and sign you in with a one-time password.</li>
        <li>To match you with professionals, fulfil bookings and send booking updates.</li>
        <li>To process payments, refunds, wallet credits and professional payouts.</li>
        <li>To handle support requests, disputes and fraud prevention.</li>
        <li>To meet legal, tax and accounting obligations.</li>
      </ul>

      <h2>Who we share it with</h2>
      <ul>
        <li>
          <strong>The professional you book</strong> sees your name, the booking details and the service address.
          Customers see a professional&rsquo;s public profile, ratings and reviews.
        </li>
        <li>
          <strong>Razorpay Software Pvt. Ltd.</strong>, to process payments and refunds under its own privacy policy.
        </li>
        <li>
          <strong>Hosting and infrastructure providers</strong> that store our data on our behalf.
        </li>
        <li>
          <strong>OpenStreetMap</strong>, which serves the map images and looks up addresses you search for. Address
          searches go through our servers; map images load directly from OpenStreetMap, which sees your IP address.
        </li>
        <li>Government or law-enforcement authorities where required by law.</li>
      </ul>
      <p>We do not sell your personal data.</p>

      <h2>Retention</h2>
      <p>
        We keep your data while your account is active. When you delete your account we erase or anonymise your
        personal data within 30 days, except booking and payment records that we must keep for up to 8 years under
        Indian tax and accounting law.
      </p>

      <h2>Your rights</h2>
      <p>
        You can access and correct your profile in the app, and you can ask us for a copy of your data, a correction, or
        its erasure. To delete your account, follow the steps on our{" "}
        <Link href="/delete-account">account deletion page</Link>.
      </p>

      <h2>Security</h2>
      <p>
        All traffic is encrypted with HTTPS, sessions are signed, and access to personal data is restricted to staff
        who need it to run the service.
      </p>

      <h2>Children</h2>
      <p>{BUSINESS.brand} is meant for users aged 18 and over. We do not knowingly collect data from children.</p>

      <h2>Grievance officer</h2>
      <p>
        {BUSINESS.grievanceOfficer}
        <br />
        {BUSINESS.legalName}, {BUSINESS.address}
        <br />
        Grievance Email: {BUSINESS.grievanceEmail}
        <br />
        Support Email: {BUSINESS.supportEmail} &middot; Phone: {BUSINESS.supportPhone}
        <br />
        We acknowledge grievances within {BUSINESS.grievanceAckHours} hours with a tracking reference and redress them
        within {BUSINESS.grievanceResolution} of receipt.
      </p>

      <h2>Changes</h2>
      <p>We may update this policy and will change the date above when we do.</p>
    </>
  );
}
