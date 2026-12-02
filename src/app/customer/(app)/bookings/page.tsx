import Link from "next/link";
import { redirect } from "next/navigation";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { StatusBadge } from "@/components/StatusBadge";
import { format } from "date-fns";
import type { BookingStatus } from "@/generated/prisma/client";
import { formatRs } from "@/lib/money";

const ACTIVE: BookingStatus[] = ["PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"];
const DONE: BookingStatus[] = ["COMPLETED"];
const CLOSED: BookingStatus[] = ["REJECTED", "CANCELLED", "REFUND_PENDING", "REFUNDED", "DISPUTED"];

export default async function CustomerBookingsPage({
  searchParams,
}: {
  searchParams: Promise<{ tab?: string }>;
}) {
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const { tab = "active" } = await searchParams;
  const statuses = tab === "completed" ? DONE : tab === "closed" ? CLOSED : ACTIVE;

  const bookings = await db.booking.findMany({
    where: { customerId: session.userId, status: { in: statuses } },
    include: { service: true, agent: true },
    orderBy: { scheduledAt: "desc" },
  });

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold text-slate-900">Your bookings</h1>

      <div className="flex gap-2 text-sm">
        {[
          { key: "active", label: "Active" },
          { key: "completed", label: "Completed" },
          { key: "closed", label: "Cancelled" },
        ].map((t) => (
          <Link
            key={t.key}
            href={`/customer/bookings?tab=${t.key}`}
            className={`rounded-full px-3 py-1.5 ${
              tab === t.key ? "bg-teal-600 text-white" : "bg-white text-slate-600 border border-slate-200"
            }`}
          >
            {t.label}
          </Link>
        ))}
      </div>

      <div className="flex flex-col gap-2">
        {bookings.length === 0 && (
          <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            No bookings here yet.
          </p>
        )}
        {bookings.map((b) => (
          <Link
            key={b.id}
            href={`/customer/bookings/${b.id}`}
            className="flex flex-col gap-1.5 rounded-xl border border-slate-200 bg-white p-3 transition hover:border-teal-400"
          >
            <div className="flex items-center justify-between">
              <p className="font-medium text-slate-900">{b.service.name}</p>
              <StatusBadge status={b.status} />
            </div>
            <p className="text-sm text-slate-500">
              with {b.agent?.name ?? "Unassigned"} &middot;{" "}
              {format(b.scheduledAt, "d MMM yyyy, h:mm a")}
            </p>
            <p className="text-sm font-semibold text-slate-900">
              {formatRs(b.totalAmount)}
            </p>
          </Link>
        ))}
      </div>
    </div>
  );
}
