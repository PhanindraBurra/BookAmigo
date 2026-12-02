import Link from "next/link";
import { redirect } from "next/navigation";
import { format } from "date-fns";
import { Star, Briefcase, Clock, Wallet } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { StatusBadge } from "@/components/StatusBadge";
import { formatRs } from "@/lib/money";

export default async function AgentDashboardPage() {
  const session = await getSession();
  if (!session) redirect("/agent/login");

  const agent = await db.agentProfile.findUnique({ where: { userId: session.userId } });
  if (!agent) redirect("/agent/login");

  const [pendingCount, activeCount, upcoming, completedBookings, workingDays] = await Promise.all([
    db.booking.count({ where: { agentId: agent.id, status: "AWAITING_AGENT" } }),
    db.booking.count({
      where: { agentId: agent.id, status: { in: ["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"] } },
    }),
    db.booking.findMany({
      where: { agentId: agent.id, status: { in: ["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"] } },
      include: { service: true, customer: { include: { customerProfile: true } } },
      orderBy: { scheduledAt: "asc" },
      take: 5,
    }),
    db.booking.findMany({ where: { agentId: agent.id, status: "COMPLETED" } }),
    db.availability.count({ where: { agentId: agent.id, active: true } }),
  ]);

  const netEarnings = completedBookings.reduce(
    (sum, b) => sum + Math.round((b.hourlyRate * b.durationMins) / 60),
    0
  );

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-xl font-bold text-slate-900">Welcome back, {agent.name.split(" ")[0]}</h1>

      {workingDays === 0 && (
        <Link
          href="/agent/profile#availability"
          className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900"
        >
          <span className="font-semibold">Set your working hours.</span> Customers can only book you on the days and
          times you work, and you haven&apos;t chosen any yet. Tap here to set them.
        </Link>
      )}

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <Stat icon={Briefcase} label="New requests" value={pendingCount} href="/agent/jobs?tab=requests" highlight={pendingCount > 0} />
        <Stat icon={Clock} label="Active jobs" value={activeCount} href="/agent/jobs?tab=active" />
        <Stat icon={Star} label="Rating" value={agent.ratingAvg.toFixed(1)} href="/agent/profile" />
        <Stat icon={Wallet} label="Total earned" value={formatRs(netEarnings)} href="/agent/earnings" />
      </div>

      <section>
        <div className="mb-2 flex items-center justify-between">
          <h2 className="font-semibold text-slate-900">Upcoming schedule</h2>
          <Link href="/agent/jobs?tab=active" className="text-sm text-teal-600 hover:underline">
            View all
          </Link>
        </div>
        <div className="flex flex-col gap-2">
          {upcoming.length === 0 && (
            <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
              No upcoming jobs.
            </p>
          )}
          {upcoming.map((b) => (
            <Link
              key={b.id}
              href={`/agent/jobs/${b.id}`}
              className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-3 hover:border-teal-400"
            >
              <div>
                <p className="font-medium text-slate-900">{b.service.name}</p>
                <p className="text-sm text-slate-500">
                  {b.customer.customerProfile?.name} &middot; {format(b.scheduledAt, "d MMM, h:mm a")}
                </p>
              </div>
              <StatusBadge status={b.status} />
            </Link>
          ))}
        </div>
      </section>
    </div>
  );
}

function Stat({
  icon: Icon,
  label,
  value,
  href,
  highlight,
}: {
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  value: string | number;
  href: string;
  highlight?: boolean;
}) {
  return (
    <Link
      href={href}
      className={`flex flex-col gap-1.5 rounded-xl border p-3 ${
        highlight ? "border-gold-500 bg-gold-50" : "border-slate-200 bg-white"
      }`}
    >
      <Icon className={`h-4 w-4 ${highlight ? "text-teal-600" : "text-slate-400"}`} />
      <span className="text-lg font-bold text-slate-900">{value}</span>
      <span className="text-xs text-slate-500">{label}</span>
    </Link>
  );
}
