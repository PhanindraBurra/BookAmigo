import Link from "next/link";
import { redirect } from "next/navigation";
import { format } from "date-fns";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { StatusBadge } from "@/components/StatusBadge";
import type { BookingStatus } from "@/generated/prisma/client";
import { formatRs } from "@/lib/money";

const REQUESTS: BookingStatus[] = ["AWAITING_AGENT"];
const ACTIVE: BookingStatus[] = ["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"];
const DONE: BookingStatus[] = ["COMPLETED", "REJECTED", "CANCELLED", "REFUNDED"];

export default async function AgentJobsPage({
  searchParams,
}: {
  searchParams: Promise<{ tab?: string }>;
}) {
  const session = await getSession();
  if (!session) redirect("/agent/login");

  const { tab = "requests" } = await searchParams;
  const statuses = tab === "active" ? ACTIVE : tab === "done" ? DONE : REQUESTS;

  const agent = await db.agentProfile.findUnique({ where: { userId: session.userId } });
  if (!agent) redirect("/agent/login");

  const bookings = await db.booking.findMany({
    where: { agentId: agent.id, status: { in: statuses } },
    include: { service: true, address: true, customer: { include: { customerProfile: true } } },
    orderBy: { scheduledAt: "asc" },
  });

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold text-slate-900">Jobs</h1>

      <div className="flex gap-2 text-sm">
        {[
          { key: "requests", label: "Requests" },
          { key: "active", label: "Active" },
          { key: "done", label: "History" },
        ].map((t) => (
          <Link
            key={t.key}
            href={`/agent/jobs?tab=${t.key}`}
            className={`rounded-full px-3 py-1.5 ${
              tab === t.key ? "bg-teal-600 text-white" : "border border-slate-200 bg-white text-slate-600"
            }`}
          >
            {t.label}
          </Link>
        ))}
      </div>

      <div className="flex flex-col gap-2">
        {bookings.length === 0 && (
          <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            Nothing here yet.
          </p>
        )}
        {bookings.map((b) => (
          <Link
            key={b.id}
            href={`/agent/jobs/${b.id}`}
            className="flex flex-col gap-1.5 rounded-xl border border-slate-200 bg-white p-3 hover:border-teal-400"
          >
            <div className="flex items-center justify-between">
              <p className="font-medium text-slate-900">{b.service.name}</p>
              <StatusBadge status={b.status} />
            </div>
            <p className="text-sm text-slate-500">
              {b.customer.customerProfile?.name ?? "Customer"} &middot;{" "}
              {format(b.scheduledAt, "d MMM, h:mm a")} &middot; {b.durationMins} mins
            </p>
            <p className="text-sm text-slate-500">{b.address.city}</p>
            <p className="text-sm font-semibold text-slate-900">
              Est. earnings {formatRs(Math.round((b.hourlyRate * b.durationMins) / 60))}
            </p>
          </Link>
        ))}
      </div>
    </div>
  );
}
