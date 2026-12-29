import { format } from "date-fns";
import { Activity, ArrowUpRight, Banknote, CalendarCheck, CircleAlert, ShieldCheck, Users } from "lucide-react";
import Link from "next/link";
import { db } from "@/lib/db";
import { formatRs } from "@/lib/money";

export default async function AdminDashboardPage() {
  // Single-pass escalation + consolidated aggregate query for millisecond Admin Dashboard renders
  await db.$executeRawUnsafe(`SELECT public.bookamigo_escalate_expired_queue_bookings()`).catch(() => null);

  const [kpiRows, recent] = await Promise.all([
    db.$queryRawUnsafe<
      Array<{
        customers: number;
        approved_agents: number;
        pending_agents: number;
        bookings_total: number;
        bookings_active: number;
        bookings_completed: number;
        bookings_cancelled: number;
        bookings_escalated: number;
        gbv_paise: string | number;
        open_disputes: number;
        pending_payouts_paise: string | number;
        active_services: number;
        extra_work_pending: number;
      }>
    >(`
      SELECT
        (SELECT COUNT(*)::int FROM public."User" WHERE role = 'CUSTOMER') AS customers,
        (SELECT COUNT(*)::int FROM public."AgentProfile" WHERE "verificationStatus" = 'APPROVED') AS approved_agents,
        (SELECT COUNT(*)::int FROM public."AgentProfile" WHERE "verificationStatus" = 'PENDING') AS pending_agents,
        (SELECT COUNT(*)::int FROM public."Booking") AS bookings_total,
        (SELECT COUNT(*)::int FROM public."Booking" WHERE status IN ('PENDING','PENDING_PAYMENT','AWAITING_AGENT','ACCEPTED','CONFIRMED','ASSIGNED','IN_PROGRESS','DISPUTED')) AS bookings_active,
        (SELECT COUNT(*)::int FROM public."Booking" WHERE status = 'COMPLETED') AS bookings_completed,
        (SELECT COUNT(*)::int FROM public."Booking" WHERE status IN ('CANCELLED','REJECTED')) AS bookings_cancelled,
        (SELECT COUNT(*)::int FROM public."Booking" WHERE status = 'AWAITING_AGENT' AND "needsAdminAllocation" = true AND "agentId" IS NULL) AS bookings_escalated,
        (SELECT COALESCE(SUM("totalAmount"), 0)::bigint FROM public."Booking" WHERE status NOT IN ('PENDING_PAYMENT','REJECTED','CANCELLED')) AS gbv_paise,
        (SELECT COUNT(*)::int FROM public."Dispute" WHERE status = 'OPEN') AS open_disputes,
        (SELECT COALESCE(SUM(amount), 0)::bigint FROM public."Payout" WHERE status IN ('PENDING','PROCESSING')) AS pending_payouts_paise,
        (SELECT COUNT(*)::int FROM public."Service" WHERE "isActive" = true) AS active_services,
        COALESCE((SELECT COUNT(*)::int FROM public."ExtraWorkReport" WHERE status = 'PENDING_ADMIN_REVIEW'), 0) AS extra_work_pending
    `),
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

  const kpi = kpiRows[0];
  const customers = Number(kpi?.customers ?? 0);
  const approved = Number(kpi?.approved_agents ?? 0);
  const pending = Number(kpi?.pending_agents ?? 0);
  const bookings = Number(kpi?.bookings_total ?? 0);
  const active = Number(kpi?.bookings_active ?? 0);
  const completed = Number(kpi?.bookings_completed ?? 0);
  const cancelled = Number(kpi?.bookings_cancelled ?? 0);
  const escalatedCount = Number(kpi?.bookings_escalated ?? 0);
  const gbvTotal = Number(kpi?.gbv_paise ?? 0);
  const disputes = Number(kpi?.open_disputes ?? 0);
  const pendingPayoutsAmount = Number(kpi?.pending_payouts_paise ?? 0);
  const activeServices = Number(kpi?.active_services ?? 0);
  const extraWorkPending = Number(kpi?.extra_work_pending ?? 0);

  const statusRows = [
    { label: "Active now", value: active, tone: "bg-[#F4B624]", icon: Activity },
    { label: "Completed", value: completed, tone: "bg-[#7CC69A]", icon: ShieldCheck },
    { label: "Cancelled / rejected", value: cancelled, tone: "bg-[#E99595]", icon: CircleAlert },
  ];
  const metrics = [
    ["Customers", customers, Users], ["Professionals", approved, ShieldCheck], ["Bookings", bookings, CalendarCheck], ["Pending payouts", formatRs(pendingPayoutsAmount), Banknote],
  ] as const;

  return (
    <div className="flex min-w-0 flex-col gap-6">
      <section className="relative overflow-hidden rounded-[28px] bg-[#0B1739] px-6 py-7 text-[#FAF6EE] shadow-[0_18px_50px_rgba(11,23,57,0.18)] sm:px-8 sm:py-8">
        <div className="pointer-events-none absolute -right-16 -top-24 h-64 w-64 rounded-full border-[28px] border-[#F4B624]/15" />
        <div className="relative flex flex-col justify-between gap-7 lg:flex-row lg:items-end">
          <div className="max-w-2xl">
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#FFD25A]">BookAmigo operations</p>
            <h1 className="mt-3 text-4xl font-semibold tracking-[-0.04em] sm:text-5xl">The marketplace, at a glance.</h1>
            <p className="mt-3 max-w-xl text-sm leading-6 text-[#EDE4D3]/75">Watch demand, supply and service quality move across Rajahmundry from one calm operational workspace.</p>
          </div>
          <Link href="/admin/bookings" className="inline-flex w-fit items-center gap-2 rounded-xl bg-[#F4B624] px-4 py-3 text-sm font-semibold text-[#0B1739] shadow-[0_8px_20px_rgba(244,182,36,0.2)] transition hover:bg-[#FFD25A]">Review bookings <ArrowUpRight className="h-4 w-4" /></Link>
        </div>
        <div className="relative mt-8 grid min-w-0 gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {metrics.map(([label, value, Icon], index) => <div key={label} className="rounded-2xl border border-white/10 bg-white/[0.08] p-4 backdrop-blur-sm"><div className="flex items-center justify-between"><p className="text-xs font-medium text-[#EDE4D3]/70">{label}</p><Icon className={index === 0 ? "h-4 w-4 text-[#FFD25A]" : "h-4 w-4 text-[#FAF6EE]/70"} /></div><p className="mt-3 text-2xl font-semibold tracking-tight">{value}</p></div>)}
        </div>
      </section>

      <section className="grid min-w-0 gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(280px,0.42fr)]">
        <div className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)] sm:p-6">
          <div className="flex items-start justify-between gap-4"><div><p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#9B6A00]">Current flow</p><h2 className="mt-1 text-xl font-semibold text-[#0B1739]">Booking health</h2></div><span className="rounded-xl bg-[#FAF6EE] p-2 text-[#0B1739]"><CalendarCheck className="h-5 w-5" /></span></div>
          <div className="mt-6 grid gap-3 sm:grid-cols-3">{statusRows.map(({ label, value, tone, icon: Icon }) => <div key={label} className="rounded-2xl bg-[#FAF6EE] p-4"><div className="flex items-center justify-between"><span className={`h-2.5 w-2.5 rounded-full ${tone}`} /><Icon className="h-4 w-4 text-[#132352]/55" /></div><p className="mt-5 text-2xl font-semibold text-[#0B1739]">{value}</p><p className="mt-1 text-xs text-slate-500">{label}</p></div>)}</div>
          <div className="mt-6 flex items-center justify-between border-t border-[#F1EBDD] pt-4"><p className="text-sm text-slate-500">Gross booking value <span className="ml-2 font-semibold text-[#0B1739]">{formatRs(gbvTotal)}</span></p><Link href="/admin/bookings" className="text-sm font-semibold text-[#9B6A00] hover:underline">Open bookings</Link></div>
        </div>
        <div className="rounded-2xl bg-[#EDE4D3] p-5 sm:p-6">
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#9B6A00]">Attention centre</p>
          <h2 className="mt-1 text-xl font-semibold text-[#0B1739]">Keep service moving.</h2>
          <div className="mt-5 space-y-2">
            <Link href="/admin/bookings?filter=NEEDS_ALLOCATION" className={`flex items-center justify-between rounded-xl px-4 py-3 text-sm font-medium ${escalatedCount > 0 ? "border border-[#F4B624] bg-[#FEF3C7] text-[#92400E]" : "bg-white/70 text-[#0B1739] hover:bg-white"}`}>
              <span>Unassigned bookings (&gt;15m)</span>
              <b>{escalatedCount}</b>
            </Link>
            <Link href="/admin/agents?status=PENDING" className="flex items-center justify-between rounded-xl bg-white/70 px-4 py-3 text-sm font-medium text-[#0B1739] hover:bg-white"><span>Professionals pending review</span><b>{pending}</b></Link>
            <Link href="/admin/payouts" className="flex items-center justify-between rounded-xl bg-white/70 px-4 py-3 text-sm font-medium text-[#0B1739] hover:bg-white"><span>Extra work reports pending</span><b>{extraWorkPending}</b></Link>
            <Link href="/admin/disputes" className="flex items-center justify-between rounded-xl bg-white/70 px-4 py-3 text-sm font-medium text-[#0B1739] hover:bg-white"><span>Open disputes</span><b>{disputes}</b></Link>
            <Link href="/admin/services" className="flex items-center justify-between rounded-xl bg-white/70 px-4 py-3 text-sm font-medium text-[#0B1739] hover:bg-white"><span>Active service items</span><b>{activeServices}</b></Link>
          </div>
        </div>
      </section>

      <section className="min-w-0 overflow-hidden rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]"><div className="flex items-center justify-between border-b border-[#EDE4D3] px-5 py-4 sm:px-6"><div><p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#9B6A00]">Live queue</p><h2 className="mt-1 text-xl font-semibold text-[#0B1739]">Latest bookings</h2></div><Link href="/admin/bookings" className="text-sm font-semibold text-[#9B6A00] hover:underline">View all</Link></div><div className="overflow-x-auto"><table className="w-full min-w-[620px] text-left text-sm"><thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500"><tr><th className="px-5 py-3 font-semibold">Service</th><th className="px-5 py-3 font-semibold">Customer</th><th className="px-5 py-3 font-semibold">Created</th><th className="px-5 py-3 text-right font-semibold">Value</th><th className="px-5 py-3 text-right font-semibold">Status</th></tr></thead><tbody>{recent.map((booking) => <tr key={booking.id} className="border-t border-[#F1EBDD] hover:bg-[#FFFCF5]"><td className="px-5 py-4 font-semibold text-[#0B1739]">{booking.service.name}</td><td className="px-5 py-4 text-slate-500">{booking.customer.customerProfile?.name ?? "Customer"}</td><td className="px-5 py-4 text-slate-500">{format(booking.createdAt, "d MMM, h:mm a")}</td><td className="px-5 py-4 text-right font-semibold text-[#0B1739]">{formatRs(booking.totalAmount)}</td><td className="px-5 py-4 text-right"><span className="rounded-full bg-[#EDE4D3] px-2.5 py-1 text-[11px] font-semibold uppercase tracking-wide text-[#132352]">{booking.status.replaceAll("_", " ")}</span></td></tr>)}{recent.length===0 && <tr><td colSpan={5} className="px-5 py-12 text-center text-sm text-slate-500">No bookings recorded yet.</td></tr>}</tbody></table></div></section>
    </div>
  );
}
