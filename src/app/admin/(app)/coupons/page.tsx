import { format } from "date-fns";
import { db } from "@/lib/db";
import { couponBenefit, couponTerms } from "@/lib/coupons";
import { toggleCouponActive } from "./actions";
import { CouponForm } from "./CouponForm";
import { CouponRow } from "./CouponRow";

export const dynamic = "force-dynamic";

export default async function AdminCouponsPage() {
  const coupons = await db.coupon.findMany({
    orderBy: { validFrom: "desc" },
    // Paid bookings that used the coupon (abandoned and declined ones don't count).
    include: { _count: { select: { bookings: { where: { status: { notIn: ["PENDING_PAYMENT", "REJECTED"] } } } } } },
  });

  return (
    <div className="flex flex-col gap-6">
      <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Growth controls</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Coupons & offers</h1><p className="mt-1 text-sm text-slate-500">Manage transparent incentives without changing checkout rules.</p></div>
      <p className="text-sm text-slate-500">
        Active, in-date coupons appear under Coupons and offers at checkout, with the benefit and terms shown here.
      </p>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Code</th>
              <th className="px-4 py-2.5">Benefit</th>
              <th className="px-4 py-2.5">Terms</th>
              <th className="px-4 py-2.5">Used</th>
              <th className="px-4 py-2.5">Validity</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {coupons.map((c) => (
              <CouponRow
                key={c.id}
                values={{
                  id: c.id,
                  code: c.code,
                  type: c.type,
                  value: c.type === "fixed" ? c.value / 100 : c.value,
                  minOrder: c.minOrder / 100,
                  maxDiscount: c.maxDiscount != null ? c.maxDiscount / 100 : null,
                  usageLimit: c.usageLimit,
                  perCustomerLimit: c.perCustomerLimit,
                  firstBookingOnly: c.firstBookingOnly,
                  validFrom: c.validFrom ? format(c.validFrom, "yyyy-MM-dd") : "",
                  validTo: c.validTo ? format(c.validTo, "yyyy-MM-dd") : "",
                }}
                cells={
                  <>
                    <td className="px-4 py-2.5 font-mono">{c.code}</td>
                    <td className="px-4 py-2.5">{couponBenefit(c)}</td>
                    <td className="px-4 py-2.5 text-xs text-slate-500">{couponTerms(c)}</td>
                    <td className="px-4 py-2.5">
                      {c._count.bookings}
                      {c.usageLimit ? ` / ${c.usageLimit}` : ""}
                    </td>
                    <td className="px-4 py-2.5 text-slate-500">
                      {c.validFrom ? format(c.validFrom, "d MMM yyyy") : "—"} &ndash; {c.validTo ? format(c.validTo, "d MMM yyyy") : "—"}
                    </td>
                    <td className="px-4 py-2.5">
                      <span
                        className={`rounded-full px-2 py-0.5 text-xs ${
                          c.active ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                        }`}
                      >
                        {c.active ? "Active" : "Inactive"}
                      </span>
                    </td>
                    <td className="px-4 py-2.5">
                      <form action={toggleCouponActive.bind(null, c.id)}>
                        <button className="text-xs font-medium text-teal-600 hover:underline">
                          {c.active ? "Deactivate" : "Activate"}
                        </button>
                      </form>
                    </td>
                  </>
                }
              />
            ))}
          </tbody>
        </table>
      </div>

      <section className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <h2 className="mb-1 font-semibold text-[#0B1739]">Create coupon</h2><p className="mb-4 text-sm text-slate-500">All discount validation remains server-side.</p>
        <CouponForm />
      </section>
    </div>
  );
}
