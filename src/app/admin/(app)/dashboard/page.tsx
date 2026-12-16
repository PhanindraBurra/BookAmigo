import { db } from "@/lib/db";
import { formatRs } from "@/lib/money";
import { format } from "date-fns";
import { Activity, ArrowUpRight, Banknote, CalendarCheck, CircleAlert, ShieldCheck, Users } from "lucide-react";
import Link from "next/link";

export default async function AdminDashboardPage() {
  const [
    totalCustomers,
    activeAgents,
    pendingAgents,
    totalBookings,
    activeBookings,
    completedBookings,
    cancelledBookings,
    openDisputes,
    pendingPayouts,
    gbvAgg,
    recentBookings,
  ] = await Promise.all([
    db.user.count({ where: { role: "CUSTOMER" } }),
    db.agentProfile.count({ where: { verificationStatus: "APPROVED" } }),
    db.agentProfile.count({ where: { verificationStatus: "PENDING" } }),
    db.booking.count(),
    db.booking.count({ where: { status: { in: ["PENDING", "PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED", "CONFIRMED", "ASSIGNED", "IN_PROGRESS", "DISPUTED"] } } }),
    db.booking.count({ where: { status: "COMPLETED" } }),
    db.booking.count({ where: { status: { in: ["CANCELLED", "REJECTED"] } } }),
    db.dispute.count({ where: { status: "OPEN" } }),
    db.payout.aggregate({ _sum: { amount: true }, where: { status: { in: ["PENDING", "PROCESSING"] } } }),
    db.booking.aggregate({
      _sum: { totalAmount: true },
      where: { status: { notIn: ["PENDING_PAYMENT", "REJECTED", "CANCELLED"] } },
    }),
    db.booking.findMany({
      orderBy: { createdAt: "desc" },
      take: 6,
      select: {
        id: true,
        createdAt: true,
        status: true,
        totalAmount: true,
        service: { select: { name: true } },
        customer: { select: { customerProfile: { select: { name: true } } } },
      },
    }),
  ]);

  const cards = [
    { label: "Customers", value: totalCustomers, icon: Users, tone: "navy" },
    { label: "Approved professionals", value: activeAgents, icon: ShieldCheck, tone: "gold" },
    { label: "Bookings", value: totalBookings, icon: CalendarCheck, tone: "cream" },
    { label: "Gross booking value", value: formatRs(gbvAgg._sum.totalAmount ?? 0), icon: ArrowUpRight, tone: "gold" },
    { label: "Active bookings", value: activeBookings, icon: Activity, tone: "cream" },
    { label: "Completed bookings", value: completedBookings, icon: ShieldCheck, tone: "cream" },
    { label: "Pending payouts", value: formatRs(pendingPayouts._sum.amount ?? 0), icon: Banknote, tone: "gold" },
  ];

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">BookAmigo operations</p>
          <h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Good morning, admin.</h1>
          <p className="mt-1 text-sm text-slate-500">A live view of demand, supply and service quality.</p>
        </div>
        <Link href="/admin/bookings" className="inline-flex items-center gap-2 rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#132352]">
          Review bookings <ArrowUpRight className="h-4 w-4" />
        </Link>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {cards.map((c) => (
          <div key={c.label} className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
            <div className="flex items-center justify-between">
              <p className="text-sm font-medium text-slate-500">{c.label}</p>
              <span className={`rounded-xl p-2 ${c.tone === "navy" ? "bg-[#0B1739] text-[#FFD25A]" : c.tone === "gold" ? "bg-[#FFF2C7] text-[#A56D00]" : "bg-[#FAF6EE] text-[#0B1739]"}`}><c.icon className="h-4 w-4" /></span>
            </div>
            <p className="mt-4 text-3xl font-semibold tracking-tight text-[#0B1739]">{c.value}</p>
          </div>
        ))}
      </div>
      <div className="grid gap-5 lg:grid-cols-[1.35fr_0.65fr]">
        <section className="rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
          <div className="flex items-center justify-between border-b border-[#EDE4D3] px-5 py-4">
            <div><h2 className="font-semibold text-[#0B1739]">Latest bookings</h2><p className="text-xs text-slate-500">Most recent customer activity</p></div>
            <Link href="/admin/bookings" className="text-xs font-semibold text-[#A56D00] hover:underline">View all</Link>
          </div>
          <div className="divide-y divide-[#F1EBDD]">
            {recentBookings.map((booking) => (
              <div key={booking.id} className="flex items-center justify-between gap-3 px-5 py-4">
                <div className="min-w-0"><p className="truncate text-sm font-semibold text-[#0B1739]">{booking.service.name}</p><p className="mt-1 text-xs text-slate-500">{booking.customer.customerProfile?.name ?? "Customer"} · {format(booking.createdAt, "d MMM, h:mm a")}</p></div>
                <div className="text-right"><p className="text-sm font-semibold text-[#0B1739]">{formatRs(booking.totalAmount)}</p><p className="text-[11px] font-medium uppercase tracking-wide text-slate-400">{booking.status.replaceAll("_", " ")}</p></div>
              </div>
            ))}
            {recentBookings.length === 0 && <p className="px-5 py-10 text-center text-sm text-slate-400">No bookings recorded yet.</p>}
          </div>
        </section>
        <section className="rounded-2xl border border-[#EDE4D3] bg-[#0B1739] p-5 text-white shadow-[0_8px_30px_rgba(11,23,57,0.12)]">
          <div className="flex items-start justify-between"><div><h2 className="font-semibold">Needs attention</h2><p className="mt-1 text-xs text-white/60">Keep service quality moving.</p></div><CircleAlert className="h-5 w-5 text-[#FFD25A]" /></div>
          <div className="mt-6 space-y-3">
            <Link href="/admin/agents?status=PENDING" className="flex items-center justify-between rounded-xl bg-white/10 px-4 py-3 hover:bg-white/15"><span className="text-sm">Professionals pending review</span><span className="font-semibold text-[#FFD25A]">{pendingAgents}</span></Link>
            <Link href="/admin/disputes" className="flex items-center justify-between rounded-xl bg-white/10 px-4 py-3 hover:bg-white/15"><span className="text-sm">Open disputes</span><span className="font-semibold text-[#FFD25A]">{openDisputes}</span></Link>
            <Link href="/admin/bookings?status=CANCELLED" className="flex items-center justify-between rounded-xl bg-white/10 px-4 py-3 hover:bg-white/15"><span className="text-sm">Cancelled / rejected</span><span className="font-semibold text-[#FFD25A]">{cancelledBookings}</span></Link>
          </div>
        </section>
      </div>
    </div>
  );
}
