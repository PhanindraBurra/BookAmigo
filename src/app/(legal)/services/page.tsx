import type { Metadata } from "next";
import Link from "next/link";
import { db } from "@/lib/db";
import { BUSINESS } from "@/lib/business";
import { PLATFORM_FEE_RATE, TAX_RATE } from "@/lib/pricing";
import { STARTING_HOURLY_RATES } from "@/lib/startingRates";

export const metadata: Metadata = { title: "Services & Pricing — BookAmigo" };
// The service list comes from the database, so render on each request.
export const dynamic = "force-dynamic";

const pct = (rate: number) => `${Math.round(rate * 100)}%`;

export default async function ServicesPricingPage() {
  const services = await db.serviceCategory.findMany({
    where: { isActive: true },
    orderBy: [{ group: "asc" }, { sortOrder: "asc" }],
  });
  const groups = [...new Set(services.map((s) => s.group))];

  return (
    <>
      <h1>Services &amp; Pricing</h1>
      <p className="text-xs text-slate-400">Last updated: {BUSINESS.lastUpdated}</p>
      <p>
        {BUSINESS.brand} lets you book verified professionals for home and lifestyle services at your address, charged
        by the hour. All prices are in Indian Rupees (INR).
      </p>

      <h2>How pricing works</h2>
      <ul>
        <li>Each professional sets their own hourly rate, shown on their profile before you book.</li>
        <li>You choose how many hours you need (minimum 1 hour). Service charge = hourly rate × hours booked.</li>
        <li>A platform fee of {pct(PLATFORM_FEE_RATE)} of the service charge is added.</li>
        <li>Taxes ({pct(TAX_RATE)} GST) apply on the service charge and platform fee.</li>
        <li>Coupon discounts and wallet balance, if any, are deducted.</li>
        <li>
          The full amount is shown before you confirm, and you pay online through Razorpay (UPI, cards, net banking,
          wallets). There are no hidden charges.
        </li>
      </ul>
      <p>
        Example: 2 hours at Rs 200/hr = Rs 400 service charge + Rs {(400 * PLATFORM_FEE_RATE).toFixed(0)} platform fee
        + Rs {((400 + 400 * PLATFORM_FEE_RATE) * TAX_RATE).toFixed(2)} taxes = Rs{" "}
        {((400 + 400 * PLATFORM_FEE_RATE) * (1 + TAX_RATE)).toFixed(2)} in total.
      </p>

      <h2>Services offered</h2>
      {groups.map((group) => (
        <div key={group}>
          <h3 className="mb-1 mt-4 font-semibold text-slate-900">{group}</h3>
          <table className="mb-3 w-full text-left">
            <tbody>
              {services
                .filter((s) => s.group === group)
                .map((s) => (
                  <tr key={s.id} className="border-b border-slate-100">
                    <td className="py-1.5 pr-4">{s.name}</td>
                    <td className="py-1.5 text-right text-slate-900">
                      {STARTING_HOURLY_RATES[s.name] != null
                        ? `From Rs ${STARTING_HOURLY_RATES[s.name]}/hr`
                        : "Rate set by the professional"}
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
      ))}
      <p>
        Starting prices are indicative; the exact rate depends on the professional you choose and is always shown before
        payment.
      </p>

      <h2>Cancellations and delivery</h2>
      <p>
        See our <Link href="/refund-policy">Refund &amp; Cancellation Policy</Link> and{" "}
        <Link href="/service-delivery">Shipping &amp; Service Delivery Policy</Link>.
      </p>
      <p>
        <Link href="/customer/login">Book a service</Link>
      </p>
    </>
  );
}
