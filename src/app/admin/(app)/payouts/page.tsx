import { format } from "date-fns";
import { db } from "@/lib/db";
import { PAYOUT_HOLD_DAYS, payoutDestination, payoutTotals } from "@/lib/payouts";
import { MarkPaidForm } from "./MarkPaidForm";
import { updateExtraWorkReportStatus } from "./actions";
import { formatRs } from "@/lib/money";

export default async function AdminPayoutsPage() {
  const [agents, allPayouts, escrowRows, extraWorkReports, deductionRows] = await Promise.all([
    db.agentProfile.findMany({
      include: {
        user: { select: { phone: true } },
      },
      orderBy: { name: "asc" },
    }),
    db.payout.findMany({ orderBy: { createdAt: "desc" } }),
    db.$queryRawUnsafe<
      Array<{
        bookingId: string;
        status: string;
        totalPaidPaise: number;
        serviceFeePaise: number;
        platformFeePaise: number;
        heldAt: Date | string;
        splitAt: Date | string | null;
      }>
    >(
      `SELECT "bookingId", status, "totalPaidPaise", "serviceFeePaise", "platformFeePaise", "heldAt", "splitAt"
       FROM public."EscrowSplitLedger"
       ORDER BY "createdAt" DESC
       LIMIT 25`,
    ).catch(() => []),
    db.$queryRawUnsafe<
      Array<{
        id: string;
        bookingId: string;
        workDescription: string;
        extraPaidPaise: number;
        status: string;
        createdAt: Date | string;
        customerName: string | null;
        agentName: string | null;
      }>
    >(
      `SELECT r.id, r."bookingId", r."workDescription", r."extraPaidPaise", r.status, r."createdAt",
              COALESCE(cp.name, cu.name, cu.phone, 'Customer') AS "customerName",
              ap.name AS "agentName"
       FROM public."ExtraWorkReport" r
       LEFT JOIN public."User" cu ON cu.id = r."customerId"
       LEFT JOIN public."CustomerProfile" cp ON cp."userId" = r."customerId"
       LEFT JOIN public."AgentProfile" ap ON ap.id = r."agentId"
       ORDER BY r."createdAt" DESC
       LIMIT 50`,
    ).catch(() => []),
    db.$queryRawUnsafe<Array<{ agentId: string; totalDeductionPaise: number }>>(
      `SELECT "agentId", COALESCE(SUM(ABS("netEarningPaise")), 0)::int AS "totalDeductionPaise"
       FROM public."AgentEarningEntry"
       WHERE "entryType" = 'EXTRA_WORK_RECOVERY_DEDUCTION'
         AND status <> 'DISMISSED'
       GROUP BY "agentId"`,
    ).catch(() => []),
  ]);

  const deductionByAgentId = new Map<string, number>(
    deductionRows.map((d) => [d.agentId, Number(d.totalDeductionPaise ?? 0)]),
  );

  const escrowHeldPaise = escrowRows
    .filter((e) => e.status === "HELD_IN_ADMIN_WALLET")
    .reduce((s, e) => s + Number(e.totalPaidPaise ?? 0), 0);
  const adminPlatformFeePaise = escrowRows
    .filter((e) => e.status === "SPLIT_COMPLETED")
    .reduce((s, e) => s + Number(e.platformFeePaise ?? 0), 0);
  const agentSplitReleasedPaise = escrowRows
    .filter((e) => e.status === "SPLIT_COMPLETED")
    .reduce((s, e) => s + Number(e.serviceFeePaise ?? 0), 0);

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
      const deductionPaise = deductionByAgentId.get(agent.id) ?? 0;
      const netOwed = Math.max(0, totals.pendingPaise - deductionPaise);
      return {
        agent,
        owed: netOwed,
        grossOwed: totals.pendingPaise,
        deductionPaise,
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
      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-2xl border border-[#EDE4D3] bg-[#0B1739] p-5 text-white shadow-sm">
          <p className="text-xs font-semibold uppercase tracking-wide text-[#F4C430]">Admin Escrow Wallet (Held)</p>
          <p className="mt-2 text-2xl font-bold">{formatRs(escrowHeldPaise)}</p>
          <p className="mt-1 text-xs text-slate-300">Prepaid online bookings awaiting completion (no COD).</p>
        </div>
        <div className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-sm">
          <p className="text-xs font-semibold uppercase tracking-wide text-[#B8860B]">Admin Platform Fee (15%)</p>
          <p className="mt-2 text-2xl font-bold text-[#0B1739]">{formatRs(adminPlatformFeePaise)}</p>
          <p className="mt-1 text-xs text-slate-500">Retained in Admin account after completion split.</p>
        </div>
        <div className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-sm">
          <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700">Agent Service Fees Split</p>
          <p className="mt-2 text-2xl font-bold text-[#0B1739]">{formatRs(agentSplitReleasedPaise)}</p>
          <p className="mt-1 text-xs text-slate-500">0% commission deducted · Weekly Saturday settlement.</p>
        </div>
      </div>

      {escrowRows.length > 0 && (
        <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
          <div className="border-b border-[#F1EBDD] px-4 py-3">
            <h2 className="text-sm font-semibold text-[#0B1739]">Recent Prepaid Escrow &amp; Split Ledger</h2>
          </div>
          <table className="w-full text-left text-sm">
            <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-4 py-2.5">Booking</th>
                <th className="px-4 py-2.5">Status</th>
                <th className="px-4 py-2.5">Total Paid</th>
                <th className="px-4 py-2.5">Platform Fee (15%)</th>
                <th className="px-4 py-2.5">Agent Service Fee</th>
              </tr>
            </thead>
            <tbody>
              {escrowRows.map((row) => (
                <tr key={row.bookingId} className="border-t border-[#F1EBDD]">
                  <td className="px-4 py-2.5 font-mono text-xs text-slate-700">#{row.bookingId.slice(-8).toUpperCase()}</td>
                  <td className="px-4 py-2.5 text-xs font-semibold text-[#0B1739]">{row.status.replaceAll("_", " ")}</td>
                  <td className="px-4 py-2.5">{formatRs(Number(row.totalPaidPaise ?? 0))}</td>
                  <td className="px-4 py-2.5 text-[#B8860B] font-medium">{formatRs(Number(row.platformFeePaise ?? 0))}</td>
                  <td className="px-4 py-2.5 text-emerald-700 font-medium">{formatRs(Number(row.serviceFeePaise ?? 0))}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div id="extra-work-reports" className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <div className="border-b border-[#F1EBDD] px-4 py-3">
          <h2 className="text-sm font-semibold text-[#0B1739]">Customer Extra Work Reports (Deducted from Agent Next Work)</h2>
          <p className="text-xs text-slate-500">Post-completion extra work reported by customers is automatically queued as a deduction against the agent&apos;s next payout.</p>
        </div>
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Booking</th>
              <th className="px-4 py-2.5">Customer / Agent</th>
              <th className="px-4 py-2.5">Extra Work Reported</th>
              <th className="px-4 py-2.5">Extra Paid</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5">Actions</th>
            </tr>
          </thead>
          <tbody>
            {extraWorkReports.map((rep) => (
              <tr key={rep.id} className="border-t border-[#F1EBDD] align-top">
                <td className="px-4 py-2.5 font-mono text-xs text-slate-700">#{rep.bookingId.slice(-8).toUpperCase()}</td>
                <td className="px-4 py-2.5 text-xs">
                  <p className="font-medium text-[#0B1739]">{rep.customerName ?? "Customer"}</p>
                  <p className="text-slate-500">Agent: {rep.agentName ?? "—"}</p>
                </td>
                <td className="max-w-sm px-4 py-2.5 text-xs text-slate-700">{rep.workDescription}</td>
                <td className="px-4 py-2.5 font-semibold text-rose-700">{formatRs(Number(rep.extraPaidPaise ?? 0))}</td>
                <td className="px-4 py-2.5 text-xs font-semibold text-[#0B1739]">{rep.status.replaceAll("_", " ")}</td>
                <td className="space-x-2 whitespace-nowrap px-4 py-2.5 text-xs">
                  {rep.status !== "DEDUCTED_FROM_NEXT_WORK" && (
                    <form action={updateExtraWorkReportStatus.bind(null, rep.id, "DEDUCTED_FROM_NEXT_WORK")} className="inline">
                      <button className="rounded-lg bg-[#0B1739] px-2.5 py-1 font-semibold text-white hover:bg-[#132352]">Mark Deducted</button>
                    </form>
                  )}
                  {rep.status !== "DISMISSED" && (
                    <form action={updateExtraWorkReportStatus.bind(null, rep.id, "DISMISSED")} className="inline">
                      <button className="rounded-lg border border-slate-200 px-2.5 py-1 font-medium text-slate-600 hover:bg-slate-50">Dismiss</button>
                    </form>
                  )}
                </td>
              </tr>
            ))}
            {extraWorkReports.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-5 text-center text-xs text-slate-400">
                  No extra work reports submitted by customers yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <p className="text-sm text-slate-500">
        Total due: <span className="font-semibold text-slate-900">{formatRs(totalDue)}</span>. Send each amount by
        UPI or bank transfer from the company account every Saturday (0% provider commission), then enter the transaction
        reference and click Mark paid.{" "}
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
            {rows.map(({ agent, owed, deductionPaise, paidOut, destination, lastPayout }) => (
              <tr key={agent.id} className="border-t border-[#F1EBDD] align-top transition hover:bg-[#FFFCF5]">
                <td className="px-4 py-2.5">
                  <p className="font-medium text-slate-900">{agent.name}</p>
                  <p className="text-xs text-slate-400">{agent.user.phone}</p>
                </td>
                <td className="px-4 py-2.5">
                  <p className="font-semibold text-slate-900">{formatRs(owed)}</p>
                  {deductionPaise > 0 && (
                    <p className="text-[11px] font-medium text-rose-700">
                      −{formatRs(deductionPaise)} extra-work deduction
                    </p>
                  )}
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
