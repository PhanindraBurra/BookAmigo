import { redirect } from "next/navigation";
import { format } from "date-fns";
import { db } from "@/lib/db";
import { selectVerifiedOrLatestPayment } from "@/lib/razorpay";
import { getSession } from "@/lib/auth";
import Link from "next/link";
import { PLATFORM_FEE_RATE } from "@/lib/pricing";
import { COMPLETED_AT, PAYOUT_HOLD_DAYS, payoutDestination, payoutTotals } from "@/lib/payouts";
import { formatRs } from "@/lib/money";

export default async function AgentEarningsPage() {
  const session = await getSession();
  if (!session) redirect("/agent/login");

  const agent = await db.agentProfile.findUnique({ where: { userId: session.userId } });
  if (!agent) redirect("/agent/login");

  const completed = await db.booking.findMany({
    where: { agentId: agent.id, status: "COMPLETED" },
    include: { service: true, payments: true },
    orderBy: { scheduledAt: "desc" },
  });

  const payouts = await db.payout.findMany({
    where: { agentId: agent.id },
    orderBy: { createdAt: "desc" },
  });

  // Paise, rounded per job the same way payouts are.
  const jobGross = (b: { hourlyRate: number | null; durationMins: number | null; totalAmount: number }) =>
    Math.round(((b.hourlyRate ?? b.totalAmount) * (b.durationMins ?? 60)) / 60);
  const gross = completed.reduce((s, b) => s + jobGross(b), 0);
  const platformFee = completed.reduce((s, b) => s + Math.round(jobGross(b) * PLATFORM_FEE_RATE), 0);
  const net = gross - platformFee;
  const totals = payoutTotals(payouts);
  const owed = totals.pendingPaise;
  const onHold = 0;
  const toRecover = 0;
  const destination = agent.payoutAccount ? payoutDestination(agent.payoutAccount) : null;

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-xl font-bold text-slate-900">Earnings</h1>

      <div className="grid grid-cols-2 gap-3">
        <SummaryCard label="Gross earnings" value={gross} />
        <SummaryCard label="Platform fee" value={platformFee} negative />
        <SummaryCard label="Net earnings" value={net} />
        <SummaryCard label="Ready for payout" value={owed} highlight />
      </div>
      {(onHold > 0 || toRecover > 0) && (
        <div className="-mt-2 flex flex-col gap-1 text-xs text-slate-500">
          {onHold > 0 && (
            <p>
              {`${formatRs(onHold)} on hold: earnings become ready for payout ${PAYOUT_HOLD_DAYS} days after a job is completed.`}
            </p>
          )}
          {toRecover > 0 && (
            <p className="text-rose-600">
              {formatRs(toRecover)} will be deducted from your next payout for a job that was refunded after
              you were paid.
            </p>
          )}
        </div>
      )}

      {destination ? (
        <p className="text-xs text-slate-500">
          Payouts go to {destination}.{" "}
          <Link href="/agent/profile#payout-details" className="text-teal-600 hover:underline">
            Change
          </Link>
        </p>
      ) : (
        <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
          Add your UPI ID or bank account so we can pay you.{" "}
          <Link href="/agent/profile#payout-details" className="font-medium underline">
            Add payout details
          </Link>
        </p>
      )}

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Payout history</h2>
        {payouts.length === 0 ? (
          <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            No payouts recorded yet. Payouts are processed by the operations team.
          </p>
        ) : (
          <div className="flex flex-col gap-2">
            {payouts.map((p) => (
              <div key={p.id} className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-3 text-sm">
                <div>
                  <p className="font-medium text-slate-900">
                    {format(p.createdAt, "d MMM yyyy")}
                  </p>
                  <p className="text-xs text-slate-500">
                    {p.status === "PAID" ? "Paid" : p.status}
                    {p.reference && ` · Ref ${p.reference}`}
                  </p>
                </div>
                <p className="font-semibold text-slate-900">{formatRs(p.amount)}</p>
              </div>
            ))}
          </div>
        )}
        {completed.some((b) => b.payments.some((p) => p.method === "CASH")) && (
          <p className="mt-2 text-xs text-slate-500">
            Cash jobs aren&rsquo;t included in payouts: you collected that payment directly.
          </p>
        )}
      </section>

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Completed jobs</h2>
        <div className="flex flex-col gap-2">
          {completed.length === 0 && (
            <p className="text-sm text-slate-500">No completed jobs yet.</p>
          )}
          {completed.map((b) => (
            <div key={b.id} className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-3 text-sm">
              <div>
                <p className="font-medium text-slate-900">{b.service.name}</p>
                <p className="text-xs text-slate-500">{format(b.scheduledAt, "d MMM yyyy")}</p>
              </div>
              <p className="font-semibold text-slate-900">
                {formatRs(jobGross(b))}
              </p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}

function SummaryCard({
  label,
  value,
  negative,
  highlight,
}: {
  label: string;
  value: number;
  negative?: boolean;
  highlight?: boolean;
}) {
  return (
    <div className={`rounded-xl border p-3 ${highlight ? "border-gold-500 bg-gold-50" : "border-slate-200 bg-white"}`}>
      <p className="text-xs text-slate-500">{label}</p>
      <p className={`text-lg font-bold ${negative ? "text-rose-600" : "text-slate-900"}`}>
        {negative ? "-" : ""}{formatRs(value)}
      </p>
    </div>
  );
}
