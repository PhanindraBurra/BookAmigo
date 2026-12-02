import type { Metadata } from "next";
import Link from "next/link";
import { BUSINESS } from "@/lib/business";

export const metadata: Metadata = { title: "Terms of Service — BookAmigo" };

export default function TermsPage() {
  return (
    <>
      <h1>Terms of Service</h1>
      <p className="text-xs text-slate-400">Last updated: {BUSINESS.lastUpdated}</p>

      <p>
        These terms govern your use of the {BUSINESS.brand} website and Android app.
        By creating an account or making a booking you agree to them.
      </p>

      <h2>What {BUSINESS.brand} is</h2>
      <p>
        {BUSINESS.brand} is an online marketplace that connects customers with independent service professionals for
        home and lifestyle services, booked by the hour. The professionals are independent providers, not our
        employees. We verify them before they are listed, but the service itself is performed by the professional.
      </p>

      <h2>Accounts</h2>
      <ul>
        <li>You must be at least 18 years old and give accurate information.</li>
        <li>You are responsible for activity on your account. Keep access to your phone or email secure.</li>
        <li>We may suspend accounts involved in fraud, abuse, or breach of these terms.</li>
      </ul>

      <h2>Bookings and pricing</h2>
      <ul>
        <li>
          The price shown before you confirm includes the professional&rsquo;s hourly rate for the chosen duration, a
          platform fee, and applicable taxes, less any coupon or wallet credit.
        </li>
        <li>
          Bookings are paid online when you book. A booking is sent to the professional only after payment
          succeeds. The professional may accept or decline it; if declined, you receive a full refund.
        </li>
      </ul>

      <h2>Payments</h2>
      <p>
        Online payments are processed securely by Razorpay (UPI, cards, net banking and wallets). Cancellations and
        refunds follow our <Link href="/refund-policy">Refund &amp; Cancellation Policy</Link>.
      </p>

      <h2>Conduct</h2>
      <ul>
        <li>Treat professionals and customers with respect; harassment or unsafe behaviour leads to removal.</li>
        <li>Do not arrange to take bookings off the platform to avoid fees.</li>
        <li>Reviews must be honest and about a real booking.</li>
      </ul>

      <h2>Disputes</h2>
      <p>
        If something goes wrong with a booking, contact us through the <Link href="/contact">contact page</Link>. We
        will review the booking record and chat history and work towards a fair resolution, including a refund where
        appropriate.
      </p>

      <h2>Liability</h2>
      <p>
        To the extent permitted by law, our liability for any claim relating to a booking is limited to the amount you
        paid for that booking. We are not liable for indirect or consequential losses.
      </p>

      <h2>Governing law</h2>
      <p>
        These terms are governed by the laws of India. Courts at {BUSINESS.jurisdiction} have exclusive jurisdiction.
      </p>

      <h2>Contact</h2>
      <p>
        {BUSINESS.legalName}, {BUSINESS.address}. Email: {BUSINESS.supportEmail}. Phone: {BUSINESS.supportPhone}.
      </p>
    </>
  );
}
