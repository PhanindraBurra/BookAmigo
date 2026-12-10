import { format } from "date-fns";
import { db } from "@/lib/db";
import { PAYOUT_HOLD_DAYS, payoutDestination, payoutTotals } from "@/lib/payouts";
import { MarkPaidForm } from "./MarkPaidForm";
import { formatRs } from "@/lib/money";

export default async function AdminPayoutsPage() {
  const [agents, allPayouts] = await Promise.all([
    db.agentProfile.findMany({
      include: {
        user: { select: { phone: true } },
      },
      orderBy: { name: "asc" },
    }),
    db.payout.findMany({ orderBy: { createdAt: "desc" } }),
  ]);

  const payoutsByAgent = new Map<string, typeof allPayouts>();
  for (const p of allPayouts) {
    const list = payoutsByAgent.get(p.agentId) ?? [];
    list.push(p);
    payoutsByAgent.set(p.agentId, list);
  }

  const rows = agents
    .map((agent) => {
      const agentPayouts = payoutsByAgent.get(agent.userId) ?? [];
      const totals = payoutTotals(agentPayouts);
      return {
        agent,
        owed: totals.pendingPaise,
        paidOut: totals.paidPaise,
        destination: agent.payoutAccount ? payoutDestination(agent.payoutAccount) : null,
        lastPayout: agentPayouts[0] ?? null,
      };
    })
    .sort((a, b) => b.owed - a.owed);
  const totalDue = rows.reduce((s, r) => s + r.owed, 0);

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Finance operations</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Professional payouts</h1><p className="mt-1 text-sm text-slate-500">Review payable balances and record verified transfers.</p></div>
        <a
          href="/admin/reports/export?type=payouts"
          className="rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#132352]"
        >
          Download CSV
        </a>
      </div>
      <p className="text-sm text-slate-500">
        Total due: <span className="font-semibold text-slate-900">{formatRs(totalDue)}</span>. Send each amount by
        UPI or bank transfer from the company account, then enter the transaction reference and click Mark paid.{" "}
        {`Jobs become payable ${PAYOUT_HOLD_DAYS} days after completion, once the customer’s complaint window has passed.`}{" "}
        To take a refunded job out of a payout, set its booking to Refunded or Disputed.
      </p>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Professional</th>
              <th className="px-4 py-2.5">Due</th>
              <th className="px-4 py-2.5">Pay to</th>
              <th className="px-4 py-2.5">Paid so far</th>
              <th className="px-4 py-2.5">Last payout</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {rows.map(({ agent, owed, paidOut, destination, lastPayout }) => (
              <tr key={agent.id} className="border-t border-[#F1EBDD] align-top transition hover:bg-[#FFFCF5]">
                <td className="px-4 py-2.5">
                  <p className="font-medium text-slate-900">{agent.name}</p>
                  <p className="text-xs text-slate-400">{agent.user.phone}</p>
                </td>
                <td className="px-4 py-2.5">
                  <p className="font-semibold text-slate-900">{formatRs(owed)}</p>
                </td>
                <td className="px-4 py-2.5 text-xs">
                  {destination ? (
                    <p className="text-slate-700">{destination}</p>
                  ) : (
                    <span className="text-rose-600">No payout details yet</span>
                  )}
                </td>
                <td className="px-4 py-2.5 text-slate-500">{formatRs(paidOut)}</td>
                <td className="px-4 py-2.5 text-xs text-slate-500">
                  {lastPayout ? (
                    <>
                      {format(lastPayout.createdAt, "d MMM yyyy")}
                      {lastPayout.reference && <p>Ref {lastPayout.reference}</p>}
                    </>
                  ) : (
                    "—"
                  )}
                </td>
                <td className="px-4 py-2.5">
                  {owed > 0 && destination && <MarkPaidForm agentId={agent.id} amount={owed} />}
                </td>
              </tr>
            ))}
            {rows.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-6 text-center text-slate-400">
                  No professionals yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
