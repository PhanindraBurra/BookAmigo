import { format } from "date-fns";
import { db } from "@/lib/db";
import { AdminPageHeader } from "@/components/admin/AdminPageHeader";
import { AdminPanel } from "@/components/admin/AdminPanel";

export default async function AdminAuditLogPage({
  searchParams,
}: {
  searchParams: Promise<{ targetType?: string }>;
}) {
  const { targetType } = await searchParams;

  const logs = await db.auditLog.findMany({
    where: targetType ? { targetType } : {},
    select: { id: true, actorId: true, action: true, entity: true, entityId: true, targetType: true, targetId: true, reason: true, createdAt: true },
    orderBy: { createdAt: "desc" },
    take: 200,
  });

  const actorIds = [...new Set(logs.map((l) => l.actorId).filter((id): id is string => Boolean(id)))];
  const actors = await db.user.findMany({
    where: { id: { in: actorIds } },
    select: { id: true, email: true, phone: true },
  });
  const actorLabel = new Map(actors.map((a) => [a.id, a.email ?? a.phone ?? a.id]));

  const targetTypes = [...new Set(logs.map((l) => l.targetType))].sort();

  return (
    <div className="flex flex-col gap-4">
      <AdminPageHeader eyebrow="Governance" title="Audit log" description="Review administrative actions and account-scoped changes." />

      <div className="flex flex-wrap gap-2 text-sm">
        <a
          href="/admin/audit-log"
          className={`rounded-full px-3 py-1.5 ${!targetType ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"}`}
        >
          All
        </a>
        {targetTypes.map((t) => (
          <a
            key={t}
            href={`/admin/audit-log?targetType=${t}`}
            className={`rounded-full px-3 py-1.5 ${targetType === t ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"}`}
          >
            {t}
          </a>
        ))}
      </div>

      <AdminPanel className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">When</th>
              <th className="px-4 py-2.5">Admin</th>
              <th className="px-4 py-2.5">Action</th>
              <th className="px-4 py-2.5">Target</th>
              <th className="px-4 py-2.5">Reason / note</th>
            </tr>
          </thead>
          <tbody>
            {logs.map((l) => (
              <tr key={l.id} className="border-t border-slate-100 align-top">
                <td className="px-4 py-2.5 whitespace-nowrap text-slate-500">
                  {format(l.createdAt, "d MMM yyyy, h:mm a")}
                </td>
                <td className="px-4 py-2.5 text-slate-600">{l.actorId ? (actorLabel.get(l.actorId) ?? l.actorId) : "—"}</td>
                <td className="px-4 py-2.5 font-medium text-slate-900">{l.action}</td>
                <td className="px-4 py-2.5 text-slate-500">
                  {l.targetType} &middot; {(l.targetId ?? "").slice(-8)}
                </td>
                <td className="px-4 py-2.5 text-slate-500">{l.reason ?? "—"}</td>
              </tr>
            ))}
            {logs.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-6 text-center text-slate-400">
                  No admin actions recorded yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </AdminPanel>
    </div>
  );
}
