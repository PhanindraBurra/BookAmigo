import { format } from 'date-fns';
import { db } from '@/lib/db';
import { requireSuperAdmin } from '@/lib/auth';
import { AdminPageHeader } from '@/components/admin/AdminPageHeader';
import { AdminPanel } from '@/components/admin/AdminPanel';
import { workTypeDisplayLabel } from '@/lib/workTypes';
import { decideWorkTypeChangeRequest } from './actions';

const STATUS_BADGE: Record<string, string> = {
  PENDING: 'bg-amber-100 text-amber-800',
  APPROVED: 'bg-emerald-100 text-emerald-800',
  REJECTED: 'bg-rose-100 text-rose-800',
  CANCELLED: 'bg-slate-200 text-slate-700',
};

export default async function SuperAdminWorkTypeRequestsPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string; q?: string; inspect?: string; notice?: string; error?: string }>;
}) {
  try {
    await requireSuperAdmin();
  } catch {
    return (
      <AdminPanel className="p-8 text-center">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-rose-600">Restricted Access</p>
        <h1 className="mt-2 text-2xl font-semibold text-[#0B1739]">Super Admin permission required</h1>
        <p className="mt-2 text-sm text-slate-600">
          Only an authorized Super Admin can review, approve, or reject Agent Work Type change requests.
        </p>
      </AdminPanel>
    );
  }

  const { status, q, inspect, notice, error } = await searchParams;
  const activeStatus = status && ['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'].includes(status.toUpperCase())
    ? (status.toUpperCase() as 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED')
    : undefined;

  const [totalCount, pendingCount, approvedCount, rejectedCount, requests, inspected] = await Promise.all([
    db.workTypeChangeRequest.count(),
    db.workTypeChangeRequest.count({ where: { status: 'PENDING' } }),
    db.workTypeChangeRequest.count({ where: { status: 'APPROVED' } }),
    db.workTypeChangeRequest.count({ where: { status: 'REJECTED' } }),
    db.workTypeChangeRequest.findMany({
      where: {
        ...(activeStatus ? { status: activeStatus } : {}),
        ...(q
          ? {
              OR: [
                { referenceCode: { contains: q, mode: 'insensitive' } },
                { reason: { contains: q, mode: 'insensitive' } },
                {
                  agent: {
                    OR: [
                      { name: { contains: q, mode: 'insensitive' } },
                      {
                        user: {
                          OR: [
                            { phone: { contains: q, mode: 'insensitive' } },
                            { email: { contains: q, mode: 'insensitive' } },
                          ],
                        },
                      },
                    ],
                  },
                },
              ],
            }
          : {}),
      },
      include: {
        agent: {
          select: {
            id: true,
            name: true,
            workType: true,
            verificationStatus: true,
            user: { select: { name: true, phone: true, email: true } },
          },
        },
        decidedByAdmin: { select: { name: true, email: true } },
      },
      orderBy: [{ status: 'asc' }, { createdAt: 'desc' }],
      take: 100,
    }),
    inspect
      ? db.workTypeChangeRequest.findUnique({
          where: { id: inspect },
          include: {
            agent: {
              select: {
                id: true,
                name: true,
                workType: true,
                workTypeUpdatedAt: true,
                verificationStatus: true,
                experienceYears: true,
                user: { select: { name: true, phone: true, email: true } },
                workTypeHistories: {
                  orderBy: { createdAt: 'desc' },
                  take: 10,
                },
              },
            },
            decidedByAdmin: { select: { name: true, email: true } },
          },
        })
      : Promise.resolve(null),
  ]);

  return (
    <div className="flex flex-col gap-6">
      <AdminPageHeader
        eyebrow="Super Admin governance"
        title="Agent Work Type Requests"
        description="Review and decide Agent work-arrangement change requests. Approved changes take effect immediately without altering completed bookings."
      />

      {notice && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {notice}
        </div>
      )}
      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-800">
          {error}
        </div>
      )}

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
        {[
          { label: 'Total Requests', value: totalCount, tone: 'text-[#0B1739]' },
          { label: 'Pending Review', value: pendingCount, tone: 'text-amber-700' },
          { label: 'Approved', value: approvedCount, tone: 'text-emerald-700' },
          { label: 'Rejected', value: rejectedCount, tone: 'text-rose-700' },
        ].map((card) => (
          <AdminPanel key={card.label} className="p-4">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{card.label}</p>
            <p className={`mt-2 text-2xl font-bold ${card.tone}`}>{card.value}</p>
          </AdminPanel>
        ))}
      </div>

      {inspected && (
        <AdminPanel className="p-5">
          <div className="flex flex-col justify-between gap-4 border-b border-[#EDE4D3] pb-4 sm:flex-row sm:items-start">
            <div>
              <div className="flex items-center gap-2">
                <span className="text-xs font-semibold uppercase tracking-wider text-[#9B6A00]">
                  Request {inspected.referenceCode}
                </span>
                <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_BADGE[inspected.status] ?? ''}`}>
                  {inspected.status}
                </span>
              </div>
              <h2 className="mt-1 text-xl font-semibold text-[#0B1739]">
                {inspected.agent.name ?? inspected.agent.user.name ?? 'BookAmigo Professional'}
              </h2>
              <p className="text-xs text-slate-500">
                {inspected.agent.user.phone ?? '—'} &middot; {inspected.agent.user.email ?? '—'} &middot; Verification:{' '}
                <span className="font-medium">{inspected.agent.verificationStatus}</span>
              </p>
            </div>
            <a
              href="/admin/work-type-requests"
              className="rounded-lg border border-[#EDE4D3] px-3 py-1.5 text-xs font-semibold text-slate-600 hover:bg-[#FAF6EE]"
            >
              Close Inspector
            </a>
          </div>

          <div className="mt-4 grid gap-4 md:grid-cols-2">
            <div className="space-y-2 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] p-4 text-sm">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Requested Change</p>
              <p>
                <span className="text-slate-500">Current at request:</span>{' '}
                <strong className="text-[#0B1739]">{workTypeDisplayLabel(inspected.currentWorkType)}</strong>
              </p>
              <p>
                <span className="text-slate-500">Live active work type:</span>{' '}
                <strong className="text-[#0B1739]">{workTypeDisplayLabel(inspected.agent.workType)}</strong>
              </p>
              <p>
                <span className="text-slate-500">Requested work type:</span>{' '}
                <strong className="text-[#9B6A00]">{workTypeDisplayLabel(inspected.requestedWorkType)}</strong>
              </p>
              <p>
                <span className="text-slate-500">Agent reason:</span> {inspected.reason || 'No reason provided'}
              </p>
              <p className="text-xs text-slate-500">
                Submitted {format(inspected.createdAt, 'd MMM yyyy, h:mm a')}
                {inspected.decidedAt && ` · Decided ${format(inspected.decidedAt, 'd MMM yyyy, h:mm a')}`}
              </p>
              {inspected.rejectionReason && (
                <p className="rounded-lg bg-rose-50 p-2 text-xs text-rose-700">
                  Rejection reason: {inspected.rejectionReason}
                </p>
              )}
            </div>

            <div className="space-y-2 rounded-xl border border-[#EDE4D3] bg-white p-4 text-sm">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Agent Work Type History</p>
              <ul className="space-y-1.5 text-xs text-slate-600">
                {inspected.agent.workTypeHistories.map((h) => (
                  <li key={h.id} className="flex items-center justify-between border-b border-slate-100 pb-1">
                    <span>
                      {h.previousWorkType ? `${workTypeDisplayLabel(h.previousWorkType)} → ` : ''}
                      <strong className="text-[#0B1739]">{workTypeDisplayLabel(h.newWorkType)}</strong> ({h.source})
                    </span>
                    <span className="text-slate-400">{format(h.createdAt, 'd MMM yyyy')}</span>
                  </li>
                ))}
                {inspected.agent.workTypeHistories.length === 0 && (
                  <li className="text-slate-400">No work type history recorded yet.</li>
                )}
              </ul>
            </div>
          </div>

          {inspected.status === 'PENDING' && (
            <div className="mt-4 flex flex-col gap-3 rounded-xl border border-[#F4B624]/40 bg-[#FFFDF7] p-4 sm:flex-row sm:items-end">
              <form action={decideWorkTypeChangeRequest} className="flex items-center gap-2">
                <input type="hidden" name="requestId" value={inspected.id} />
                <input type="hidden" name="decision" value="APPROVE" />
                <button
                  type="submit"
                  className="rounded-xl bg-[#0B1739] px-4 py-2.5 text-xs font-semibold text-white hover:bg-[#132352]"
                >
                  Approve Change to {workTypeDisplayLabel(inspected.requestedWorkType)}
                </button>
              </form>

              <form action={decideWorkTypeChangeRequest} className="flex flex-1 flex-col gap-2 sm:flex-row sm:items-center">
                <input type="hidden" name="requestId" value={inspected.id} />
                <input type="hidden" name="decision" value="REJECT" />
                <input
                  name="rejectionReason"
                  required
                  minLength={3}
                  placeholder="Enter rejection reason (required for rejection)"
                  className="min-w-0 flex-1 rounded-xl border border-rose-200 bg-white px-3 py-2 text-xs text-[#0B1739] outline-none focus:border-rose-400"
                />
                <button
                  type="submit"
                  className="rounded-xl border border-rose-300 bg-rose-50 px-4 py-2.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                >
                  Reject Request
                </button>
              </form>
            </div>
          )}
        </AdminPanel>
      )}

      <AdminPanel className="flex flex-col gap-3 p-3 text-sm sm:flex-row sm:items-center sm:justify-between">
        <form method="get" className="flex min-w-0 flex-1 gap-2">
          {activeStatus && <input type="hidden" name="status" value={activeStatus} />}
          <input
            name="q"
            defaultValue={q}
            placeholder="Search reference code, Agent name, phone or email"
            className="min-w-0 flex-1 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-sm text-[#0B1739] outline-none focus:border-[#F4B624]"
          />
          <button className="rounded-xl bg-[#0B1739] px-4 py-2 text-sm font-semibold text-white hover:bg-[#132352]">
            Search
          </button>
        </form>
        <div className="flex flex-wrap gap-2">
          {['', 'PENDING', 'APPROVED', 'REJECTED'].map((s) => (
            <a
              key={s}
              href={
                s
                  ? `/admin/work-type-requests?status=${s}${q ? `&q=${encodeURIComponent(q)}` : ''}`
                  : q
                  ? `/admin/work-type-requests?q=${encodeURIComponent(q)}`
                  : '/admin/work-type-requests'
              }
              className={`rounded-full px-3 py-1.5 font-medium ${
                (activeStatus ?? '') === s
                  ? 'bg-[#0B1739] text-white'
                  : 'border border-[#EDE4D3] bg-[#FAF6EE] text-slate-600 hover:border-[#F4B624]'
              }`}
            >
              {s || 'All'}
            </a>
          ))}
        </div>
      </AdminPanel>

      <AdminPanel className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Ref & Agent</th>
              <th className="px-4 py-2.5">Current Work Type</th>
              <th className="px-4 py-2.5">Requested Work Type</th>
              <th className="px-4 py-2.5">Reason</th>
              <th className="px-4 py-2.5">Requested Date</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5">Action</th>
            </tr>
          </thead>
          <tbody>
            {requests.map((req) => (
              <tr key={req.id} className="border-t border-[#F1EBDD] align-top hover:bg-[#FFFCF5]">
                <td className="px-4 py-3">
                  <p className="font-semibold text-[#0B1739]">{req.referenceCode}</p>
                  <p className="text-xs font-medium text-slate-700">
                    {req.agent.name ?? req.agent.user.name ?? 'Professional'}
                  </p>
                  <p className="text-xs text-slate-400">{req.agent.user.phone ?? req.agent.user.email ?? '—'}</p>
                </td>
                <td className="px-4 py-3 text-slate-600">{workTypeDisplayLabel(req.currentWorkType)}</td>
                <td className="px-4 py-3 font-medium text-[#0B1739]">{workTypeDisplayLabel(req.requestedWorkType)}</td>
                <td className="max-w-xs px-4 py-3 text-xs text-slate-600">
                  {req.reason ?? '—'}
                  {req.rejectionReason && (
                    <p className="mt-1 text-rose-700">Decision note: {req.rejectionReason}</p>
                  )}
                </td>
                <td className="px-4 py-3 text-xs text-slate-500">{format(req.createdAt, 'd MMM yyyy, h:mm a')}</td>
                <td className="px-4 py-3">
                  <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${STATUS_BADGE[req.status] ?? ''}`}>
                    {req.status}
                  </span>
                </td>
                <td className="px-4 py-3">
                  <a
                    href={`/admin/work-type-requests?inspect=${encodeURIComponent(req.id)}${activeStatus ? `&status=${activeStatus}` : ''}`}
                    className="rounded-lg bg-[#0B1739] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#132352]"
                  >
                    {req.status === 'PENDING' ? 'Review' : 'Details'}
                  </a>
                </td>
              </tr>
            ))}
            {requests.length === 0 && (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-slate-400">
                  No work type change requests match the current filter.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </AdminPanel>
    </div>
  );
}
