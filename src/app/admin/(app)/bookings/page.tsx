import { format } from "date-fns";
import { db } from "@/lib/db";
import { StatusBadge } from "@/components/StatusBadge";
import { OverrideForm } from "./OverrideForm";
import { formatRs } from "@/lib/money";

export default async function AdminBookingsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string; page?: string }>;
}) {
  const { status, page: pageParam } = await searchParams;
  const page = Math.max(1, Number(pageParam ?? "1") || 1);
  const pageSize = 25;
  const where = status ? { status: status as never } : {};

  const [bookings, total] = await Promise.all([
    db.booking.findMany({
    where,
    select: {
      id: true,
      scheduledAt: true,
      createdAt: true,
      status: true,
      totalAmount: true,
      service: { select: { name: true } },
      agent: { select: { name: true } },
      customer: { select: { customerProfile: { select: { name: true } } } },
      review: { select: { rating: true, comment: true } },
      payments: { select: { status: true }, orderBy: { createdAt: "desc" }, take: 1 },
    },
    orderBy: { createdAt: "desc" },
    skip: (page - 1) * pageSize,
    take: pageSize,
    }),
    db.booking.count({ where }),
  ]);

  const statuses = [
    "AWAITING_AGENT",
    "ACCEPTED",
    "IN_PROGRESS",
    "COMPLETED",
    "CANCELLED",
    "DISPUTED",
  ];

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Service operations</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Booking management</h1><p className="mt-1 text-sm text-slate-500">Monitor schedules, service quality and exceptions.</p></div>
        <a
          href={`/admin/reports/export?type=bookings${status ? `&status=${status}` : ""}`}
          className="rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#132352]"
        >
          Download CSV
        </a>
      </div>

      <div className="flex flex-wrap gap-2 rounded-2xl border border-[#EDE4D3] bg-white p-3 text-sm shadow-[0_8px_30px_rgba(11,23,57,0.04)]">
        <a
          href="/admin/bookings"
          className={`rounded-full px-3 py-1.5 font-medium ${!status ? "bg-[#0B1739] text-white" : "border border-[#EDE4D3] bg-[#FAF6EE] text-slate-600 hover:border-[#F4B624]"}`}
        >
          All
        </a>
        {statuses.map((s) => (
          <a
            key={s}
            href={`/admin/bookings?status=${s}`}
            className={`rounded-full px-3 py-1.5 font-medium ${status === s ? "bg-[#0B1739] text-white" : "border border-[#EDE4D3] bg-[#FAF6EE] text-slate-600 hover:border-[#F4B624]"}`}
          >
            {s.replaceAll("_", " ")}
          </a>
        ))}
      </div>
      <div className="flex items-center justify-between text-xs text-slate-500">
        <span>Showing {total === 0 ? 0 : (page - 1) * pageSize + 1}–{Math.min(page * pageSize, total)} of {total}</span>
        <div className="flex gap-2">
          {page > 1 && <a href={`/admin/bookings?${new URLSearchParams({ ...(status ? { status } : {}), page: String(page - 1) })}`} className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 font-medium hover:bg-slate-50">Previous</a>}
          {page * pageSize < total && <a href={`/admin/bookings?${new URLSearchParams({ ...(status ? { status } : {}), page: String(page + 1) })}`} className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 font-medium hover:bg-slate-50">Next</a>}
        </div>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Booking</th>
              <th className="px-4 py-2.5">Customer</th>
              <th className="px-4 py-2.5">Agent</th>
              <th className="px-4 py-2.5">Scheduled</th>
              <th className="px-4 py-2.5">Amount</th>
              <th className="px-4 py-2.5">Payment &amp; Review</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((b) => (
              <tr key={b.id} className="border-t border-[#F1EBDD] align-top transition hover:bg-[#FFFCF5]">
                <td className="px-4 py-2.5">
                  <p className="font-medium">{b.service.name}</p>
                  <p className="text-xs text-slate-400">#{b.id.slice(-8).toUpperCase()}</p>
                </td>
                <td className="px-4 py-2.5 text-slate-500">{b.customer.customerProfile?.name ?? "—"}</td>
                <td className="px-4 py-2.5 text-slate-500">{b.agent?.name ?? "—"}</td>
                <td className="px-4 py-2.5 text-slate-500">{format(b.scheduledAt, "d MMM, h:mm a")}</td>
                <td className="px-4 py-2.5">{formatRs(b.totalAmount)}</td>
                <td className="px-4 py-2.5">
                  <p className="text-xs font-medium text-[#0B1739]">
                    {b.payments[0]?.status ?? "UNPAID"}
                  </p>
                  {b.review ? (
                    <p className="mt-0.5 text-xs text-amber-700" title={b.review.comment ?? undefined}>
                      ★ {b.review.rating}/5
                    </p>
                  ) : (
                    <p className="mt-0.5 text-[11px] text-slate-400">No review</p>
                  )}
                </td>
                <td className="px-4 py-2.5">
                  <StatusBadge status={b.status} />
                </td>
                <td className="px-4 py-2.5">
                  <OverrideForm bookingId={b.id} currentStatus={b.status} />
                </td>
              </tr>
            ))}
            {bookings.length === 0 && (
              <tr>
                <td colSpan={8} className="px-4 py-6 text-center text-slate-400">
                  No bookings found.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
