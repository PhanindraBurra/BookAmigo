import type { Metadata } from "next";
import Link from "next/link";
import { BUSINESS } from "@/lib/business";
import { CANCELLATION_FEE_TIERS } from "@/lib/pricing";
import { formatRsShort } from "@/lib/money";

export const metadata: Metadata = { title: "Refund & Cancellation Policy — BookAmigo" };

const [free, middle, late] = CANCELLATION_FEE_TIERS;

export default function RefundPolicyPage() {
  return (
    <>
      <h1>Refund &amp; Cancellation Policy</h1>
      <p className="text-xs text-slate-400">
        Operated by {BUSINESS.legalName} &middot; Effective Date: {BUSINESS.effectiveDateLabel}
      </p>

      <h2>Cancelling a booking</h2>
      <p>
        You can cancel from the booking page in the app until the professional arrives. The fee depends on how long
        before the scheduled service time you cancel:
      </p>
      <ul>
        {free && middle && late ? (
          <>
            <li>
              <strong>More than {free.moreThanHours} hours before:</strong> free. Full refund.
            </li>
            <li>
              <strong>
                More than {middle.moreThanHours} hours and up to {free.moreThanHours} hours before:
              </strong>{" "}
              a cancellation fee of {formatRsShort(middle.fee)}; the rest is refunded.
            </li>
            <li>
              <strong>{middle.moreThanHours} hours or less before:</strong> a cancellation fee of{" "}
              {formatRsShort(late.fee)}; the rest is refunded.
            </li>
          </>
        ) : (
          <li>
            Cancellation fee tiers are not yet published. Any applicable fee is shown before you confirm the
            cancellation.
          </li>
        )}
        <li>The fee is never more than the amount you paid, and is shown before you confirm the cancellation.</li>
        <li>Once the professional has arrived or the service has started, the booking can no longer be cancelled.</li>
      </ul>

      <h2>If BookAmigo cannot arrange the service</h2>
      <p>
        If an assigned provider cancels or becomes unavailable and BookAmigo cannot arrange the booked service or a
        replacement acceptable to you, BookAmigo will cancel the booking and refund the full amount paid, including the
        15% platform fee.
      </p>

      <h2>How refunds are paid</h2>
      <ul>
        <li>
          BookAmigo initiates approved refunds within <strong>{BUSINESS.refundInitiationHours} hours</strong>.
        </li>
        <li>
          Refunds for online payments go back to the original payment method (UPI, card, net banking or wallet) where
          supported, through our payment partner Razorpay. The actual credit time depends on your bank or payment
          gateway.
        </li>
        <li>Any {BUSINESS.brand} wallet balance used on the booking is returned to your wallet immediately.</li>
        <li>
          If a refund to the original method cannot be completed, the amount is credited to your {BUSINESS.brand}{" "}
          wallet instead, where you can use it on your next booking.
        </li>
      </ul>

      <h2>Problems with a completed service</h2>
      <p>
        If the service was not delivered as booked, contact us within 7 days of the booking through the{" "}
        <Link href="/contact">contact page</Link>. We review each case and may issue a full or partial refund.
      </p>

      <h2>Contact</h2>
      <p>
        Refund questions: {BUSINESS.supportEmail} or {BUSINESS.supportPhone} ({BUSINESS.supportHours}).
      </p>
    </>
  );
}
