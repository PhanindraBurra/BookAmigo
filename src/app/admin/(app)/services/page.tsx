import { db } from "@/lib/db";
import { toggleServiceActive, createService } from "./actions";

export default async function AdminServicesPage() {
  const services = await db.serviceCategory.findMany({
    orderBy: [{ group: "asc" }, { sortOrder: "asc" }],
    select: {
      id: true,
      name: true,
      group: true,
      isActive: true,
      sortOrder: true,
      _count: { select: { services: true } },
    },
  });

  return (
    <div className="flex flex-col gap-6">
      <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Marketplace configuration</p><h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Services & catalogue</h1><p className="mt-1 text-sm text-slate-500">Keep the service menu clear, bookable and commercially ready.</p></div>

      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Name</th>
              <th className="px-4 py-2.5">Group</th>
              <th className="px-4 py-2.5">Agents</th>
              <th className="px-4 py-2.5">Bookings</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {services.map((s) => (
              <tr key={s.id} className="border-t border-[#F1EBDD] transition hover:bg-[#FFFCF5]">
                <td className="px-4 py-2.5">{s.name}</td>
                <td className="px-4 py-2.5 text-slate-500">{s.group}</td>
                <td className="px-4 py-2.5">{s._count.services}</td>
                <td className="px-4 py-2.5">—</td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      s.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                    }`}
                  >
                    {s.isActive ? "Active" : "Inactive"}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <form action={toggleServiceActive.bind(null, s.id)}>
                    <button className="text-xs font-medium text-teal-600 hover:underline">
                      {s.isActive ? "Deactivate" : "Activate"}
                    </button>
                  </form>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <section className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <h2 className="mb-1 font-semibold text-[#0B1739]">Add a new service category</h2><p className="mb-4 text-sm text-slate-500">New categories become available to professional assignment workflows.</p>
        <form action={createService} className="grid gap-2 sm:grid-cols-2">
          <input name="name" placeholder="Name" required className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]" />
          <input name="group" placeholder="Group (e.g. Home care)" required className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]" />
          <input name="minDuration" type="number" defaultValue={60} placeholder="Min duration (mins)" className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624]" />
          <input name="description" placeholder="Description" className="rounded-xl border border-[#DCCFB8] bg-[#FFFCF5] px-3 py-2 text-sm outline-none focus:border-[#F4B624] sm:col-span-2" />
          <button className="self-start rounded-xl bg-[#0B1739] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#132352] sm:col-span-2">
            Create service
          </button>
        </form>
      </section>
    </div>
  );
}
