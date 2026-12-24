import { format } from "date-fns";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { isInternalTestAgent } from "@/lib/agents";
import { formatRsShort } from "@/lib/money";
import { payoutDestination } from "@/lib/payouts";
import { workTypeDisplayLabel } from "@/lib/workTypes";
import { setAgentVerification, toggleAgentSuspension } from "./actions";

const STATUS_STYLE: Record<string, string> = {
  PENDING: "bg-amber-100 text-amber-700",
  APPROVED: "bg-emerald-100 text-emerald-700",
  REJECTED: "bg-rose-100 text-rose-700",
};

export default async function AdminAgentsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string; q?: string }>;
}) {
  const { status, q } = await searchParams;
  // Reviewers only approve or reject: no CSV, suspension or activity links,
  // and our internal test professional is hidden from them.
  const reviewer = (await getSession())?.role === "REVIEWER";

  const agents = (
    await db.agentProfile.findMany({
      where: {
        ...(status ? { verificationStatus: status as "PENDING" | "APPROVED" | "REJECTED" } : {}),
        ...(q ? { OR: [
          { name: { contains: q, mode: "insensitive" } },
          { user: { OR: [
            { name: { contains: q, mode: "insensitive" } },
            { email: { contains: q, mode: "insensitive" } },
            { phone: { contains: q, mode: "insensitive" } },
          ] } },
          { services: { some: { service: { name: { contains: q, mode: "insensitive" } } } } },
        ] } : {}),
      },
      select: {
        id: true,
        userId: true,
        name: true,
        bio: true,
        experienceYears: true,
        workType: true,
        verificationStatus: true,
        payoutAccount: true,
        user: { select: { phone: true, email: true, name: true, createdAt: true, isSuspended: true } },
        services: { select: { service: { select: { name: true, basePrice: true } } } },
        availability: { where: { active: true }, select: { id: true } },
      },
      orderBy: { id: "desc" },
      take: 100,
    })
  ).filter((a) => !reviewer || !isInternalTestAgent(a.user.phone));

  const agentIds = agents.map((a) => a.id);
  const [reviewStats, docRows] = await Promise.all([
    agentIds.length > 0
      ? db.review.groupBy({
          by: ["agentId"],
          where: { agentId: { in: agentIds } },
          _avg: { rating: true },
          _count: { _all: true },
        })
      : Promise.resolve([]),
    agentIds.length > 0
      ? db
          .$queryRawUnsafe<Array<{ id: string; verificationDocPath: string | null }>>(
            `SELECT id, "verificationDocPath" FROM public."AgentProfile" WHERE id = ANY($1::text[])`,
            agentIds,
          )
          .catch(() => [])
      : Promise.resolve([]),
  ]);
  const ratingMap = new Map(
    reviewStats.map((r) => [r.agentId, { avg: r._avg.rating ?? 0, count: r._count._all }]),
  );
  const docMap = new Map(docRows.map((d) => [d.id, d.verificationDocPath]));

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Supply operations</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">{reviewer ? "Professionals to review" : "Professional management"}</h1><p className="mt-1 text-sm text-slate-500">Review trust, availability and service coverage.</p></div>
        {!reviewer && (
          <a
            href="/admin/reports/export?type=agents"
            className="rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#132352]"
          >
            Download CSV
          </a>
        )}
      </div>

      <div className="flex flex-col gap-3 rounded-2xl border border-[#EDE4D3] bg-white p-3 shadow-[0_8px_30px_rgba(11,23,57,0.04)] text-sm sm:flex-row sm:items-center sm:justify-between">
        <form method="get" className="flex min-w-0 flex-1 gap-2">
          {status && <input type="hidden" name="status" value={status} />}
          <input name="q" defaultValue={q} placeholder="Search name, email, phone or service" className="min-w-0 flex-1 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-sm text-[#0B1739] outline-none placeholder:text-slate-400 focus:border-[#F4B624] focus:ring-2 focus:ring-[#FFD25A]/40" />
          <button className="rounded-xl bg-[#0B1739] px-4 py-2 text-sm font-semibold text-white hover:bg-[#132352]">Search</button>
        </form>
        <div className="flex flex-wrap gap-2">
        {["", "PENDING", "APPROVED", "REJECTED"].map((s) => (
          <a
            key={s}
            href={s ? `/admin/agents?status=${s}${q ? `&q=${encodeURIComponent(q)}` : ""}` : q ? `/admin/agents?q=${encodeURIComponent(q)}` : "/admin/agents"}
            className={`rounded-full px-3 py-1.5 font-medium ${
              (status ?? "") === s ? "bg-[#0B1739] text-white" : "border border-[#EDE4D3] bg-[#FAF6EE] text-slate-600 hover:border-[#F4B624]"
            }`}
          >
            {s || "All"}
          </a>
        ))}
        </div>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Name</th>
              <th className="px-4 py-2.5">Services & details</th>
              <th className="px-4 py-2.5">Rating</th>
              <th className="px-4 py-2.5">Verification</th>
              <th className="px-4 py-2.5">Account</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {agents.map((a) => (
              <tr key={a.id} className="border-t border-[#F1EBDD] align-top transition hover:bg-[#FFFCF5]">
                <td className="px-4 py-2.5">
                  {a.name ?? a.user.name ?? "Unnamed professional"}
                  <p className="text-xs text-slate-400">{a.user.phone ?? a.user.email ?? "Contact unavailable"}</p>
                  <p className="text-xs text-slate-400">Joined {format(a.user.createdAt, "d MMM yyyy")}</p>
                  {!reviewer && (
                    <a href={`/admin/activity?user=${a.userId}&days=90`} className="text-xs text-teal-600 hover:underline">
                      Activity
                    </a>
                  )}
                </td>
                <td className="max-w-sm px-4 py-2.5 text-slate-600">
                  {a.services.map((s) => `${s.service.name} (${formatRsShort(s.service.basePrice)}/hr)`).join(", ") || "—"}
                  <p className="mt-1 text-xs text-slate-500">
                    {a.experienceYears == null ? "Experience not provided" : `${a.experienceYears} ${a.experienceYears === 1 ? "year" : "years"} experience`}
                    {" · "}Work Type: <span className="font-medium text-[#0B1739]">{workTypeDisplayLabel(a.workType)}</span>
                  </p>
                  {a.bio && <p className="mt-1 text-xs italic text-slate-500">“{a.bio}”</p>}
                  {a.availability.length === 0 && (
                    <p className="mt-1 text-xs font-medium text-amber-700">
                      No working hours set — customers can&apos;t book a time with them yet.
                    </p>
                  )}
                </td>
                <td className="px-4 py-2.5">
                  {(() => {
                    const stats = ratingMap.get(a.id);
                    if (!stats || stats.count === 0) return <span className="text-xs text-slate-400">No reviews</span>;
                    return (
                      <div>
                        <p className="font-semibold text-[#0B1739]">★ {stats.avg.toFixed(1)}</p>
                        <p className="text-xs text-slate-500">{stats.count} {stats.count === 1 ? "review" : "reviews"}</p>
                      </div>
                    );
                  })()}
                </td>
                <td className="px-4 py-2.5">
                  <span className={`rounded-full px-2 py-0.5 text-xs ${STATUS_STYLE[a.verificationStatus]}`}>
                    {a.verificationStatus}
                  </span>
                  {(() => {
                    const docPath = docMap.get(a.id);
                    return (
                      <p className={`mt-1 text-xs ${docPath ? "font-medium text-emerald-700" : "text-slate-400"}`}>
                        {docPath ? "ID doc uploaded" : "ID doc pending"}
                      </p>
                    );
                  })()}
                  {a.payoutAccount && (
                    <p className="mt-1 text-[11px] text-slate-500">
                      Payout: {payoutDestination(a.payoutAccount)}
                    </p>
                  )}
                </td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      !a.user.isSuspended ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                    }`}
                  >
                    {a.user.isSuspended ? "SUSPENDED" : "ACTIVE"}
                  </span>
                </td>
                <td className="space-x-2 whitespace-nowrap px-4 py-2.5">
                  {a.verificationStatus !== "APPROVED" && (
                    <form action={setAgentVerification.bind(null, a.id, "APPROVED")} className="inline">
                      <button className="rounded-lg bg-[#0B1739] px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-[#132352]">Approve</button>
                    </form>
                  )}
                  {a.verificationStatus !== "REJECTED" && (
                    <form action={setAgentVerification.bind(null, a.id, "REJECTED")} className="inline">
                      <button className="rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50">Reject</button>
                    </form>
                  )}
                  {!reviewer && (
                    <form action={toggleAgentSuspension.bind(null, a.userId)} className="inline">
                      <button className="text-xs font-medium text-slate-500 hover:underline">
                        {!a.user.isSuspended ? "Suspend" : "Reactivate"}
                      </button>
                    </form>
                  )}
                </td>
              </tr>
            ))}
            {agents.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-6 text-center text-slate-400">
                  No agents found.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
