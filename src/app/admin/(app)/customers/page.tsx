import { db } from "@/lib/db";
import { toggleCustomerStatus } from "./actions";

export default async function AdminCustomersPage({
  searchParams,
}: {
  searchParams: Promise<{ q?: string; page?: string }>;
}) {
  const { q } = await searchParams;
  const page = Math.max(1, Number((await searchParams).page ?? "1") || 1);
  const pageSize = 25;
  const where = {
    role: "CUSTOMER" as const,
    ...(q
      ? {
          OR: [
            { phone: { contains: q, mode: "insensitive" as const } },
            { email: { contains: q, mode: "insensitive" as const } },
            { customerProfile: { name: { contains: q, mode: "insensitive" as const } } },
          ],
        }
      : {}),
  };

  const [customers, total] = await Promise.all([
    db.user.findMany({
    where,
    select: {
      id: true,
      email: true,
      phone: true,
      name: true,
      isSuspended: true,
      createdAt: true,
      customerProfile: { select: { name: true } },
      _count: { select: { bookingsAsCustomer: true } },
    },
    orderBy: { createdAt: "desc" },
    skip: (page - 1) * pageSize,
    take: pageSize,
    }),
    db.user.count({ where }),
  ]);

  const customerIds = customers.map((c) => c.id);
  const customerReviews =
    customerIds.length > 0
      ? await db.review.findMany({
          where: { userId: { in: customerIds } },
          select: { userId: true, rating: true, comment: true, createdAt: true },
          orderBy: { createdAt: "desc" },
        })
      : [];
  const reviewMap = new Map<string, { count: number; avg: number; latestComment: string | null }>();
  for (const r of customerReviews) {
    const existing = reviewMap.get(r.userId);
    if (!existing) {
      reviewMap.set(r.userId, { count: 1, avg: r.rating, latestComment: r.comment || null });
    } else {
      const nextCount = existing.count + 1;
      reviewMap.set(r.userId, {
        count: nextCount,
        avg: (existing.avg * existing.count + r.rating) / nextCount,
        latestComment: existing.latestComment ?? (r.comment || null),
      });
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
        <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">BookAmigo operations</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Customers</h1><p className="mt-1 text-sm text-slate-500">Manage accounts, activity and service history.</p></div>
        <a
          href="/admin/reports/export?type=customers"
          className="rounded-xl border border-[#EDE4D3] bg-white px-3 py-2 text-sm font-semibold text-[#0B1739] shadow-sm hover:bg-[#FAF6EE]"
        >
          Download CSV
        </a>
      </div>
      <form className="flex flex-col gap-2 rounded-2xl border border-[#EDE4D3] bg-white p-4 shadow-[0_8px_30px_rgba(11,23,57,0.05)] sm:flex-row">
        <input
          name="q"
          defaultValue={q}
          placeholder="Search by name, phone or email"
          className="w-full max-w-sm rounded-xl border border-[#D9D0C1] bg-[#FAF6EE] px-3 py-2 text-sm outline-none focus:border-[#F4B624] focus:ring-2 focus:ring-[#FFD25A]/40"
        />
        <button className="rounded-xl bg-[#0B1739] px-4 py-2 text-sm font-semibold text-white hover:bg-[#132352]">
          Search
        </button>
      </form>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Name</th>
              <th className="px-4 py-2.5">Contact</th>
              <th className="px-4 py-2.5">Bookings</th>
              <th className="px-4 py-2.5">Ratings Given</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {customers.map((c) => (
              <tr key={c.id} className="border-t border-[#F1EBDD] hover:bg-[#FFFCF7]">
                <td className="px-4 py-2.5">
                  {c.customerProfile?.name ?? "—"}
                  <a href={`/admin/activity?user=${c.id}&days=90`} className="block text-xs text-teal-600 hover:underline">
                    Activity
                  </a>
                </td>
                <td className="px-4 py-2.5 text-slate-500">{c.phone ?? c.email}</td>
                <td className="px-4 py-2.5">{c._count.bookingsAsCustomer}</td>
                <td className="px-4 py-2.5">
                  {(() => {
                    const stats = reviewMap.get(c.id);
                    if (!stats) return <span className="text-xs text-slate-400">No ratings yet</span>;
                    return (
                      <div className="max-w-xs">
                        <p className="text-xs font-semibold text-[#0B1739]">
                          ★ {stats.avg.toFixed(1)} ({stats.count} {stats.count === 1 ? "review" : "reviews"})
                        </p>
                        {stats.latestComment && (
                          <p className="truncate text-[11px] italic text-slate-500">“{stats.latestComment}”</p>
                        )}
                      </div>
                    );
                  })()}
                </td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      !c.isSuspended ? "bg-emerald-100 text-emerald-700" : "bg-[#EDE4D3] text-slate-600"
                    }`}
                  >
                    {c.isSuspended ? "SUSPENDED" : "ACTIVE"}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <form action={toggleCustomerStatus.bind(null, c.id)}>
                      <button className="text-xs font-semibold text-[#A56D00] hover:underline">
                      {!c.isSuspended ? "Suspend" : "Reactivate"}
                    </button>
                  </form>
                </td>
              </tr>
            ))}
            {customers.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-6 text-center text-slate-400">
                  No customers found.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      <div className="flex items-center justify-between text-xs text-slate-500">
        <span>Showing {total === 0 ? 0 : (page - 1) * pageSize + 1}–{Math.min(page * pageSize, total)} of {total}</span>
        <div className="flex gap-2">
          {page > 1 && <a href={`/admin/customers?${new URLSearchParams({ ...(q ? { q } : {}), page: String(page - 1) })}`} className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 font-medium hover:bg-slate-50">Previous</a>}
          {page * pageSize < total && <a href={`/admin/customers?${new URLSearchParams({ ...(q ? { q } : {}), page: String(page + 1) })}`} className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 font-medium hover:bg-slate-50">Next</a>}
        </div>
      </div>
    </div>
  );
}
