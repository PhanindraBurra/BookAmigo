import { db } from "@/lib/db";
import { toggleServiceActive, createService } from "./actions";

export default async function AdminServicesPage() {
  const services = await db.serviceCategory.findMany({
    orderBy: [{ group: "asc" }, { sortOrder: "asc" }],
    include: { _count: { select: { agentServices: true, bookings: true } } },
  });

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold text-slate-900">Services</h1>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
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
              <tr key={s.id} className="border-t border-slate-100">
                <td className="px-4 py-2.5">{s.name}</td>
                <td className="px-4 py-2.5 text-slate-500">{s.group}</td>
                <td className="px-4 py-2.5">{s._count.agentServices}</td>
                <td className="px-4 py-2.5">{s._count.bookings}</td>
                <td className="px-4 py-2.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs ${
                      s.active ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"
                    }`}
                  >
                    {s.active ? "Active" : "Inactive"}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <form action={toggleServiceActive.bind(null, s.id)}>
                    <button className="text-xs font-medium text-teal-600 hover:underline">
                      {s.active ? "Deactivate" : "Activate"}
                    </button>
                  </form>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Add a new service category</h2>
        <form action={createService} className="grid gap-2 sm:grid-cols-2">
          <input name="name" placeholder="Name" required className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="group" placeholder="Group (e.g. Home care)" required className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="minDuration" type="number" defaultValue={60} placeholder="Min duration (mins)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="description" placeholder="Description" className="rounded-lg border border-slate-300 px-3 py-2 text-sm sm:col-span-2" />
          <button className="self-start rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white sm:col-span-2">
            Create service
          </button>
        </form>
      </section>
    </div>
  );
}
