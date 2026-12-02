import type { Metadata } from "next";
import { BUSINESS } from "@/lib/business";

export const metadata: Metadata = { title: "Delete Your Account — BookAmigo" };

export default function DeleteAccountPage() {
  const subject = encodeURIComponent("Delete my BookAmigo account");
  const body = encodeURIComponent(
    "Please delete my BookAmigo account.\n\nRegistered mobile number or email: \nAccount type (customer / professional): "
  );

  return (
    <>
      <h1>Delete your {BUSINESS.brand} account</h1>
      <p>
        You can ask us to delete your {BUSINESS.brand} account and its personal data at any time. This applies to both
        the website and the {BUSINESS.brand} Android app.
      </p>

      <h2>How to request deletion</h2>
      <ol className="mb-3 list-decimal pl-5">
        <li className="mb-1">
          Email{" "}
          <a href={`mailto:${BUSINESS.supportEmail}?subject=${subject}&body=${body}`}>{BUSINESS.supportEmail}</a> from
          your registered email, or mention your registered mobile number, with the subject &ldquo;Delete my BookAmigo
          account&rdquo;.
        </li>
        <li className="mb-1">We confirm the request with a one-time password sent to your registered number or email.</li>
        <li className="mb-1">Your account is deleted within 30 days, and we email you once it is done.</li>
      </ol>
      <p>Please finish or cancel any active bookings first. Unused wallet balance is forfeited on deletion.</p>

      <h2>What is deleted</h2>
      <ul>
        <li>Your name, mobile number, email address and profile photo</li>
        <li>Saved addresses and their map coordinates</li>
        <li>Favourites, notifications and chat messages</li>
        <li>For professionals: profile, bio, services and availability</li>
      </ul>

      <h2>What we keep, and for how long</h2>
      <ul>
        <li>
          Booking, payment, refund and payout records, with personal details removed, for up to 8 years as required by
          Indian tax and accounting law.
        </li>
        <li>Reviews you wrote stay visible, shown without your name.</li>
      </ul>
    </>
  );
}
