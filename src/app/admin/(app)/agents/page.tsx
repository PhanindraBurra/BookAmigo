import { format } from "date-fns";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { isInternalTestAgent } from "@/lib/agents";
import { formatRsShort } from "@/lib/money";
import { payoutDestination } from "@/lib/payouts";
import { workTypeDisplayLabel } from "@/lib/workTypes";
import { setAgentVerification, toggleAgentSuspension, verifyAgentDocument } from "./actions";

const STATUS_STYLE: Record<string, string> = {
  PENDING: "bg-amber-100 text-amber-700",
  APPROVED: "bg-emerald-100 text-emerald-700",
  REJECTED: "bg-rose-100 text-rose-700",
  SUSPENDED: "bg-slate-200 text-slate-600",
};

export default async function AdminAgentsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string; q?: string; notice?: string }>;
}) {
  const { status, q, notice } = await searchParams;
  const reviewer = (await getSession())?.role === "REVIEWER";

  const agents = (
    await db.agentProfile.findMany({
      where: {
        ...(status ? { verificationStatus: status as "PENDING" | "APPROVED" | "REJECTED" } : {}),
        ...(q
          ? {
              OR: [
                { name: { contains: q, mode: "insensitive" } },
                {
                  user: {
                    OR: [
                      { name: { contains: q, mode: "insensitive" } },
                      { email: { contains: q, mode: "insensitive" } },
                      { phone: { contains: q, mode: "insensitive" } },
                    ],
                  },
                },
                { services: { some: { service: { name: { contains: q, mode: "insensitive" } } } } },
              ],
            }
          : {}),
      },
      select: {
        id: true,
        userId: true,
        name: true,
        bio: true,
        experienceYears: true,
        experienceLabel: true,
        languages: true,
        profilePhotoPath: true,
        coverageRadius: true,
        isOnline: true,
        workType: true,
        verificationStatus: true,
        payoutAccount: true,
        payoutAccountType: true,
        payoutVerificationStatus: true,
        user: { select: { phone: true, email: true, name: true, createdAt: true, isSuspended: true } },
        services: { select: { price: true, service: { select: { name: true, basePrice: true } } } },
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
          .$queryRawUnsafe<
            Array<{
              id: string;
              verificationDocPath: string | null;
              verificationDocVerified: boolean | null;
              verificationDocVerifiedAt: Date | string | null;
              bioAudioPath: string | null;
              bioAudioLanguage: string | null;
            }>
          >(
            `SELECT id, "verificationDocPath", "verificationDocVerified", "verificationDocVerifiedAt", "bioAudioPath", "bioAudioLanguage"
             FROM public."AgentProfile"
             WHERE id = ANY($1::text[])`,
            agentIds,
          )
          .catch(async () => {
            const fallback = await db
              .$queryRawUnsafe<Array<{ id: string; verificationDocPath: string | null }>>(
                `SELECT id, "verificationDocPath" FROM public."AgentProfile" WHERE id = ANY($1::text[])`,
                agentIds,
              )
              .catch(() => []);
            return fallback.map((d) => ({
              id: d.id,
              verificationDocPath: d.verificationDocPath,
              verificationDocVerified: false,
              verificationDocVerifiedAt: null,
              bioAudioPath: null,
              bioAudioLanguage: null,
            }));
          })
      : Promise.resolve([]),
  ]);

  const ratingMap = new Map(
    reviewStats.map((r) => [r.agentId, { avg: r._avg.rating ?? 0, count: r._count._all }]),
  );
  const docMap = new Map(docRows.map((d) => [d.id, d]));

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">
            Supply operations
          </p>
          <h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">
            {reviewer ? "Professionals to review" : "Professional verification & management"}
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Step 1: Open &amp; verify the professional&apos;s ID document and payout details. Step 2: Approve them to unlock their Agent Dashboard.
          </p>
        </div>
        {!reviewer && (
          <a
            href="/admin/reports/export?type=agents"
            className="rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#132352]"
          >
            Download CSV
          </a>
        )}
      </div>

      {notice && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
          {notice}
        </div>
      )}

      <div className="flex flex-col gap-3 rounded-2xl border border-[#EDE4D3] bg-white p-3 text-sm shadow-[0_8px_30px_rgba(11,23,57,0.04)] sm:flex-row sm:items-center sm:justify-between">
        <form method="get" className="flex min-w-0 flex-1 gap-2">
          {status && <input type="hidden" name="status" value={status} />}
          <input
            name="q"
            defaultValue={q}
            placeholder="Search name, email, phone or service"
            className="min-w-0 flex-1 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-sm text-[#0B1739] outline-none placeholder:text-slate-400 focus:border-[#F4B624] focus:ring-2 focus:ring-[#FFD25A]/40"
          />
          <button className="rounded-xl bg-[#0B1739] px-4 py-2 text-sm font-semibold text-white hover:bg-[#132352]">
            Search
          </button>
        </form>
        <div className="flex flex-wrap gap-2">
          {["", "PENDING", "APPROVED", "REJECTED"].map((s) => (
            <a
              key={s}
              href={
                s
                  ? `/admin/agents?status=${s}${q ? `&q=${encodeURIComponent(q)}` : ""}`
                  : q
                    ? `/admin/agents?q=${encodeURIComponent(q)}`
                    : "/admin/agents"
              }
              className={`rounded-full px-3 py-1.5 font-medium ${
                (status ?? "") === s
                  ? "bg-[#0B1739] text-white"
                  : "border border-[#EDE4D3] bg-[#FAF6EE] text-slate-600 hover:border-[#F4B624]"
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
              <th className="px-4 py-2.5">Professional</th>
              <th className="px-4 py-2.5">Profile &amp; Services</th>
              <th className="px-4 py-2.5">Documents &amp; Payout</th>
              <th className="px-4 py-2.5">Rating</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5">Verification Gate &amp; Actions</th>
            </tr>
          </thead>
          <tbody>
            {agents.map((a) => {
              const doc = docMap.get(a.id);
              const hasDoc = Boolean(doc?.verificationDocPath);
              const isDocVerified = Boolean(doc?.verificationDocVerified);
              const canApprove = hasDoc && isDocVerified;
              const stats = ratingMap.get(a.id);

              return (
                <tr key={a.id} className="border-t border-[#F1EBDD] align-top transition hover:bg-[#FFFCF5]">
                  {/* Professional contact */}
                  <td className="px-4 py-3">
                    <p className="font-semibold text-[#0B1739]">
                      {a.name ?? a.user.name ?? "Unnamed professional"}
                    </p>
                    <p className="text-xs text-slate-600">{a.user.phone ?? "No phone"}</p>
                    <p className="text-xs text-slate-400">{a.user.email ?? "No email"}</p>
                    <p className="mt-1 text-[11px] text-slate-400">
                      Joined {format(a.user.createdAt, "d MMM yyyy")} ·{" "}
                      <span className={a.isOnline ? "font-semibold text-emerald-700" : "text-slate-400"}>
                        {a.isOnline ? "Online" : "Offline"}
                      </span>
                    </p>
                    <div className="mt-1.5 flex flex-wrap gap-2 text-xs">
                      {a.profilePhotoPath && (
                        <a
                          href={`/api/admin/agents/${a.id}/document?kind=photo`}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="font-medium text-[#0B1739] underline hover:text-[#9B6A00]"
                        >
                          View photo
                        </a>
                      )}
                      {!reviewer && (
                        <a href={`/admin/activity?user=${a.userId}&days=90`} className="text-teal-600 hover:underline">
                          Activity
                        </a>
                      )}
                    </div>
                  </td>

                  {/* Profile & Services */}
                  <td className="max-w-xs px-4 py-3 text-slate-600">
                    <p className="text-xs">
                      <span className="font-medium text-[#0B1739]">Services:</span>{" "}
                      {a.services
                        .map((s) => `${s.service.name} (${formatRsShort(s.price || s.service.basePrice)})`)
                        .join(", ") || "—"}
                    </p>
                    <p className="mt-1 text-xs text-slate-500">
                      <span className="font-medium text-[#0B1739]">Exp:</span>{" "}
                      {a.experienceLabel ??
                        (a.experienceYears == null
                          ? "Not provided"
                          : `${a.experienceYears} ${a.experienceYears === 1 ? "yr" : "yrs"}`)}
                      {" · "}
                      <span className="font-medium text-[#0B1739]">Radius:</span> {a.coverageRadius} km
                    </p>
                    <p className="mt-1 text-xs text-slate-500">
                      <span className="font-medium text-[#0B1739]">Work Type:</span>{" "}
                      {workTypeDisplayLabel(a.workType)}
                    </p>
                    {a.languages.length > 0 && (
                      <p className="mt-1 text-xs text-slate-500">
                        <span className="font-medium text-[#0B1739]">Languages:</span>{" "}
                        {a.languages.join(", ")}
                      </p>
                    )}
                    {a.bio && <p className="mt-1 text-xs italic text-slate-500">“{a.bio}”</p>}
                    {doc?.bioAudioPath && (
                      <div className="mt-2 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] p-2">
                        <p className="mb-1 text-[11px] font-semibold text-[#0B1739]">
                          Voice Introduction ({doc.bioAudioLanguage ?? "Spoken"})
                        </p>
                        <audio
                          controls
                          preload="none"
                          className="h-8 w-full"
                          src={`/api/admin/agents/${a.id}/document?kind=bioAudio`}
                        />
                      </div>
                    )}
                    {a.availability.length === 0 && (
                      <p className="mt-1 text-[11px] font-medium text-amber-700">
                        No working hours set yet.
                      </p>
                    )}
                  </td>

                  {/* Documents & Payout */}
                  <td className="px-4 py-3">
                    <div className="space-y-2">
                      <div>
                        <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">
                          ID Document
                        </p>
                        {hasDoc ? (
                          <div className="mt-1 flex flex-col gap-1.5">
                            <span
                              className={`w-fit rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                                isDocVerified
                                  ? "bg-emerald-100 text-emerald-700"
                                  : "bg-amber-100 text-amber-800"
                              }`}
                            >
                              {isDocVerified ? "Verified" : "Uploaded · Needs Check"}
                            </span>
                            <a
                              href={`/api/admin/agents/${a.id}/document?kind=doc`}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="inline-flex w-fit items-center rounded-lg border border-[#0B1739] px-2.5 py-1 text-xs font-semibold text-[#0B1739] hover:bg-[#FAF6EE]"
                            >
                              View ID Document ↗
                            </a>
                            {doc?.verificationDocVerifiedAt && (
                              <span className="text-[11px] text-slate-400">
                                Verified {format(new Date(doc.verificationDocVerifiedAt), "d MMM yyyy")}
                              </span>
                            )}
                          </div>
                        ) : (
                          <span className="mt-1 inline-block rounded-full bg-rose-50 px-2 py-0.5 text-[11px] font-medium text-rose-700">
                            Not uploaded
                          </span>
                        )}
                      </div>

                      <div className="border-t border-[#F1EBDD] pt-2">
                        <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">
                          Payout Account
                        </p>
                        {a.payoutAccount ? (
                          <div className="mt-0.5 text-xs text-slate-700">
                            <p>{payoutDestination(a.payoutAccount)}</p>
                            <p className="text-[11px] text-slate-400">
                              {a.payoutAccountType ?? "Account"} · {a.payoutVerificationStatus}
                            </p>
                          </div>
                        ) : (
                          <p className="mt-0.5 text-[11px] text-rose-600">Not added yet</p>
                        )}
                      </div>
                    </div>
                  </td>

                  {/* Rating */}
                  <td className="px-4 py-3">
                    {!stats || stats.count === 0 ? (
                      <span className="text-xs text-slate-400">No reviews</span>
                    ) : (
                      <div>
                        <p className="font-semibold text-[#0B1739]">★ {stats.avg.toFixed(1)}</p>
                        <p className="text-xs text-slate-500">
                          {stats.count} {stats.count === 1 ? "review" : "reviews"}
                        </p>
                      </div>
                    )}
                  </td>

                  {/* Status */}
                  <td className="px-4 py-3">
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
                        STATUS_STYLE[a.verificationStatus] ?? "bg-slate-200 text-slate-600"
                      }`}
                    >
                      {a.verificationStatus}
                    </span>
                    <div className="mt-1.5">
                      <span
                        className={`rounded-full px-2 py-0.5 text-[11px] ${
                          !a.user.isSuspended
                            ? "bg-emerald-100 text-emerald-700"
                            : "bg-slate-200 text-slate-600"
                        }`}
                      >
                        {a.user.isSuspended ? "SUSPENDED" : "ACTIVE"}
                      </span>
                    </div>
                  </td>

                  {/* Actions */}
                  <td className="px-4 py-3">
                    <div className="flex flex-col items-start gap-2">
                      {hasDoc && !isDocVerified && (
                        <form action={verifyAgentDocument.bind(null, a.id, true)}>
                          <button className="rounded-lg bg-amber-500 px-2.5 py-1.5 text-xs font-semibold text-[#0B1739] hover:bg-amber-400">
                            1. Verify Document
                          </button>
                        </form>
                      )}
                      {hasDoc && isDocVerified && (
                        <form action={verifyAgentDocument.bind(null, a.id, false)}>
                          <button className="text-[11px] font-medium text-slate-500 hover:underline">
                            Clear doc verification
                          </button>
                        </form>
                      )}

                      {a.verificationStatus !== "APPROVED" && (
                        canApprove ? (
                          <form action={setAgentVerification.bind(null, a.id, "APPROVED")}>
                            <button className="rounded-lg bg-[#0B1739] px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-[#132352]">
                              2. Approve Professional
                            </button>
                          </form>
                        ) : (
                          <span
                            className="rounded-lg border border-slate-200 bg-slate-100 px-2.5 py-1.5 text-[11px] font-medium text-slate-500"
                            title="Agent must upload ID document and Admin must verify it first"
                          >
                            {hasDoc ? "Verify doc to approve" : "Awaiting ID doc"}
                          </span>
                        )
                      )}

                      <div className="flex items-center gap-2">
                        {a.verificationStatus !== "REJECTED" && (
                          <form action={setAgentVerification.bind(null, a.id, "REJECTED")}>
                            <button className="rounded-lg border border-rose-200 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50">
                              Reject
                            </button>
                          </form>
                        )}
                        {!reviewer && (
                          <form action={toggleAgentSuspension.bind(null, a.userId)}>
                            <button className="text-xs font-medium text-slate-500 hover:underline">
                              {!a.user.isSuspended ? "Suspend" : "Reactivate"}
                            </button>
                          </form>
                        )}
                      </div>
                    </div>
                  </td>
                </tr>
              );
            })}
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
