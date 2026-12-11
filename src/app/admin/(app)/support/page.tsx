import { format } from "date-fns";
import { db } from "@/lib/db";
import { updateSupportTicket } from "./actions";

export default async function AdminSupportPage() {
  const tickets = await db.supportTicket.findMany({ orderBy: { createdAt: "desc" }, take: 100 });
  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-[#B8860B]">Customer care</p>
        <h1 className="mt-1 text-3xl font-semibold tracking-tight text-[#0B1739]">Support requests</h1>
        <p className="mt-1 text-sm text-slate-500">Review payment and booking questions with account-scoped references.</p>
      </div>
      <div className="overflow-x-auto rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
        <table className="w-full text-left text-sm">
          <thead className="bg-[#FAF6EE] text-xs uppercase tracking-wide text-slate-500"><tr><th className="px-4 py-3">Subject</th><th className="px-4 py-3">Account</th><th className="px-4 py-3">Booking</th><th className="px-4 py-3">Status</th><th className="px-4 py-3">Created</th></tr></thead>
          <tbody>{tickets.map((ticket) => <tr key={ticket.id} className="border-t border-[#F1EBDD] align-top hover:bg-[#FFFCF5]"><td className="px-4 py-3"><p className="font-medium text-slate-900">{ticket.subject}</p><p className="mt-1 max-w-md text-xs text-slate-500">{ticket.message}</p></td><td className="px-4 py-3 text-xs text-slate-500">{ticket.userId.slice(-8)}</td><td className="px-4 py-3 text-xs text-slate-500">{ticket.bookingId ? `#${ticket.bookingId.slice(-8).toUpperCase()}` : "—"}</td><td className="px-4 py-3"><span className="rounded-full bg-amber-100 px-2.5 py-1 text-xs font-medium text-amber-800">{ticket.status}</span></td><td className="px-4 py-3 text-xs text-slate-500">{format(ticket.createdAt, "d MMM yyyy, h:mm a")}</td><td className="px-4 py-3"><form action={updateSupportTicket.bind(null, ticket.id)} className="flex gap-2"><select name="status" defaultValue={ticket.status} className="rounded-lg border border-[#EDE4D3] px-2 py-1 text-xs"><option>OPEN</option><option>IN_REVIEW</option><option>RESOLVED</option></select><button className="rounded-lg bg-[#0B1739] px-2 py-1 text-xs font-semibold text-white">Save</button></form></td></tr>)}{tickets.length === 0 && <tr><td colSpan={6} className="px-4 py-8 text-center text-slate-400">No support requests yet.</td></tr>}</tbody>
        </table>
      </div>
    </div>
  );
}
