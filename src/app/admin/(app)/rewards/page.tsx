import crypto from 'node:crypto';
import { format } from 'date-fns';
import { db } from '@/lib/db';
import { requireSuperAdmin } from '@/lib/auth';
import { AdminPageHeader } from '@/components/admin/AdminPageHeader';
import { AdminPanel } from '@/components/admin/AdminPanel';
import { workTypeDisplayLabel } from '@/lib/workTypes';
import { assignManualAgentReward } from './actions';

export default async function SuperAdminTopRatedRewardsPage({
  searchParams,
}: {
  searchParams: Promise<{
    q?: string;
    categoryId?: string;
    workType?: string;
    minRating?: string;
    verification?: string;
    agentId?: string;
    notice?: string;
    error?: string;
  }>;
}) {
  try {
    await requireSuperAdmin();
  } catch {
    return (
      <AdminPanel className="p-8 text-center">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-rose-600">Restricted Access</p>
        <h1 className="mt-2 text-2xl font-semibold text-[#0B1739]">Super Admin permission required</h1>
        <p className="mt-2 text-sm text-slate-600">
          Only an authorized Super Admin can inspect Top-Rated Agents and assign manual rewards.
        </p>
      </AdminPanel>
    );
  }

  const { q, categoryId, workType, minRating, verification, agentId, notice, error } = await searchParams;
  const minRatingNum = minRating && !Number.isNaN(Number(minRating)) ? Number(minRating) : 0;

  // Query exact completed-booking verified customer reviews, matching Customer Choose Best Agent rating math
  const [categories, agents, completedReviews, completedBookingCounts, rewardGroups] = await Promise.all([
    db.serviceCategory.findMany({
      where: { isActive: true },
      select: { id: true, name: true },
      orderBy: { name: 'asc' },
    }),
    db.agentProfile.findMany({
      where: {
        user: { isDeleted: false },
        ...(workType ? { workType: workType as 'SERVICE_TO_SERVICE' | 'HOURLY' | 'WEEKLY' | 'MONTHLY' } : {}),
        ...(verification ? { verificationStatus: verification as 'PENDING' | 'APPROVED' | 'REJECTED' } : {}),
        ...(categoryId
          ? { services: { some: { isActive: true, service: { categoryId } } } }
          : {}),
        ...(q
          ? {
              OR: [
                { name: { contains: q, mode: 'insensitive' } },
                {
                  user: {
                    OR: [
                      { name: { contains: q, mode: 'insensitive' } },
                      { phone: { contains: q, mode: 'insensitive' } },
                      { email: { contains: q, mode: 'insensitive' } },
                    ],
                  },
                },
              ],
            }
          : {}),
      },
      select: {
        id: true,
        userId: true,
        name: true,
        workType: true,
        isOnline: true,
        verificationStatus: true,
        experienceYears: true,
        user: { select: { name: true, phone: true, email: true, isSuspended: true } },
        services: {
          where: { isActive: true },
          select: { service: { select: { name: true, category: { select: { name: true } } } } },
        },
      },
      take: 250,
    }),
    db.review.findMany({
      where: {
        agentId: { not: null },
        rating: { gte: 1, lte: 5 },
        booking: { status: 'COMPLETED' },
      },
      select: { agentId: true, rating: true },
    }),
    db.booking.groupBy({
      by: ['agentId'],
      where: { agentId: { not: null }, status: 'COMPLETED' },
      _count: { _all: true },
    }),
    db.agentRewardEntry.groupBy({
      by: ['agentId'],
      where: { status: { in: ['CREDITED', 'APPROVED'] } },
      _sum: { pointsDelta: true },
      _count: { _all: true },
    }),
  ]);

  const ratingMap = new Map<string, { sum: number; count: number }>();
  for (const r of completedReviews) {
    if (!r.agentId) continue;
    const prev = ratingMap.get(r.agentId) ?? { sum: 0, count: 0 };
    ratingMap.set(r.agentId, { sum: prev.sum + r.rating, count: prev.count + 1 });
  }
  const completedCountMap = new Map<string, number>();
  for (const row of completedBookingCounts) {
    if (row.agentId) completedCountMap.set(row.agentId, row._count._all);
  }
  const rewardSummaryMap = new Map<string, { points: number; count: number }>();
  for (const row of rewardGroups) {
    rewardSummaryMap.set(row.agentId, {
      points: row._sum.pointsDelta ?? 0,
      count: row._count._all,
    });
  }

  const rankedAgents = agents
    .map((a) => {
      const agg = ratingMap.get(a.id);
      const averageRating = agg && agg.count > 0 ? Number((agg.sum / agg.count).toFixed(2)) : null;
      const reviewCount = agg?.count ?? 0;
      const rewardSum = rewardSummaryMap.get(a.id) ?? { points: 0, count: 0 };
      return {
        ...a,
        averageRating,
        reviewCount,
        completedJobs: completedCountMap.get(a.id) ?? 0,
        rewardPoints: rewardSum.points,
        rewardCount: rewardSum.count,
      };
    })
    .filter((a) => (minRatingNum > 0 ? (a.averageRating ?? 0) >= minRatingNum : true))
    .sort((a, b) => {
      const rA = a.averageRating ?? -1;
      const rB = b.averageRating ?? -1;
      if (rB !== rA) return rB - rA;
      if (b.reviewCount !== a.reviewCount) return b.reviewCount - a.reviewCount;
      if (b.completedJobs !== a.completedJobs) return b.completedJobs - a.completedJobs;
      return a.id.localeCompare(b.id);
    });

  const inspectedAgent = agentId
    ? await db.agentProfile.findUnique({
        where: { id: agentId },
        select: {
          id: true,
          name: true,
          workType: true,
          verificationStatus: true,
          experienceYears: true,
          isOnline: true,
          user: { select: { name: true, phone: true, email: true } },
          services: {
            where: { isActive: true },
            select: { service: { select: { name: true, category: { select: { name: true } } } } },
          },
          reviews: {
            where: { booking: { status: 'COMPLETED' } },
            orderBy: { createdAt: 'desc' },
            take: 25,
            select: {
              id: true,
              rating: true,
              comment: true,
              createdAt: true,
              bookingId: true,
              user: { select: { name: true } },
              booking: { select: { id: true, service: { select: { name: true } } } },
            },
          },
          rewardEntries: {
            orderBy: { createdAt: 'desc' },
            take: 20,
            select: {
              id: true,
              referenceCode: true,
              title: true,
              rewardType: true,
              pointsDelta: true,
              reason: true,
              status: true,
              createdAt: true,
              createdByAdminId: true,
            },
          },
        },
      })
    : null;

  const submissionToken = crypto.randomUUID();

  return (
    <div className="flex flex-col gap-6">
      <AdminPageHeader
        eyebrow="Super Admin performance & incentives"
        title="Top-Rated Agents & Manual Rewards"
        description="Ranked using the identical verified Customer review formula as Choose Best Agent. Assign discretionary rewards manually with full audit and notification tracking."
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

      {inspectedAgent && (
        <AdminPanel className="p-5">
          <div className="flex flex-col justify-between gap-3 border-b border-[#EDE4D3] pb-4 sm:flex-row sm:items-start">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-[#9B6A00]">Agent Performance Inspector</p>
              <h2 className="mt-1 text-xl font-semibold text-[#0B1739]">
                {inspectedAgent.name ?? inspectedAgent.user.name ?? 'BookAmigo Professional'}
              </h2>
              <p className="text-xs text-slate-500">
                {workTypeDisplayLabel(inspectedAgent.workType)} &middot; Verification: {inspectedAgent.verificationStatus}{' '}
                &middot; {inspectedAgent.isOnline ? 'Online' : 'Offline'}
              </p>
            </div>
            <a
              href="/admin/rewards"
              className="rounded-lg border border-[#EDE4D3] px-3 py-1.5 text-xs font-semibold text-slate-600 hover:bg-[#FAF6EE]"
            >
              Close Inspector
            </a>
          </div>

          <div className="mt-4 grid gap-5 lg:grid-cols-2">
            <div className="space-y-3 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] p-4">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Assign Manual Reward (Credited to Agent Screen 19)
              </p>
              <form action={assignManualAgentReward} className="space-y-3 text-sm">
                <input type="hidden" name="agentId" value={inspectedAgent.id} />
                <input type="hidden" name="submissionToken" value={submissionToken} />
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="text-xs font-medium text-slate-600">Reward Type</label>
                    <select
                      name="rewardType"
                      defaultValue="EARNED"
                      className="mt-1 w-full rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-xs text-[#0B1739]"
                    >
                      <option value="EARNED">Top-Rated / Excellence Reward (Earned)</option>
                      <option value="ADJUSTMENT">Manual Bonus / Goodwill Credit (Adjustment)</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-xs font-medium text-slate-600">Reward Points</label>
                    <input
                      type="number"
                      name="pointsDelta"
                      min={1}
                      max={100000}
                      required
                      placeholder="e.g. 250"
                      className="mt-1 w-full rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-xs text-[#0B1739]"
                    />
                  </div>
                </div>
                <div>
                  <label className="text-xs font-medium text-slate-600">Reward Title</label>
                  <input
                    type="text"
                    name="title"
                    required
                    minLength={3}
                    placeholder="e.g. Top-Rated Quality Recognition"
                    className="mt-1 w-full rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-xs text-[#0B1739]"
                  />
                </div>
                <div>
                  <label className="text-xs font-medium text-slate-600">Related Booking (Optional)</label>
                  <select
                    name="bookingId"
                    defaultValue=""
                    className="mt-1 w-full rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-xs text-[#0B1739]"
                  >
                    <option value="">No specific booking (Overall performance)</option>
                    {inspectedAgent.reviews.map((rev) => (
                      <option key={rev.bookingId} value={rev.bookingId}>
                        BA-{rev.bookingId.slice(-6).toUpperCase()} · {rev.booking.service.name} ({rev.rating}★)
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="text-xs font-medium text-slate-600">Super Admin Reason / Audit Note</label>
                  <textarea
                    name="reason"
                    required
                    minLength={4}
                    rows={2}
                    placeholder="Explain why this reward is being granted (recorded in audit log & Agent notification)"
                    className="mt-1 w-full rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-xs text-[#0B1739]"
                  />
                </div>
                <label className="flex items-start gap-2 rounded-lg bg-white p-2.5 text-xs text-slate-600">
                  <input type="checkbox" name="confirmSubmit" value="confirmed" required className="mt-0.5" />
                  <span>
                    I confirm assigning this manual reward directly to{' '}
                    <strong className="text-[#0B1739]">
                      {inspectedAgent.name ?? inspectedAgent.user.name ?? 'this Agent'}
                    </strong>
                    . (No automatic points conversion rule applied.)
                  </span>
                </label>
                <button
                  type="submit"
                  className="w-full rounded-xl bg-[#0B1739] px-4 py-2.5 text-xs font-semibold text-white hover:bg-[#132352]"
                >
                  Confirm & Assign Reward
                </button>
              </form>
            </div>

            <div className="space-y-4">
              <div className="rounded-xl border border-[#EDE4D3] bg-white p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Verified Customer Reviews ({inspectedAgent.reviews.length})
                </p>
                <div className="mt-2 max-h-56 space-y-2 overflow-y-auto pr-1 text-xs">
                  {inspectedAgent.reviews.map((rev) => (
                    <div key={rev.id} className="rounded-lg border border-slate-100 bg-[#FAF6EE]/60 p-2.5">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-[#0B1739]">
                          {rev.booking.service.name} · BA-{rev.bookingId.slice(-6).toUpperCase()}
                        </span>
                        <span className="font-bold text-[#9B6A00]">{rev.rating} ★</span>
                      </div>
                      <p className="mt-1 text-slate-600">{rev.comment ?? 'No written review comment.'}</p>
                      <p className="mt-1 text-[11px] text-slate-400">
                        Customer: {(rev.user.name ?? 'Verified Customer').split(' ')[0]} ·{' '}
                        {format(rev.createdAt, 'd MMM yyyy')}
                      </p>
                    </div>
                  ))}
                  {inspectedAgent.reviews.length === 0 && (
                    <p className="text-slate-400">No verified completed-booking reviews yet.</p>
                  )}
                </div>
              </div>

              <div className="rounded-xl border border-[#EDE4D3] bg-white p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Reward Ledger History ({inspectedAgent.rewardEntries.length})
                </p>
                <div className="mt-2 max-h-44 space-y-2 overflow-y-auto pr-1 text-xs">
                  {inspectedAgent.rewardEntries.map((rw) => (
                    <div key={rw.id} className="flex items-center justify-between border-b border-slate-100 pb-1.5">
                      <div>
                        <p className="font-medium text-[#0B1739]">
                          {rw.title} ({rw.referenceCode})
                        </p>
                        <p className="text-[11px] text-slate-500">{rw.reason ?? rw.rewardType}</p>
                      </div>
                      <div className="text-right">
                        <p className="font-bold text-emerald-700">+{rw.pointsDelta} pts</p>
                        <p className="text-[10px] text-slate-400">{format(rw.createdAt, 'd MMM yyyy')}</p>
                      </div>
                    </div>
                  ))}
                  {inspectedAgent.rewardEntries.length === 0 && (
                    <p className="text-slate-400">No rewards assigned yet.</p>
                  )}
                </div>
              </div>
            </div>
          </div>
        </AdminPanel>
      )}

      <AdminPanel className="p-3 text-sm">
        <form method="get" className="grid gap-2 sm:grid-cols-5">
          <input
            name="q"
            defaultValue={q}
            placeholder="Search Agent name or contact"
            className="rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-xs text-[#0B1739] outline-none sm:col-span-2"
          />
          <select
            name="categoryId"
            defaultValue={categoryId ?? ''}
            className="rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-xs text-[#0B1739]"
          >
            <option value="">All Categories</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          <select
            name="minRating"
            defaultValue={minRating ?? ''}
            className="rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3 py-2 text-xs text-[#0B1739]"
          >
            <option value="">All Ratings</option>
            <option value="4.5">4.5★ & up</option>
            <option value="4">4.0★ & up</option>
            <option value="3">3.0★ & up</option>
          </select>
          <div className="flex gap-2">
            <select
              name="workType"
              defaultValue={workType ?? ''}
              className="min-w-0 flex-1 rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-2 py-2 text-xs text-[#0B1739]"
            >
              <option value="">All Work Types</option>
              <option value="SERVICE_TO_SERVICE">Service-to-Service</option>
              <option value="HOURLY">Hourly Based</option>
              <option value="WEEKLY">Weekly Based</option>
              <option value="MONTHLY">Monthly Based</option>
            </select>
            <button className="rounded-xl bg-[#0B1739] px-4 py-2 text-xs font-semibold text-white hover:bg-[#132352]">
              Filter
            </button>
          </div>
        </form>
      </AdminPanel>

      <AdminPanel className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Rank & Agent</th>
              <th className="px-4 py-2.5">Verified Rating</th>
              <th className="px-4 py-2.5">Completed Jobs</th>
              <th className="px-4 py-2.5">Work Type</th>
              <th className="px-4 py-2.5">Services</th>
              <th className="px-4 py-2.5">Rewards Total</th>
              <th className="px-4 py-2.5">Action</th>
            </tr>
          </thead>
          <tbody>
            {rankedAgents.map((a, index) => (
              <tr key={a.id} className="border-t border-[#F1EBDD] align-top hover:bg-[#FFFCF5]">
                <td className="px-4 py-3">
                  <p className="font-semibold text-[#0B1739]">
                    #{index + 1} · {a.name ?? a.user.name ?? 'Professional'}
                  </p>
                  <p className="text-xs text-slate-400">
                    {a.user.phone ?? a.user.email ?? '—'} · {a.verificationStatus}
                    {a.isOnline ? ' · Online' : ''}
                  </p>
                </td>
                <td className="px-4 py-3">
                  {a.averageRating != null ? (
                    <span className="inline-flex items-center rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-[#9B6A00]">
                      {a.averageRating.toFixed(1)} ★ ({a.reviewCount})
                    </span>
                  ) : (
                    <span className="text-xs text-slate-400">New (0 reviews)</span>
                  )}
                </td>
                <td className="px-4 py-3 text-slate-700">{a.completedJobs}</td>
                <td className="px-4 py-3 text-xs text-slate-600">{workTypeDisplayLabel(a.workType)}</td>
                <td className="max-w-xs px-4 py-3 text-xs text-slate-600">
                  {a.services.map((s) => s.service.name).slice(0, 4).join(', ') || '—'}
                </td>
                <td className="px-4 py-3 text-xs font-semibold text-emerald-700">
                  {a.rewardPoints} pts ({a.rewardCount})
                </td>
                <td className="px-4 py-3">
                  <a
                    href={`/admin/rewards?agentId=${encodeURIComponent(a.id)}`}
                    className="rounded-lg bg-[#0B1739] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#132352]"
                  >
                    Inspect & Reward
                  </a>
                </td>
              </tr>
            ))}
            {rankedAgents.length === 0 && (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-slate-400">
                  No agents match the selected filters.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </AdminPanel>
    </div>
  );
}
