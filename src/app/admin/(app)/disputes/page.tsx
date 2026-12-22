import { format } from "date-fns";
import { db } from "@/lib/db";
import { openDispute, advanceDispute, resolveDispute, updateSupportTicketStatus } from "./actions";
import { AdminPageHeader } from "@/components/admin/AdminPageHeader";
import { AdminPanel } from "@/components/admin/AdminPanel";

const DISPUTE_COLOR: Record<string, string> = {
  OPEN: "bg-rose-100 text-rose-800",
  IN_REVIEW: "bg-amber-100 text-amber-800",
  RESOLVED: "bg-emerald-100 text-emerald-800",
  CLOSED: "bg-slate-200 text-slate-700",
};

export default async function AdminDisputesPage() {
  const [disputes, eligibleBookings, supportCases] = await Promise.all([
    db.dispute.findMany({
      include: {
        booking: {
          select: {
            id: true,
            service: { select: { name: true } },
            agent: { select: { name: true } },
            customer: { select: { customerProfile: { select: { name: true } } } },
          },
        },
      },
      orderBy: { createdAt: "desc" },
    }),
    db.booking.findMany({
      where: { status: { in: ["COMPLETED", "DISPUTED"] }, dispute: null },
      select: {
        id: true,
        service: { select: { name: true } },
        customer: { select: { customerProfile: { select: { name: true } } } },
      },
      orderBy: { createdAt: "desc" },
      take: 50,
    }),
    db.supportTicket.findMany({
      include: {
        user: {
          select: {
            name: true,
            phone: true,
            email: true,
            agentProfile: { select: { name: true } },
          },
        },
      },
      orderBy: { createdAt: "desc" },
      take: 50,
    }),
  ]);

  return (
    <div className="flex flex-col gap-4">
      <AdminPageHeader eyebrow="Service quality" title="Disputes" description="Resolve customer and professional issues with a clear audit trail." />

      <AdminPanel className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Booking</th>
              <th className="px-4 py-2.5">Raised by</th>
              <th className="px-4 py-2.5">Category</th>
              <th className="px-4 py-2.5">Status</th>
              <th className="px-4 py-2.5">Resolution</th>
              <th className="px-4 py-2.5"></th>
            </tr>
          </thead>
          <tbody>
            {disputes.map((d) => (
              <tr key={d.id} className="border-t border-slate-100 align-top">
                <td className="px-4 py-2.5">
                  <p className="font-medium">{d.booking.service.name}</p>
                  <p className="text-xs text-slate-400">
                    #{d.booking.id.slice(-8).toUpperCase()} &middot; {d.booking.customer.customerProfile?.name ?? "—"}
                    {d.booking.agent ? ` / ${d.booking.agent.name}` : ""}
                  </p>
                  <p className="text-xs text-slate-400">{format(d.createdAt, "d MMM yyyy, h:mm a")}</p>
                </td>
                <td className="px-4 py-2.5 capitalize text-slate-500">{d.raisedBy}</td>
                <td className="px-4 py-2.5 text-slate-600">{d.category}</td>
                <td className="px-4 py-2.5">
                  <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-xs font-medium ${DISPUTE_COLOR[d.status] ?? "bg-slate-100 text-slate-700"}`}>
                    {d.status.replaceAll("_", " ")}
                  </span>
                </td>
                <td className="px-4 py-2.5 max-w-xs text-slate-500">{d.resolution ?? "—"}</td>
                <td className="px-4 py-2.5">
                  {d.status === "OPEN" && (
                    <form action={advanceDispute.bind(null, d.id)}>
                      <button className="text-xs font-medium text-teal-600 hover:underline">Mark in review</button>
                    </form>
                  )}
                  {(d.status === "OPEN" || d.status === "IN_REVIEW") && (
                    <details className="mt-1">
                      <summary className="cursor-pointer text-xs font-medium text-slate-600 hover:underline">
                        Resolve
                      </summary>
                      <form action={resolveDispute.bind(null, d.id)} className="mt-2 flex flex-col gap-1.5">
                        <select name="finalStatus" defaultValue="RESOLVED" className="rounded-lg border border-slate-300 px-2 py-1 text-xs">
                          <option value="RESOLVED">Resolved</option>
                          <option value="CLOSED">Closed</option>
                        </select>
                        <textarea
                          name="resolution"
                          required
                          placeholder="Resolution note"
                          className="w-48 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                        />
                        <button className="self-start rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white">
                          Save
                        </button>
                      </form>
                    </details>
                  )}
                </td>
              </tr>
            ))}
            {disputes.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-6 text-center text-slate-400">
                  No disputes yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </AdminPanel>

      <AdminPanel className="p-5">
        <h2 className="mb-3 font-semibold text-slate-900">Open a dispute</h2>
        <form action={openDispute} className="grid gap-2 sm:grid-cols-4">
          <select name="bookingId" required className="rounded-lg border border-slate-300 px-3 py-2 text-sm sm:col-span-2">
            <option value="">Select a booking&hellip;</option>
            {eligibleBookings.map((b) => (
              <option key={b.id} value={b.id}>
                #{b.id.slice(-8).toUpperCase()} &mdash; {b.service.name} ({b.customer.customerProfile?.name ?? "—"})
              </option>
            ))}
          </select>
          <select name="raisedBy" className="rounded-lg border border-slate-300 px-3 py-2 text-sm">
            <option value="customer">Customer</option>
            <option value="agent">Agent</option>
            <option value="admin">Admin</option>
          </select>
          <input
            name="category"
            placeholder="Category / reason"
            required
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <button className="self-start rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white sm:col-span-4 sm:justify-self-start">
            Open dispute
          </button>
        </form>
        {eligibleBookings.length === 0 && (
          <p className="mt-2 text-xs text-slate-400">
            No completed bookings are currently eligible for a new dispute.
          </p>
        )}
      </AdminPanel>

      <AdminPanel className="overflow-x-auto">
        <div className="border-b border-slate-100 px-4 py-3">
          <h2 className="font-semibold text-slate-900">Payment &amp; Support Cases</h2>
          <p className="text-xs text-slate-500">
            Tracked payment support queries from Agents and Customers, including WhatsApp escalation state.
          </p>
        </div>
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">Case</th>
              <th className="px-4 py-2.5">User / Role</th>
              <th className="px-4 py-2.5">Category &amp; Refs</th>
              <th className="px-4 py-2.5">Query</th>
              <th className="px-4 py-2.5">WhatsApp</th>
              <th className="px-4 py-2.5">Status &amp; Update</th>
            </tr>
          </thead>
          <tbody>
            {supportCases.map((ticket) => {
              const displayName =
                ticket.user.agentProfile?.name ?? ticket.user.name ?? ticket.user.phone ?? ticket.user.email ?? ticket.userId;
              return (
                <tr key={ticket.id} className="border-t border-slate-100 align-top">
                  <td className="px-4 py-2.5">
                    <p className="font-medium text-slate-900">
                      {ticket.caseReference ?? `#${ticket.id.slice(-8).toUpperCase()}`}
                    </p>
                    <p className="text-xs text-slate-400">{format(ticket.createdAt, "d MMM yyyy, h:mm a")}</p>
                    {ticket.evidencePaths.length > 0 && (
                      <p className="text-xs text-teal-700">{ticket.evidencePaths.length} attachment(s)</p>
                    )}
                  </td>
                  <td className="px-4 py-2.5">
                    <p className="font-medium text-slate-700">{displayName}</p>
                    <p className="text-xs uppercase text-slate-400">{ticket.userRole}</p>
                  </td>
                  <td className="px-4 py-2.5 text-xs text-slate-600">
                    <p className="font-medium text-slate-800">{ticket.category.replaceAll("_", " ")}</p>
                    {ticket.bookingId && <p>Booking: #{ticket.bookingId.slice(-8).toUpperCase()}</p>}
                    {ticket.paymentReference && <p>Pay Ref: {ticket.paymentReference}</p>}
                    {ticket.transactionReference && <p>Txn Ref: {ticket.transactionReference}</p>}
                  </td>
                  <td className="px-4 py-2.5 max-w-xs text-xs text-slate-600">
                    <p className="font-medium text-slate-800">{ticket.subject}</p>
                    <p className="mt-0.5 line-clamp-3 text-slate-500">{ticket.message}</p>
                    {ticket.adminNote && (
                      <p className="mt-1 rounded bg-slate-50 p-1.5 text-slate-700">Note: {ticket.adminNote}</p>
                    )}
                  </td>
                  <td className="px-4 py-2.5 text-xs">
                    <span className="inline-flex items-center rounded-full bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                      {ticket.whatsappEscalationStatus}
                    </span>
                  </td>
                  <td className="px-4 py-2.5">
                    <span
                      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${DISPUTE_COLOR[ticket.status] ?? "bg-slate-100 text-slate-700"}`}
                    >
                      {ticket.status.replaceAll("_", " ")}
                    </span>
                    <details className="mt-1">
                      <summary className="cursor-pointer text-xs font-medium text-slate-600 hover:underline">
                        Manage case
                      </summary>
                      <form action={updateSupportTicketStatus.bind(null, ticket.id)} className="mt-2 flex flex-col gap-1.5">
                        <select
                          name="status"
                          defaultValue={ticket.status}
                          className="rounded-lg border border-slate-300 px-2 py-1 text-xs"
                        >
                          <option value="OPEN">Open</option>
                          <option value="IN_REVIEW">In review</option>
                          <option value="RESOLVED">Resolved</option>
                          <option value="CLOSED">Closed</option>
                        </select>
                        <textarea
                          name="adminNote"
                          defaultValue={ticket.adminNote ?? ""}
                          placeholder="Resolution / support note"
                          className="w-48 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                        />
                        <button className="self-start rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white">
                          Update case
                        </button>
                      </form>
                    </details>
                  </td>
                </tr>
              );
            })}
            {supportCases.length === 0 && (
              <tr>
                <td colSpan={6} className="px-4 py-6 text-center text-slate-400">
                  No payment support cases yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </AdminPanel>
    </div>
  );
}
