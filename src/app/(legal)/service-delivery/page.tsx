import type { Metadata } from "next";
import Link from "next/link";
import { BUSINESS } from "@/lib/business";

export const metadata: Metadata = { title: "Shipping & Service Delivery Policy — BookAmigo" };

export default function ServiceDeliveryPage() {
  return (
    <>
      <h1>Shipping &amp; Service Delivery Policy</h1>
      <p className="text-xs text-slate-400">Last updated: {BUSINESS.lastUpdated}</p>

      <h2>No physical shipping</h2>
      <p>
        {BUSINESS.brand} is a platform for booking services carried out at your home or chosen address. We do not sell
        or ship physical goods, so no shipping charges or courier delivery apply.
      </p>

      <h2>How a service is delivered</h2>
      <ul>
        <li>You choose a service, a professional, a date, a start time, the number of hours and your address.</li>
        <li>You pay online when you book. The booking is sent to the professional only after the payment succeeds.</li>
        <li>
          The professional accepts the booking in the {BUSINESS.brand} app. You can follow the status (accepted, on
          the way, arrived, in progress, completed) on your booking page and receive notifications at each step.
        </li>
        <li>
          The professional travels to your address and carries out the service at the booked date and time, for the
          booked duration.
        </li>
        <li>The booking is marked completed when the service is finished, and you can rate the professional.</li>
      </ul>

      <h2>Delivery timelines</h2>
      <ul>
        <li>Services are delivered on the date and at the start time you choose when booking.</li>
        <li>
          Professionals only receive bookings for addresses within the travel distance they serve, so the service is
          delivered at your address without extra travel charges.
        </li>
      </ul>

      <h2>If the service is not delivered</h2>
      <ul>
        <li>
          If no professional accepts your booking, or the professional declines it, you can cancel free of charge and
          receive a full refund.
        </li>
        <li>
          If the professional does not arrive, or the service is not delivered as booked, contact us within 7 days of
          the booking through the <Link href="/contact">contact page</Link>. We review each case and refund in full or
          in part as set out in our <Link href="/refund-policy">Refund &amp; Cancellation Policy</Link>.
        </li>
      </ul>

      <h2>Contact</h2>
      <p>
        Questions about a booking: {BUSINESS.supportEmail} or {BUSINESS.supportPhone} ({BUSINESS.supportHours}).
      </p>
    </>
  );
}
