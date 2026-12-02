"use client";

import { useRef, useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { Check, ChevronDown, ChevronRight, Clock, Info, MapPin, Phone, Tag } from "lucide-react";
import { Dialog } from "@/components/Dialog";
import { formatAddress } from "@/lib/address";
import { formatHours, formatRs, formatRsShort } from "@/lib/money";
import { CANCELLATION_FEE_TIERS, PLATFORM_FEE_RATE } from "@/lib/pricing";
import type { DaySlots } from "@/lib/slots";
import { openRazorpayCheckout } from "@/lib/razorpayCheckout";
import { confirmPayment, isBookingPaid, reportCheckoutProblem } from "@/app/customer/(app)/bookings/[id]/actions";
import { AddressForm, type EditableAddress } from "@/app/customer/(app)/profile/AddressForm";
import { confirmBooking, getSlots, quoteBooking, reportBookingError } from "./actions";

type Address = EditableAddress & { covered: boolean };
type Bill = {
  subtotal: number;
  platformFee: number;
  taxAmount: number;
  couponDiscount: number;
  walletCredit: number;
  totalAmount: number;
};
type Offer = { code: string; benefit: string; terms: string };

// Information text from the requirements document.
const INFO = {
  platformFee: `A ${Math.round(PLATFORM_FEE_RATE * 100)}% platform fee applies to this booking.`,
  taxes: "Applicable taxes are shown separately in your bill.",
};

const CARD = "rounded-xl border border-slate-200 bg-white p-4";

export function BookingForm({
  agentServiceId,
  serviceName,
  hourlyRate,
  minDuration,
  contact,
  addresses,
  addressDefaults,
  initialSlots,
  offers,
  walletBalance,
  onlinePayment,
  initialQuote,
}: {
  agentServiceId: string;
  serviceName: string;
  hourlyRate: number;
  minDuration: number;
  contact: string;
  addresses: Address[];
  addressDefaults: { contactName: string; contactPhone: string };
  initialSlots: DaySlots[];
  offers: Offer[];
  walletBalance: number;
  onlinePayment: boolean;
  initialQuote: { bill: Bill; coupon: { code: string; benefit: string } | null };
}) {
  const router = useRouter();
  const [submitting, startSubmit] = useTransition();
  // A quick second tap on a phone lands before the button disables, and
  // would create a second booking and Razorpay order.
  const submittingRef = useRef(false);

  const durations = [minDuration, minDuration + 60, minDuration + 120, minDuration + 180];
  const [durationMins, setDurationMins] = useState(minDuration);
  const [addressId, setAddressId] = useState((addresses.find((a) => a.covered) ?? addresses[0])?.id ?? "");
  const [addressEditor, setAddressEditor] = useState<"new" | string | null>(addresses.length === 0 ? "new" : null);
  const [slots, setSlots] = useState(initialSlots);
  const [slot, setSlot] = useState<{ date: string; time: string } | null>(null);
  const [slotDialog, setSlotDialog] = useState(false);
  const [dayIndex, setDayIndex] = useState(() => Math.max(0, initialSlots.findIndex((d) => d.slots.length > 0)));
  const [couponCode, setCouponCode] = useState("");
  const [couponInput, setCouponInput] = useState("");
  const [offersDialog, setOffersDialog] = useState(false);
  const [useWallet, setUseWallet] = useState(false);
  const [quote, setQuote] = useState<{ bill: Bill; coupon: { code: string; benefit: string } | null }>(initialQuote);
  const [couponError, setCouponError] = useState<string | null>(null);
  const [quoting, setQuoting] = useState(false);
  const [billOpen, setBillOpen] = useState(false);
  const [info, setInfo] = useState<keyof typeof INFO | null>(null);
  const [policyDialog, setPolicyDialog] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const selectedAddress = addresses.find((a) => a.id === addressId);

  // Every change to duration, coupon or wallet refreshes the server total;
  // the latest request wins if several are in flight.
  const quoteSeq = useRef(0);
  async function refreshQuote(next: Partial<{ durationMins: number; couponCode: string; useWallet: boolean }> = {}) {
    const seq = ++quoteSeq.current;
    setQuoting(true);
    const res = await quoteBooking({ agentServiceId, durationMins, couponCode, useWallet, ...next });
    if (seq !== quoteSeq.current) return;
    if (res.ok) {
      setQuote({ bill: res.bill, coupon: res.coupon });
      setCouponError(res.couponError);
    } else {
      setError(res.error);
    }
    setQuoting(false);
  }

  function changeDuration(d: number) {
    setDurationMins(d);
    // A different duration changes which start times fit.
    setSlot(null);
    getSlots(agentServiceId, d).then(setSlots);
    refreshQuote({ durationMins: d });
  }

  function applyCoupon(code: string) {
    const clean = code.trim().toUpperCase();
    setCouponCode(clean);
    setCouponInput(clean);
    setOffersDialog(false);
    refreshQuote({ couponCode: clean });
  }

  function toggleWallet(on: boolean) {
    setUseWallet(on);
    refreshQuote({ useWallet: on });
  }

  const canPay =
    onlinePayment && !quoting && !submitting && !!slot && !!selectedAddress && selectedAddress.covered;

  function pay() {
    if (!canPay || !slot || submittingRef.current) return;
    submittingRef.current = true;
    setError(null);
    const formData = new FormData();
    formData.set("addressId", addressId);
    formData.set("date", slot.date);
    formData.set("time", slot.time);
    formData.set("durationMins", String(durationMins));
    formData.set("couponCode", couponCode);
    if (useWallet) formData.set("useWallet", "on");
    formData.set("totalShown", String(quote.bill.totalAmount));

    startSubmit(async () => {
      const res = await confirmBooking(agentServiceId, formData).catch(() => ({
        ok: false as const,
        error: "Something went wrong. Please try again.",
      }));
      if (!res) return; // redirected to the booking
      if (!res.ok) {
        submittingRef.current = false;
        setError(res.error);
        reportBookingError(agentServiceId, res.error).catch(() => {});
        if ("slotTaken" in res && res.slotTaken) {
          setSlot(null);
          getSlots(agentServiceId, durationMins).then(setSlots);
        }
        if ("totalChanged" in res && res.totalChanged) refreshQuote();
        return;
      }
      // Pay in Razorpay Checkout, then land on the booking with the outcome.
      const bookingUrl = `/customer/bookings/${res.checkout.bookingId}`;
      const bookingId = res.checkout.bookingId;
      let outcome = "payment_cancelled";
      try {
        const result = await openRazorpayCheckout(res.checkout, () => isBookingPaid(bookingId));
        if (result.status === "confirmed_by_server") {
          outcome = "confirmed";
        } else if (result.status === "paid") {
          const { razorpay_order_id, razorpay_payment_id, razorpay_signature } = result.response;
          const confirmed = await confirmPayment(razorpay_order_id, razorpay_payment_id, razorpay_signature);
          outcome = confirmed.ok ? "confirmed" : "processing";
        } else if (result.status === "failed") {
          outcome = "payment_failed";
          await reportCheckoutProblem(bookingId, "payment_failed", result.reason).catch(() => {});
        } else {
          await reportCheckoutProblem(bookingId, "payment_cancelled").catch(() => {});
        }
      } catch (err) {
        console.error(err);
        outcome = "payment_failed";
        const message = err instanceof Error ? err.message : String(err);
        await reportCheckoutProblem(bookingId, "payment_error", message).catch(() => {});
      }
      router.push(`${bookingUrl}?result=${outcome}`);
    });
  }

  const day = slots[dayIndex];
  const bill = quote.bill;

  return (
    <div className="flex flex-col gap-4 pb-28">
      {/* Contact */}
      <section className={`${CARD} flex items-center gap-3`}>
        <Phone className="h-4 w-4 shrink-0 text-teal-600" aria-hidden />
        <div>
          <p className="text-sm font-semibold text-slate-900">Send booking details to</p>
          <p className="text-sm text-slate-500">{contact}</p>
        </div>
      </section>

      {/* Address */}
      <section className={CARD}>
        <div className="flex items-start justify-between gap-3">
          <div className="flex min-w-0 gap-3">
            <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-teal-600" aria-hidden />
            <div className="min-w-0">
              <p className="text-sm font-semibold text-slate-900">Address</p>
              {selectedAddress ? (
                <>
                  <p className="text-sm text-slate-600">
                    <span className="font-medium">{selectedAddress.label}</span> &mdash; {formatAddress(selectedAddress)}
                  </p>
                  {!selectedAddress.covered && (
                    <p role="alert" className="mt-1 text-xs font-medium text-amber-700">
                      This professional doesn&rsquo;t travel to this address. Choose another address or professional.
                    </p>
                  )}
                </>
              ) : (
                <p className="text-sm text-slate-500">Add the address where you need the service.</p>
              )}
            </div>
          </div>
          {selectedAddress && addressEditor === null && (
            <button
              onClick={() => setAddressEditor(selectedAddress.id)}
              className="shrink-0 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-teal-700"
            >
              Edit
            </button>
          )}
        </div>

        {addressEditor === null && addresses.length > 1 && (
          <div className="mt-3 flex flex-wrap gap-2">
            {addresses.map((a) => (
              <button
                key={a.id}
                onClick={() => setAddressId(a.id)}
                aria-pressed={a.id === addressId}
                className={`flex items-center gap-1 rounded-full border px-3 py-1 text-xs ${
                  a.id === addressId ? "border-gold-500 bg-gold-50 font-semibold text-teal-700" : "border-slate-300 text-slate-600"
                }`}
              >
                {a.id === addressId && <Check className="h-3 w-3" aria-hidden />}
                {a.label}
                {!a.covered && " (out of range)"}
              </button>
            ))}
          </div>
        )}
        {addressEditor === null && (
          <button onClick={() => setAddressEditor("new")} className="mt-3 text-sm font-medium text-teal-600 underline">
            + Add new address
          </button>
        )}
        {addressEditor !== null && (
          <div className="mt-3 border-t border-slate-100 pt-3">
            <AddressForm
              initial={addressEditor === "new" ? undefined : addresses.find((a) => a.id === addressEditor)}
              defaults={addressDefaults}
              submitLabel="Save and continue"
              onDone={(savedId) => {
                setAddressEditor(null);
                if (savedId) {
                  setAddressId(savedId);
                  router.refresh();
                }
              }}
            />
          </div>
        )}
      </section>

      {/* Duration */}
      <section className={CARD}>
        <p className="text-sm font-semibold text-slate-900">{serviceName}</p>
        <p className="text-xs text-slate-500">{formatRsShort(hourlyRate)}/hr · Choose how long you need</p>
        <div className="mt-3 flex flex-wrap gap-2" role="radiogroup" aria-label="Duration">
          {durations.map((d) => (
            <button
              key={d}
              role="radio"
              aria-checked={durationMins === d}
              onClick={() => changeDuration(d)}
              className={`flex items-center gap-1 rounded-lg border px-3 py-2 text-sm ${
                durationMins === d ? "border-gold-500 bg-gold-50 font-semibold text-teal-700" : "border-slate-300 text-slate-600"
              }`}
            >
              {durationMins === d && <Check className="h-3.5 w-3.5" aria-hidden />}
              {formatHours(d)} · {formatRsShort(Math.round((hourlyRate * d) / 60))}
            </button>
          ))}
        </div>
      </section>

      {/* Slot */}
      <section className={CARD}>
        <div className="flex items-start gap-3">
          <Clock className="mt-0.5 h-4 w-4 shrink-0 text-teal-600" aria-hidden />
          <div className="flex-1">
            <p className="text-sm font-semibold text-slate-900">Slot</p>
            {slot ? (
              <p className="text-sm text-slate-600">
                {new Date(`${slot.date}T00:00`).toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short" })}
                , {timeLabel(slot.time)} · {formatHours(durationMins)}
              </p>
            ) : (
              <p className="text-sm text-slate-500">Choose when the professional should arrive.</p>
            )}
          </div>
        </div>
        <button
          onClick={() => setSlotDialog(true)}
          className="mt-3 w-full rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700"
        >
          {slot ? "Change time & date" : "Select time & date"}
        </button>
      </section>

      {/* Coupons */}
      <section className={CARD}>
        <button onClick={() => setOffersDialog(true)} className="flex w-full items-center justify-between">
          <span className="flex items-center gap-2 text-sm font-semibold text-slate-900">
            <Tag className="h-4 w-4 text-gold-600" aria-hidden /> Coupons and offers
          </span>
          <span className="flex items-center text-sm text-teal-600">
            {offers.length > 0 ? `${offers.length} ${offers.length === 1 ? "offer" : "offers"}` : "Enter code"}
            <ChevronRight className="h-4 w-4" aria-hidden />
          </span>
        </button>
        {quote?.coupon && (
          <div className="mt-3 flex items-center justify-between gap-3 rounded-lg border border-gold-500 bg-gold-50 px-3 py-2 text-sm text-teal-700">
            <span className="flex items-center gap-1 font-semibold">
              <Check className="h-4 w-4" aria-hidden /> {quote.coupon.code} applied · {quote.coupon.benefit}
            </span>
            <button onClick={() => applyCoupon("")} className="shrink-0 text-xs underline">
              Remove
            </button>
          </div>
        )}
        {couponError && (
          <p role="alert" className="mt-2 text-xs text-rose-600">
            {couponError}
          </p>
        )}
      </section>

      {walletBalance > 0 && (
        <label className={`${CARD} flex items-center justify-between text-sm`}>
          <span className="flex items-center gap-2 font-medium text-slate-700">
            <input
              type="checkbox"
              checked={useWallet}
              onChange={(e) => toggleWallet(e.target.checked)}
              className="h-4 w-4 accent-teal-600"
            />
            Use wallet balance
          </span>
          <span className="text-teal-600">{formatRs(walletBalance)} available</span>
        </label>
      )}

      {/* Bill */}
      <section className={CARD}>
        <button onClick={() => setBillOpen((o) => !o)} aria-expanded={billOpen} className="flex w-full items-center justify-between">
          <span className="text-left">
            <span className="block text-sm font-semibold text-slate-900">
              Total bill {formatRs(bill.totalAmount)}
            </span>
            <span className="block text-xs text-slate-500">Incl. taxes and charges</span>
          </span>
          <ChevronDown className={`h-5 w-5 text-slate-500 transition ${billOpen ? "rotate-180" : ""}`} aria-hidden />
        </button>
        {billOpen && (
          <div className="mt-3 border-t border-slate-100 pt-3 text-sm">
            <BillRow label={`Service (${formatHours(durationMins)})`} value={bill.subtotal} />
            <BillRow label="Platform fee" value={bill.platformFee} onInfo={() => setInfo("platformFee")} />
            <BillRow label="Taxes" value={bill.taxAmount} onInfo={() => setInfo("taxes")} />
            {bill.couponDiscount > 0 && <BillRow label="Coupon discount" value={-bill.couponDiscount} />}
            {bill.walletCredit > 0 && <BillRow label="Wallet credit" value={-bill.walletCredit} />}
            <div className="mt-2 flex justify-between border-t border-slate-100 pt-2 font-semibold text-slate-900">
              <span>Total payable</span>
              <span>{formatRs(bill.totalAmount)}</span>
            </div>
          </div>
        )}
      </section>

      {/* Cancellation policy */}
      <section className="px-1">
        <p className="text-sm font-semibold text-slate-900">Cancellation policy</p>
        <p className="text-xs text-slate-500">
          Free cancellation more than 12 hours before the service. A fee applies after that.
        </p>
        <button onClick={() => setPolicyDialog(true)} className="mt-1 text-xs font-medium text-teal-700 underline">
          Read full policy
        </button>
      </section>

      {error && (
        <p role="alert" className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">
          {error}
        </p>
      )}
      {!onlinePayment && (
        <p className="text-sm text-amber-700">Online payments are being set up. Booking opens very soon.</p>
      )}

      {/* Amount and pay, always in reach */}
      <div className="fixed inset-x-0 bottom-16 z-[1050] border-t border-slate-200 bg-white px-4 py-3">
        <div className="mx-auto flex max-w-3xl items-center justify-between gap-3">
          <div>
            <p className="text-xs text-slate-500">Amount to pay</p>
            <p className="text-lg font-bold text-slate-900">{quoting ? "Updating…" : formatRs(bill.totalAmount)}</p>
          </div>
          <button
            onClick={pay}
            disabled={!canPay}
            className="rounded-lg bg-teal-600 px-6 py-3 font-semibold text-white transition hover:bg-teal-700 disabled:opacity-50"
          >
            {submitting
              ? "Processing…"
              : !selectedAddress
              ? "Add address"
              : !slot
              ? "Select a slot"
              : `Pay ${formatRs(bill.totalAmount)}`}
          </button>
        </div>
      </div>

      {/* Slot picker */}
      <Dialog
        open={slotDialog}
        onClose={() => setSlotDialog(false)}
        title="When should the professional arrive?"
        footer={
          <button
            disabled={!slot}
            onClick={() => setSlotDialog(false)}
            className="w-full rounded-lg bg-teal-600 px-4 py-2.5 font-semibold text-white disabled:opacity-40"
          >
            Confirm slot
          </button>
        }
      >
        <p className="text-sm text-slate-500">The service will take about {formatHours(durationMins)}.</p>
        <div className="mt-4 flex gap-2 overflow-x-auto pb-1" role="tablist" aria-label="Date">
          {slots.map((d, i) => {
            const date = new Date(`${d.date}T00:00`);
            const none = d.slots.length === 0;
            return (
              <button
                key={d.date}
                role="tab"
                aria-selected={i === dayIndex}
                disabled={none}
                onClick={() => setDayIndex(i)}
                className={`flex min-w-[64px] flex-col items-center rounded-lg border px-3 py-2 text-xs ${
                  i === dayIndex
                    ? "border-gold-500 bg-gold-50 font-semibold text-teal-700"
                    : none
                    ? "border-slate-200 text-slate-300"
                    : "border-slate-300 text-slate-600"
                }`}
              >
                <span>{i === 0 ? "Today" : date.toLocaleDateString("en-IN", { weekday: "short" })}</span>
                <span className="text-base font-bold">{date.getDate()}</span>
                {none && <span className="text-[10px]">{d.off ? "Off" : "Full"}</span>}
              </button>
            );
          })}
        </div>
        <p className="mt-5 text-sm font-semibold text-slate-900">Select start time</p>
        {day && day.slots.length > 0 ? (
          <div className="mt-2 grid grid-cols-3 gap-2" role="radiogroup" aria-label="Start time">
            {day.slots.map((t) => {
              const selected = slot?.date === day.date && slot.time === t;
              return (
                <button
                  key={t}
                  role="radio"
                  aria-checked={selected}
                  onClick={() => setSlot({ date: day.date, time: t })}
                  className={`flex items-center justify-center gap-1 rounded-lg border px-2 py-2.5 text-sm ${
                    selected ? "border-gold-500 bg-gold-50 font-semibold text-teal-700" : "border-slate-300 text-slate-700"
                  }`}
                >
                  {selected && <Check className="h-3.5 w-3.5" aria-hidden />}
                  {timeLabel(t)}
                </button>
              );
            })}
          </div>
        ) : (
          <p className="mt-2 rounded-lg bg-slate-50 p-3 text-sm text-slate-500">
            {day?.off && slots.some((d) => d.slots.length > 0)
              ? "The professional is off on this day. Pick another date."
              : slots.some((d) => d.slots.length > 0)
              ? "No free times on this day. Pick another date."
              : "This professional has no free times in the next week for this duration. Try a shorter duration or another professional."}
          </p>
        )}
      </Dialog>

      {/* Coupons and offers */}
      <Dialog open={offersDialog} onClose={() => setOffersDialog(false)} title="Coupons and offers">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (couponInput.trim()) applyCoupon(couponInput);
          }}
          className="flex gap-2"
        >
          <input
            value={couponInput}
            onChange={(e) => setCouponInput(e.target.value)}
            placeholder="Enter coupon code"
            aria-label="Coupon code"
            className="min-w-0 flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm uppercase outline-none focus:border-teal-500"
          />
          <button className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white">Apply</button>
        </form>
        {offers.length > 0 && (
          <ul className="mt-4 flex flex-col gap-3">
            {offers.map((o) => (
              <li key={o.code} className="rounded-lg border border-dashed border-gold-500 bg-gold-50 p-3">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="font-mono text-sm font-bold text-teal-700">{o.code}</p>
                    <p className="text-sm font-medium text-teal-800">{o.benefit}</p>
                    <p className="mt-1 text-xs text-slate-600">{o.terms}</p>
                  </div>
                  <button
                    onClick={() => applyCoupon(o.code)}
                    className="shrink-0 rounded-lg border border-teal-600 bg-white px-3 py-1.5 text-xs font-semibold text-teal-700"
                  >
                    {quote?.coupon?.code === o.code ? "Applied" : "Apply"}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </Dialog>

      {/* Charge explanations */}
      <Dialog open={info !== null} onClose={() => setInfo(null)} title={info === "taxes" ? "Taxes" : "Platform fee"}>
        <p className="text-sm text-slate-600">{info ? INFO[info] : ""}</p>
      </Dialog>

      {/* Full cancellation policy */}
      <Dialog open={policyDialog} onClose={() => setPolicyDialog(false)} title="Cancellation policy">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-slate-200 text-left text-slate-500">
              <th className="py-2 font-medium">Time before the service</th>
              <th className="py-2 text-right font-medium">Fee</th>
            </tr>
          </thead>
          <tbody>
            {CANCELLATION_FEE_TIERS.map((t, i) => (
              <tr key={i} className="border-b border-slate-100">
                <td className="py-2.5">
                  {i === 0
                    ? `More than ${t.moreThanHours} hours`
                    : t.moreThanHours > 0
                    ? `More than ${t.moreThanHours} hours, up to ${CANCELLATION_FEE_TIERS[i - 1].moreThanHours} hours`
                    : `${CANCELLATION_FEE_TIERS[i - 1].moreThanHours} hours or less`}
                </td>
                <td className={`py-2.5 text-right font-semibold ${t.fee === 0 ? "text-teal-600" : "text-slate-900"}`}>
                  {t.fee === 0 ? "Free" : formatRsShort(t.fee)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        <p className="mt-3 text-xs text-slate-500">
          The fee you will pay is shown before you confirm a cancellation. The rest of what you paid is refunded.
        </p>
      </Dialog>
    </div>
  );
}

function timeLabel(hhmm: string) {
  const [h, m] = hhmm.split(":").map(Number);
  const suffix = h >= 12 ? "PM" : "AM";
  return `${String(((h + 11) % 12) + 1).padStart(2, "0")}:${String(m).padStart(2, "0")} ${suffix}`;
}

function BillRow({ label, value, onInfo }: { label: string; value: number; onInfo?: () => void }) {
  return (
    <div className="flex items-center justify-between py-0.5 text-slate-600">
      <span className="flex items-center gap-1">
        {label}
        {onInfo && (
          <button onClick={onInfo} aria-label={`About ${label}`} className="text-slate-400 hover:text-teal-600">
            <Info className="h-3.5 w-3.5" />
          </button>
        )}
      </span>
      <span>
        {value < 0 ? "-" : ""}
        {formatRs(Math.abs(value))}
      </span>
    </div>
  );
}
