import { format } from "date-fns";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { isInternalTestAgent } from "@/lib/agents";
import { formatRsShort } from "@/lib/money";
import { setAgentVerification, toggleAgentSuspension } from "./actions";

const STATUS_STYLE: Record<string, string> = {
  PENDING: "bg-amber-100 text-amber-700",
  APPROVED: "bg-emerald-100 text-emerald-700",
  REJECTED: "bg-rose-100 text-rose-700",
};

export default async function AdminAgentsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string }>;
}) {
  const { status } = await searchParams;
  // Reviewers only approve or reject: no CSV, suspension or activity links,
  // and our internal test professional is hidden from them.
  const reviewer = (await getSession())?.role === "REVIEWER";

  const agents = (
    await db.agentProfile.findMany({
      where: status ? { verificationStatus: status as "PENDING" | "APPROVED" | "REJECTED" } : {},
      include: {
        user: true,
        services: { include: { service: true } },
        availability: { where: { active: true }, select: { id: true } },
      },
      orderBy: { id: "desc" },
      take: 100,
    })
  ).filter((a) => !reviewer || !isInternalTestAgent(a.user.phone));

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-slate-900">{reviewer ? "Professionals to review" : "Agents"}</h1>
        {!reviewer && (
          <a
            href="/admin/reports/export?type=agents"
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Download CSV
          </a>
        )}
      </div>

      <div className="flex flex-wrap gap-2 text-sm">
        {["", "PENDING", "APPROVED", "REJECTED"].map((s) => (
          <a
            key={s}
            href={s ? `/admin/agents?status=${s}` : "/admin/agents"}
            className={`rounded-full px-3 py-1.5 ${
              (status ?? "") === s ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"
            }`}
          >
            {s || "All"}
          </a>
        ))}
      </div>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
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
              <tr key={a.id} className="border-t border-slate-100 align-top">
                <td className="px-4 py-2.5">
                  {a.name}
                  <p className="text-xs text-slate-400">{a.user.phone}</p>
                  <p className="text-xs text-slate-400">Joined {format(a.user.createdAt, "d MMM yyyy")}</p>
                  {!reviewer && (
                    <a href={`/admin/activity?user=${a.userId}&days=90`} className="text-xs text-teal-600 hover:underline">
                      Activity
                    </a>
                  )}
                </td>
                <td className="max-w-sm px-4 py-2.5 text-slate-600">
                  {a.services.map((s) => `${s.service.name} (${formatRsShort(s.hourlyRate)}/hr)`).join(", ") || "—"}
                  <p className="mt-1 text-xs text-slate-500">
                    {[
                      `${a.experienceYears} ${a.experienceYears === 1 ? "year" : "years"} experience`,
                      a.serviceArea && `Area: ${a.serviceArea}`,
                      a.baseLatitude != null && `Travels up to ${a.serviceRadiusKm} km`,
                      a.languages.length > 0 && `Speaks ${a.languages.join(", ")}`,
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </p>
                  {a.bio && <p className="mt-1 text-xs italic text-slate-500">“{a.bio}”</p>}
                  {a.availability.length === 0 && (
                    <p className="mt-1 text-xs font-medium text-amber-700">
                      No working hours set — customers can&apos;t book a time with them yet.
                    </p>
                  )}
                </td>
                <td className="px-4 py-2.5">
                  {a.ratingAvg.toFixed(1)} ({a.ratingCount})
                </td>
                <td className="px-4 py-2.5">
                  <span className={`rounded-full px-2 py-0.5 text-xs ${STATUS_STYLE[a.verificationStatus]}`}>
                    {a.verificationStatus}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      a.user.status === "ACTIVE" ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                    }`}
                  >
                    {a.user.status}
                  </span>
                </td>
                <td className="space-x-2 whitespace-nowrap px-4 py-2.5">
                  {a.verificationStatus !== "APPROVED" && (
                    <form action={setAgentVerification.bind(null, a.id, "APPROVED")} className="inline">
                      <button className="text-xs font-medium text-teal-600 hover:underline">Approve</button>
                    </form>
                  )}
                  {a.verificationStatus !== "REJECTED" && (
                    <form action={setAgentVerification.bind(null, a.id, "REJECTED")} className="inline">
                      <button className="text-xs font-medium text-rose-600 hover:underline">Reject</button>
                    </form>
                  )}
                  {!reviewer && (
                    <form action={toggleAgentSuspension.bind(null, a.userId)} className="inline">
                      <button className="text-xs font-medium text-slate-500 hover:underline">
                        {a.user.status === "ACTIVE" ? "Suspend" : "Reactivate"}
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
