import { db } from "@/lib/db";
import { formatRs } from "@/lib/money";

export default async function AdminDashboardPage() {
  const [
    totalCustomers,
    activeAgents,
    pendingAgents,
    totalBookings,
    cancelledBookings,
    openDisputes,
    gbvAgg,
  ] = await Promise.all([
    db.user.count({ where: { role: "CUSTOMER" } }),
    db.agentProfile.count({ where: { verificationStatus: "APPROVED" } }),
    db.agentProfile.count({ where: { verificationStatus: "PENDING" } }),
    db.booking.count(),
    db.booking.count({ where: { status: { in: ["CANCELLED", "REJECTED"] } } }),
    db.dispute.count({ where: { status: "OPEN" } }),
    db.booking.aggregate({
      _sum: { totalAmount: true },
      where: { status: { notIn: ["PENDING_PAYMENT", "REJECTED", "CANCELLED"] } },
    }),
  ]);

  const cards = [
    { label: "Total customers", value: totalCustomers },
    { label: "Active agents", value: activeAgents },
    { label: "Agents pending review", value: pendingAgents, highlight: pendingAgents > 0 },
    { label: "Total bookings", value: totalBookings },
    { label: "Cancelled / rejected", value: cancelledBookings },
    { label: "Open disputes", value: openDisputes, highlight: openDisputes > 0 },
    { label: "Gross booking value", value: formatRs(gbvAgg._sum.totalAmount ?? 0) },
  ];

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-xl font-bold text-slate-900">Dashboard</h1>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
        {cards.map((c) => (
          <div
            key={c.label}
            className={`rounded-xl border p-4 ${
              c.highlight ? "border-amber-300 bg-amber-50" : "border-slate-200 bg-white"
            }`}
          >
            <p className="text-2xl font-bold text-slate-900">{c.value}</p>
            <p className="text-sm text-slate-500">{c.label}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
