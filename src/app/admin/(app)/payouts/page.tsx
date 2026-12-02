import { format } from "date-fns";
import { db } from "@/lib/db";
import { changedRecently, COMPLETED_AT, PAYOUT_HOLD_DAYS, payoutDestination, payoutTotals } from "@/lib/payouts";
import { MarkPaidForm } from "./MarkPaidForm";
import { formatRs } from "@/lib/money";

export default async function AdminPayoutsPage() {
  const agents = await db.agentProfile.findMany({
    include: {
      user: { select: { phone: true } },
      // Cash jobs are paid to the agent directly, so only online ones are owed.
      bookings: {
        where: { status: "COMPLETED", payment: { method: "ONLINE" } },
        select: { hourlyRate: true, durationMins: true, statusEvents: COMPLETED_AT },
      },
      payouts: { orderBy: { createdAt: "desc" } },
    },
    orderBy: { name: "asc" },
  });

  const rows = agents
    .map((agent) => ({
      agent,
      ...payoutTotals(agent.bookings, agent.payouts),
      destination: payoutDestination(agent),
      lastPayout: agent.payouts[0] ?? null,
    }))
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
            {rows.map(({ agent, owed, onHold, toRecover, paidOut, destination, lastPayout }) => (
              <tr key={agent.id} className="border-t border-slate-100 align-top">
                <td className="px-4 py-2.5">
                  <p className="font-medium text-slate-900">{agent.name}</p>
                  <p className="text-xs text-slate-400">{agent.user.phone}</p>
                </td>
                <td className="px-4 py-2.5">
                  <p className="font-semibold text-slate-900">{formatRs(owed)}</p>
                  {onHold > 0 && <p className="text-xs text-slate-500">+ {formatRs(onHold)} on hold</p>}
                  {toRecover > 0 && (
                    <p className="text-xs font-medium text-rose-600">
                      {formatRs(toRecover)} to recover from next payout
                    </p>
                  )}
                </td>
                <td className="px-4 py-2.5 text-xs">
                  {destination ? (
                    <>
                      <p className="text-slate-700">{destination.label}</p>
                      {changedRecently(agent.payoutDetailsUpdatedAt) && (
                        <p className="mt-0.5 font-medium text-amber-700">
                          Changed {format(agent.payoutDetailsUpdatedAt!, "d MMM, h:mm a")}: confirm with the
                          professional by phone before paying.
                        </p>
                      )}
                    </>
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
