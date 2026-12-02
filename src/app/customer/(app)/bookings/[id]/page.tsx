import Link from "next/link";
import { notFound, redirect } from "next/navigation";
import { format } from "date-fns";
import { CheckCircle2, MapPin, Phone } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { StatusBadge } from "@/components/StatusBadge";
import { BookingChat } from "@/components/BookingChat";
import { statusLabel } from "@/lib/status";
import { amountPaidOnline, CANCELLABLE_STATUSES, computeCancellationFee } from "@/lib/pricing";
import { formatHours, formatRs, formatRsShort } from "@/lib/money";
import { CancelButton } from "./CancelButton";
import { ReviewForm } from "./ReviewForm";
import { PayNowButton } from "./PayNowButton";
import { LiveTracking } from "./LiveTracking";
import { PaymentWatcher } from "./PaymentWatcher";
import { isLiveLocationFresh } from "@/lib/geo";
import { formatAddress } from "@/lib/address";

export default async function BookingTrackingPage({
  params,
  searchParams,
}: {
  params: Promise<{ id: string }>;
  searchParams: Promise<{ result?: string }>;
}) {
  const { id } = await params;
  const { result } = await searchParams;
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const booking = await db.booking.findFirst({
    where: { id, customerId: session.userId },
    include: {
      service: true,
      agent: true,
      address: true,
      payment: { include: { refund: true } },
      statusEvents: { orderBy: { createdAt: "asc" } },
      chatMessages: { orderBy: { createdAt: "asc" } },
      review: true,
    },
  });
  if (!booking) notFound();

  const cancellable = CANCELLABLE_STATUSES.includes(booking.status);
  const awaitingOnlinePayment =
    booking.status === "PENDING_PAYMENT" &&
    booking.payment?.method === "ONLINE" &&
    booking.payment.status === "PENDING";
  const amountPaid = amountPaidOnline(booking.payment);
  const fee = cancellable ? computeCancellationFee({ scheduledAt: booking.scheduledAt, amountPaid }) : 0;
  // "Confirmed" is shown only once the server has verified the payment,
  // whatever the link says.
  const paymentVerified = booking.payment?.status === "SUCCESS";
  const outcome = !result
    ? null
    : paymentVerified && booking.status !== "PENDING_PAYMENT"
    ? "confirmed"
    : result === "processing"
    ? "processing"
    : result === "payment_failed"
    ? "failed"
    : awaitingOnlinePayment
    ? "not_paid"
    : null;

  return (
    <div className="flex flex-col gap-5 pb-4">
      <Link href="/customer/bookings" className="text-sm text-slate-400 hover:text-slate-600">
        &larr; All bookings
      </Link>

      {outcome === "confirmed" && (
        <section role="status" className="rounded-xl border border-gold-500 bg-gold-50 p-4 text-sm text-teal-800">
          <p className="flex items-center gap-2 text-lg font-bold text-teal-700">
            <CheckCircle2 className="h-6 w-6" aria-hidden /> Booking confirmed
          </p>
          <dl className="mt-3 grid grid-cols-[auto_1fr] gap-x-4 gap-y-1">
            <dt className="text-teal-600">Booking ID</dt>
            <dd className="font-mono font-semibold">#{booking.id.slice(-8).toUpperCase()}</dd>
            <dt className="text-teal-600">Service</dt>
            <dd>
              {booking.service.name} · {formatHours(booking.durationMins)}
              {booking.agent ? ` with ${booking.agent.name}` : ""}
            </dd>
            <dt className="text-teal-600">Slot</dt>
            <dd>{format(booking.scheduledAt, "EEE d MMM yyyy, h:mm a")}</dd>
            <dt className="text-teal-600">Address</dt>
            <dd>{formatAddress(booking.address)}</dd>
            <dt className="text-teal-600">Amount paid</dt>
            <dd className="font-semibold">{formatRs(amountPaid)}</dd>
          </dl>
          <p className="mt-3 text-xs">We&rsquo;ve sent your booking to the professional. You&rsquo;ll be notified when they accept.</p>
        </section>
      )}
      {outcome === "processing" && (
        <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
          Payment received. We&rsquo;re confirming it with the bank, which can take a minute. This page updates by
          itself.
        </p>
      )}
      {/* After a UPI payment the confirmation can arrive a little later; this
          switches the page to "Booking confirmed" when it does. */}
      {booking.payment && !paymentVerified && outcome !== null && <PaymentWatcher bookingId={booking.id} />}
      {outcome === "failed" && (
        <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          Payment failed, so your booking isn&rsquo;t confirmed. Any amount debited is returned automatically by your bank.
          You can try again below.
        </p>
      )}
      {outcome === "not_paid" && (
        <p role="alert" className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
          Payment was not completed, so your booking isn&rsquo;t confirmed yet. Pay below to confirm it, or cancel it.
        </p>
      )}

      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-xs text-slate-400">Booking #{booking.id.slice(-8).toUpperCase()}</p>
            <h1 className="text-lg font-bold text-slate-900">{booking.service.name}</h1>
            <p className="text-sm text-slate-500">
              {format(booking.scheduledAt, "d MMM yyyy, h:mm a")} &middot; {formatHours(booking.durationMins)}
            </p>
          </div>
          <StatusBadge status={booking.status} />
        </div>

        {booking.agent && (
          <div className="mt-3 flex items-center gap-3 border-t border-slate-100 pt-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
              {booking.agent.name.slice(0, 1)}
            </div>
            <div className="flex-1">
              <p className="text-sm font-medium text-slate-900">{booking.agent.name}</p>
              <p className="text-xs text-slate-500">{booking.agent.serviceArea}</p>
            </div>
            <Phone
              className="h-4 w-4 text-slate-300"
              aria-label="Calling is not enabled in this demo"
            />
          </div>
        )}

        <div className="mt-3 flex items-start gap-2 border-t border-slate-100 pt-3 text-sm text-slate-600">
          <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-slate-400" />
          <span>
            {booking.address.label} &mdash; {formatAddress(booking.address)}
            {booking.address.contactName && (
              <span className="block text-xs text-slate-500">
                Contact: {booking.address.contactName} · {booking.address.contactPhone}
              </span>
            )}
          </span>
        </div>
      </div>

      {booking.status === "ON_THE_WAY" && booking.agent && (
        <LiveTracking
          bookingId={booking.id}
          destination={{ lat: booking.address.latitude, lng: booking.address.longitude }}
          agentName={booking.agent.name}
          initial={
            booking.agent.liveLatitude != null &&
            booking.agent.liveLongitude != null &&
            isLiveLocationFresh(booking.agent.liveLocationAt)
              ? {
                  lat: booking.agent.liveLatitude,
                  lng: booking.agent.liveLongitude,
                  at: booking.agent.liveLocationAt!.toISOString(),
                }
              : null
          }
        />
      )}

      {awaitingOnlinePayment && <PayNowButton bookingId={booking.id} amount={booking.totalAmount} />}

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Status timeline</h2>
        <ol className="flex flex-col gap-3 border-l-2 border-slate-200 pl-4">
          {booking.statusEvents.map((e) => (
            <li key={e.id} className="relative">
              <span className="absolute -left-[21px] top-1 h-2.5 w-2.5 rounded-full bg-teal-500" />
              <p className="text-sm font-medium text-slate-800">{statusLabel(e.status)}</p>
              <p className="text-xs text-slate-400">
                {format(e.createdAt, "d MMM, h:mm a")} {e.note ? `— ${e.note}` : ""}
              </p>
            </li>
          ))}
        </ol>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-4 text-sm">
        <h2 className="mb-2 font-semibold text-slate-900">Payment summary</h2>
        <Row
          label={`Service (${formatHours(booking.durationMins)} × ${formatRsShort(booking.hourlyRate)}/hr)`}
          value={Math.round((booking.hourlyRate * booking.durationMins) / 60)}
        />
        <Row label="Platform fee" value={booking.platformFee} />
        <Row label="Taxes" value={booking.taxAmount} />
        {booking.couponDiscount > 0 && <Row label="Coupon discount" value={-booking.couponDiscount} />}
        {booking.walletCredit > 0 && <Row label="Wallet credit" value={-booking.walletCredit} />}
        <div className="mt-2 flex justify-between border-t border-slate-100 pt-2 font-semibold text-slate-900">
          <span>Total ({booking.payment?.method === "CASH" ? "Cash" : "Online"})</span>
          <span>{formatRs(booking.totalAmount)}</span>
        </div>
        {booking.payment && (
          <p className="mt-1 text-xs text-slate-400">{paymentStatusText(booking.payment)}</p>
        )}
        {booking.payment?.refund && (
          <p className="mt-2 text-xs text-teal-600">
            {booking.payment.refund.status === "PENDING"
              ? `Refund of ${formatRs(booking.payment.refund.amount)} is on its way to your original payment method (usually 5–7 working days)`
              : `Refunded ${formatRs(booking.payment.refund.amount)}`}{" "}
            &mdash; {booking.payment.refund.reason}
          </p>
        )}
      </section>

      {["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS", "COMPLETED"].includes(booking.status) && (
        <section>
          <h2 className="mb-2 font-semibold text-slate-900">Chat</h2>
          <BookingChat
            bookingId={booking.id}
            currentUserId={session.userId}
            messages={booking.chatMessages.map((m) => ({
              id: m.id,
              senderId: m.senderId,
              message: m.message,
              createdAt: m.createdAt.toISOString(),
            }))}
          />
        </section>
      )}

      {booking.status === "COMPLETED" && !booking.review && <ReviewForm bookingId={booking.id} />}
      {booking.review && (
        <div className="rounded-xl border border-teal-200 bg-teal-50 p-4 text-sm text-teal-800">
          You rated this booking {booking.review.rating}/5. Thanks for the feedback!
        </div>
      )}

      {cancellable && <CancelButton bookingId={booking.id} fee={fee} paid={amountPaid > 0} />}
    </div>
  );
}

function paymentStatusText(payment: { method: string; status: string; razorpayPaymentId: string | null }) {
  if (payment.method === "CASH") {
    return payment.status === "SUCCESS" ? "Paid in cash" : "Pay in cash to the professional after the service";
  }
  if (payment.status === "SUCCESS") {
    return payment.razorpayPaymentId ? `Paid online · Ref ${payment.razorpayPaymentId}` : "Paid";
  }
  return payment.status === "FAILED" ? "Payment failed" : "Payment pending";
}

function Row({ label, value }: { label: string; value: number }) {
  return (
    <div className="flex justify-between text-slate-600">
      <span>{label}</span>
      <span>
        {value < 0 ? "-" : ""}
        {formatRs(Math.abs(value))}
      </span>
    </div>
  );
}
