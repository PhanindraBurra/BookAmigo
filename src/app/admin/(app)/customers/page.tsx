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
    include: { customerProfile: true, _count: { select: { bookingsAsCustomer: true } } },
    orderBy: { createdAt: "desc" },
    skip: (page - 1) * pageSize,
    take: pageSize,
    }),
    db.user.count({ where }),
  ]);

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-slate-900">Customers</h1>
        <a
          href="/admin/reports/export?type=customers"
          className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          Download CSV
        </a>
      </div>
      <form className="flex gap-2">
        <input
          name="q"
          defaultValue={q}
          placeholder="Search by name, phone or email"
          className="w-full max-w-sm rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <button className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white">
          Search
        </button>
      </form>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Name</th>
              <th className="px-4 py-2.5">Contact</th>
              <th className="px-4 py-2.5">Bookings</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {customers.map((c) => (
              <tr key={c.id} className="border-t border-slate-100">
                <td className="px-4 py-2.5">
                  {c.customerProfile?.name ?? "—"}
                  <a href={`/admin/activity?user=${c.id}&days=90`} className="block text-xs text-teal-600 hover:underline">
                    Activity
                  </a>
                </td>
                <td className="px-4 py-2.5 text-slate-500">{c.phone ?? c.email}</td>
                <td className="px-4 py-2.5">{c._count.bookingsAsCustomer}</td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      !c.isSuspended ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                    }`}
                  >
                    {c.isSuspended ? "SUSPENDED" : "ACTIVE"}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <form action={toggleCustomerStatus.bind(null, c.id)}>
                    <button className="text-xs font-medium text-teal-600 hover:underline">
                      {!c.isSuspended ? "Suspend" : "Reactivate"}
                    </button>
                  </form>
                </td>
              </tr>
            ))}
            {customers.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-6 text-center text-slate-400">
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
