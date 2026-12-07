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
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-slate-900">Payouts</h1>
        <a
          href="/admin/reports/export?type=payouts"
          className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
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

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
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
              <tr key={agent.id} className="border-t border-slate-100 align-top">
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
