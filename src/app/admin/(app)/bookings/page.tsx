import { format } from "date-fns";
import { db } from "@/lib/db";
import { StatusBadge } from "@/components/StatusBadge";
import { OverrideForm } from "./OverrideForm";
import { formatRs } from "@/lib/money";

export default async function AdminBookingsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string }>;
}) {
  const { status } = await searchParams;

  const bookings = await db.booking.findMany({
    where: status ? { status: status as never } : {},
    include: {
      service: true,
      agent: true,
      customer: { include: { customerProfile: true } },
    },
    orderBy: { createdAt: "desc" },
    take: 100,
  });

  const statuses = [
    "AWAITING_AGENT",
    "ACCEPTED",
    "IN_PROGRESS",
    "COMPLETED",
    "CANCELLED",
    "DISPUTED",
  ];

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-slate-900">Bookings</h1>
        <a
          href={`/admin/reports/export?type=bookings${status ? `&status=${status}` : ""}`}
          className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          Download CSV
        </a>
      </div>

      <div className="flex flex-wrap gap-2 text-sm">
        <a
          href="/admin/bookings"
          className={`rounded-full px-3 py-1.5 ${!status ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"}`}
        >
          All
        </a>
        {statuses.map((s) => (
          <a
            key={s}
            href={`/admin/bookings?status=${s}`}
            className={`rounded-full px-3 py-1.5 ${status === s ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"}`}
          >
            {s.replaceAll("_", " ")}
          </a>
        ))}
      </div>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Booking</th>
              <th className="px-4 py-2.5">Customer</th>
              <th className="px-4 py-2.5">Agent</th>
              <th className="px-4 py-2.5">Scheduled</th>
              <th className="px-4 py-2.5">Amount</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((b) => (
              <tr key={b.id} className="border-t border-slate-100 align-top">
                <td className="px-4 py-2.5">
                  <p className="font-medium">{b.service.name}</p>
                  <p className="text-xs text-slate-400">#{b.id.slice(-8).toUpperCase()}</p>
                </td>
                <td className="px-4 py-2.5 text-slate-500">{b.customer.customerProfile?.name ?? "—"}</td>
                <td className="px-4 py-2.5 text-slate-500">{b.agent?.name ?? "—"}</td>
                <td className="px-4 py-2.5 text-slate-500">{format(b.scheduledAt, "d MMM, h:mm a")}</td>
                <td className="px-4 py-2.5">{formatRs(b.totalAmount)}</td>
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
                <td colSpan={7} className="px-4 py-6 text-center text-slate-400">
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
