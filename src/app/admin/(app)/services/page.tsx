import { db } from "@/lib/db";
import { formatRs } from "@/lib/money";
import {
  createCategory,
  createService,
  toggleServiceActive,
  toggleServiceItemActive,
  updateServiceItem,
} from "./actions";

export default async function AdminServicesPage({
  searchParams,
}: {
  searchParams: Promise<{ categoryId?: string }>;
}) {
  const { categoryId: selectedCategoryId } = await searchParams;

  const [categories, serviceItems, bookingsByService, agentsByService, extraMetaRows] = await Promise.all([
    db.serviceCategory.findMany({
      orderBy: [{ isActive: "desc" }, { sortOrder: "asc" }, { name: "asc" }],
      select: {
        id: true,
        name: true,
        slug: true,
        group: true,
        isActive: true,
        sortOrder: true,
        _count: { select: { services: true } },
      },
    }),
    db.service.findMany({
      where: selectedCategoryId ? { categoryId: selectedCategoryId } : undefined,
      orderBy: [{ categoryId: "asc" }, { isActive: "desc" }, { basePrice: "asc" }, { name: "asc" }],
      select: {
        id: true,
        categoryId: true,
        name: true,
        description: true,
        basePrice: true,
        isActive: true,
        category: { select: { name: true, sortOrder: true } },
        _count: { select: { bookings: true, agentServices: true } },
      },
    }),
    db.booking.groupBy({
      by: ["serviceId"],
      _count: { _all: true },
    }),
    db.agentService.groupBy({
      by: ["serviceId"],
      where: { isActive: true },
      _count: { _all: true },
    }),
    db
      .$queryRawUnsafe<
        Array<{ id: string; cluster: string | null; isPricePending: boolean | null; pricingMode: string | null }>
      >(`SELECT id, "cluster", "isPricePending", "pricingMode" FROM public."Service"`)
      .catch(() => []),
  ]);

  const metaById = new Map(extraMetaRows.map((m) => [m.id, m]));
  const bookingCountByService = new Map(bookingsByService.map((b) => [b.serviceId, b._count._all]));
  const agentCountByService = new Map(agentsByService.map((a) => [a.serviceId, a._count._all]));

  const categoryTotals = new Map<string, { bookings: number; agents: number }>();
  for (const svc of serviceItems) {
    const prev = categoryTotals.get(svc.categoryId) ?? { bookings: 0, agents: 0 };
    prev.bookings += bookingCountByService.get(svc.id) ?? 0;
    prev.agents += agentCountByService.get(svc.id) ?? 0;
    categoryTotals.set(svc.categoryId, prev);
  }

  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">
          Marketplace configuration
        </p>
        <h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">
          Services, clusters &amp; fixed pricing
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Manage categories, sub-clusters, and fixed service prices (no hourly multiplication). Set price to 0 to mark an item as Consultation Quote.
        </p>
      </div>

      {/* Category Table */}
      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <div className="flex items-center justify-between border-b border-[#F1EBDD] px-4 py-3">
          <h2 className="text-sm font-semibold text-[#0B1739]">Categories</h2>
          {selectedCategoryId && (
            <a href="/admin/services" className="text-xs font-semibold text-[#9B6A00] hover:underline">
              Show all categories
            </a>
          )}
        </div>
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Name</th>
              <th className="px-4 py-2.5">Group</th>
              <th className="px-4 py-2.5">Services</th>
              <th className="px-4 py-2.5">Bookings</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {categories.map((cat) => {
              const totals = categoryTotals.get(cat.id);
              const isSelected = selectedCategoryId === cat.id;
              return (
                <tr
                  key={cat.id}
                  className={`border-t border-[#F1EBDD] transition hover:bg-[#FFFCF5] ${isSelected ? "bg-[#FFF9EA]" : ""}`}
                >
                  <td className="px-4 py-2.5 font-medium text-[#0B1739]">
                    <a href={`/admin/services?categoryId=${cat.id}`} className="hover:underline">
                      {cat.name}
                    </a>
                  </td>
                  <td className="px-4 py-2.5 text-slate-500">{cat.group ?? "—"}</td>
                  <td className="px-4 py-2.5">{cat._count.services}</td>
                  <td className="px-4 py-2.5">{totals?.bookings ?? 0}</td>
                  <td className="px-4 py-2.5">
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs ${
                        cat.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                      }`}
                    >
                      {cat.isActive ? "Active" : "Inactive"}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-right">
                    <form action={toggleServiceActive.bind(null, cat.id)} className="inline">
                      <button className="text-xs font-medium text-teal-600 hover:underline">
                        {cat.isActive ? "Deactivate" : "Activate"}
                      </button>
                    </form>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Individual Service Items + Clusters + Fixed Price Editor */}
      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <div className="border-b border-[#F1EBDD] px-4 py-3">
          <h2 className="text-sm font-semibold text-[#0B1739]">
            Service Items ({serviceItems.length})
          </h2>
          <p className="text-xs text-slate-500">
            Update any item&apos;s cluster or fixed price (₹). Enter 0 for items that still require a consultation quote.
          </p>
        </div>
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Category / Service</th>
              <th className="px-4 py-2.5">Cluster &amp; Fixed Price (₹)</th>
              <th className="px-4 py-2.5">Agents / Bookings</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {serviceItems.map((svc) => {
              const meta = metaById.get(svc.id);
              const clusterValue = meta?.cluster ?? "";
              const quotePending = Boolean(meta?.isPricePending) || svc.basePrice <= 0;
              const priceInr = svc.basePrice > 0 ? Math.round(svc.basePrice / 100) : 0;
              return (
                <tr key={svc.id} className="border-t border-[#F1EBDD] align-top hover:bg-[#FFFCF5]">
                  <td className="max-w-xs px-4 py-2.5">
                    <p className="text-[11px] font-semibold uppercase tracking-wide text-[#9B6A00]">
                      {svc.category.name}
                    </p>
                    <p className="font-medium text-[#0B1739]">{svc.name}</p>
                    {svc.description && (
                      <p className="mt-0.5 text-xs text-slate-500">{svc.description}</p>
                    )}
                    <p className="mt-1 text-xs font-semibold text-[#0B1739]">
                      Current: {quotePending ? "Consultation Quote" : formatRs(svc.basePrice)}
                    </p>
                  </td>
                  <td className="px-4 py-2.5">
                    <form action={updateServiceItem.bind(null, svc.id)} className="flex flex-wrap items-center gap-2">
                      <input
                        name="cluster"
                        defaultValue={clusterValue}
                        placeholder="Cluster name"
                        className="w-44 rounded-lg border border-[#DCCFB8] bg-[#FFFCF5] px-2.5 py-1.5 text-xs outline-none focus:border-[#F4B624]"
                      />
                      <input
                        name="basePriceInr"
                        type="number"
                        min={0}
                        step={1}
                        defaultValue={priceInr}
                        placeholder="₹ price"
                        className="w-24 rounded-lg border border-[#DCCFB8] bg-[#FFFCF5] px-2.5 py-1.5 text-xs outline-none focus:border-[#F4B624]"
                      />
                      <button className="rounded-lg bg-[#0B1739] px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-[#132352]">
                        Save
                      </button>
                    </form>
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-600">
                    <p>{svc._count.agentServices} agents</p>
                    <p>{svc._count.bookings} bookings</p>
                  </td>
                  <td className="px-4 py-2.5">
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs ${
                        svc.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                      }`}
                    >
                      {svc.isActive ? "Active" : "Inactive"}
                    </span>
                    {quotePending && (
                      <p className="mt-1 text-[11px] font-medium text-amber-700">Price pending</p>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-right">
                    <form action={toggleServiceItemActive.bind(null, svc.id)} className="inline">
                      <button className="text-xs font-medium text-teal-600 hover:underline">
                        {svc.isActive ? "Hide" : "Show"}
                      </button>
                    </form>
                  </td>
                </tr>
              );
            })}
            {serviceItems.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-6 text-center text-xs text-slate-400">
                  No service items found for this filter.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {/* Add Service Item */}
      <section className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <h2 className="mb-1 font-semibold text-[#0B1739]">Add a new service item</h2>
        <p className="mb-4 text-sm text-slate-500">
          Add a fixed-price service under a category and cluster.
        </p>
        <form action={createService} className="grid gap-3 sm:grid-cols-2">
          <select
            name="categoryId"
            required
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          >
            <option value="">Select category…</option>
            {categories.map((cat) => (
              <option key={cat.id} value={cat.id}>
                {cat.name}
              </option>
            ))}
          </select>
          <input
            name="cluster"
            placeholder="Cluster (e.g. Switch & Sockets)"
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <input
            name="name"
            placeholder="Service name"
            required
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <input
            name="basePriceInr"
            type="number"
            min={0}
            step={1}
            placeholder="Fixed price in ₹ (leave blank for quote)"
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <input
            name="description"
            placeholder="Description / inclusions / notes"
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624] sm:col-span-2"
          />
          <label className="flex items-center gap-2 text-xs text-slate-600 sm:col-span-2">
            <input name="isPricePending" type="checkbox" className="h-4 w-4 rounded border-slate-300" />
            Mark as Consultation Quote (price finalized after inspection)
          </label>
          <button className="self-start rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#132352] sm:col-span-2">
            Create service item
          </button>
        </form>
      </section>

      {/* Add Category */}
      <section className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <h2 className="mb-1 font-semibold text-[#0B1739]">Add a new category</h2>
        <p className="mb-4 text-sm text-slate-500">
          Create a top-level marketplace category when expanding beyond Electricians, Plumbers &amp; House Cleaning.
        </p>
        <form action={createCategory} className="grid gap-3 sm:grid-cols-3">
          <input
            name="name"
            placeholder="Category name"
            required
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <input
            name="group"
            placeholder="Group (e.g. Home Repairs)"
            defaultValue="Home Repairs"
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <input
            name="sortOrder"
            type="number"
            defaultValue={10}
            placeholder="Sort order"
            className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]"
          />
          <button className="self-start rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#132352] sm:col-span-3">
            Create category
          </button>
        </form>
      </section>
    </div>
  );
}
