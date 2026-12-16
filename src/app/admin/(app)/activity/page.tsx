import Link from "next/link";
import { format } from "date-fns";
import { db } from "@/lib/db";
import { AdminPageHeader } from "@/components/admin/AdminPageHeader";
import { formatRs } from "@/lib/money";
import { statusLabel } from "@/lib/status";
import type { Prisma } from "@/generated/prisma/client";

// One timeline of what customers, professionals and admins did, built from
// the records each part of the app already keeps plus UserActivity (sign-ins,
// payment problems, services with no professional nearby).

const PER_SOURCE = 300;
const MAX_ROWS = 400;
const DAY_OPTIONS = [1, 7, 30, 90];

type Kind = "account" | "booking" | "payment" | "problem" | "admin";
type Row = {
  id: string;
  at: Date;
  userId: string | null;
  kind: Kind;
  text: string;
  detail?: string | null;
  device?: string | null;
};

const KIND_STYLE: Record<Kind, string> = {
  account: "bg-slate-100 text-slate-700",
  booking: "bg-blue-100 text-blue-800",
  payment: "bg-emerald-100 text-emerald-800",
  problem: "bg-rose-100 text-rose-800",
  admin: "bg-violet-100 text-violet-800",
};
const KIND_LABEL: Record<Kind, string> = {
  account: "Account",
  booking: "Booking",
  payment: "Payment",
  problem: "Problem",
  admin: "Admin",
};

const ACTIVITY_TEXT: Record<string, { text: string; kind: Kind }> = {
  login: { text: "Signed in", kind: "account" },
  logout: { text: "Signed out", kind: "account" },
  payment_failed: { text: "Payment failed", kind: "problem" },
  payment_cancelled: { text: "Closed the payment screen without paying", kind: "problem" },
  payment_error: { text: "Payment screen didn't open", kind: "problem" },
  booking_error: { text: "Couldn't book", kind: "problem" },
  no_professionals: { text: "Opened a service — no professional covers their address", kind: "problem" },
};

const ROLE_LABEL: Record<string, string> = {
  CUSTOMER: "Customer",
  AGENT: "Professional",
  ADMIN: "Super admin",
  REVIEWER: "Admin",
};

function humanize(action: string) {
  const s = action.replace(/_/g, " ");
  return s.charAt(0).toUpperCase() + s.slice(1);
}

function daysAgo(days: number) {
  return new Date(Date.now() - days * 24 * 60 * 60 * 1000);
}

function shortId(id: string) {
  return id.slice(-6);
}

export default async function AdminActivityPage({
  searchParams,
}: {
  searchParams: Promise<{ user?: string; who?: string; days?: string; show?: string }>;
}) {
  const sp = await searchParams;
  const userFilter = sp.user || null;
  const who = sp.who === "customers" || sp.who === "professionals" || sp.who === "admins" ? sp.who : "all";
  const days = DAY_OPTIONS.includes(Number(sp.days)) ? Number(sp.days) : 7;
  const problemsOnly = sp.show === "problems";
  const since = daysAgo(days);

  // The filtered person's professional profile id, for records keyed by it.
  const filteredAgent = userFilter
    ? await db.agentProfile.findUnique({ where: { userId: userFilter }, select: { id: true } })
    : null;

  const bookingWhere: Prisma.BookingWhereInput | undefined = userFilter
    ? { OR: [{ customerId: userFilter }, ...(filteredAgent ? [{ agentId: filteredAgent.id }] : [])] }
    : undefined;

  const [signups, activity, statusEvents, refunds, reviews, addresses, audits] = await Promise.all([
    db.user.findMany({
      where: { createdAt: { gte: since }, role: { not: "ADMIN" }, ...(userFilter ? { id: userFilter } : {}) },
      select: { id: true, role: true, createdAt: true },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.userActivity.findMany({
      where: { createdAt: { gte: since }, ...(userFilter ? { userId: userFilter } : {}) },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.bookingStatusEvent.findMany({
      where: { createdAt: { gte: since }, ...(bookingWhere ? { booking: bookingWhere } : {}) },
      include: {
        booking: {
          select: {
            id: true,
            customerId: true,
            totalAmount: true,
            service: { select: { name: true } },
            agent: { select: { userId: true, name: true } },
          },
        },
      },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.refund.findMany({
      where: { createdAt: { gte: since }, ...(bookingWhere ? { payment: { booking: bookingWhere } } : {}) },
      include: { payment: { select: { booking: { select: { id: true, customerId: true } } } } },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.review.findMany({
      where: { createdAt: { gte: since }, ...(bookingWhere ? { booking: bookingWhere } : {}) },
      include: { booking: { select: { customerId: true } }, agent: { select: { name: true } } },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.address.findMany({
      where: { createdAt: { gte: since }, ...(userFilter ? { customerId: userFilter } : {}) },
      select: { id: true, customerId: true, label: true, city: true, createdAt: true },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
    db.auditLog.findMany({
      where: {
        createdAt: { gte: since },
        ...(userFilter
          ? {
              OR: [
                { actorId: userFilter },
                { targetId: userFilter },
                ...(filteredAgent ? [{ targetId: filteredAgent.id }] : []),
              ],
            }
          : {}),
      },
      orderBy: { createdAt: "desc" },
      take: PER_SOURCE,
    }),
  ]);

  // Names for audit targets that are professionals.
  const agentTargets = await db.agentProfile.findMany({
    where: { id: { in: audits.filter((a) => a.targetType === "AgentProfile").map((a) => a.targetId).filter((id): id is string => Boolean(id)) } },
    select: { id: true, name: true },
  });
  const agentName = new Map(agentTargets.map((a) => [a.id, a.name]));
  const userTargets = await db.user.findMany({
    where: { id: { in: audits.filter((a) => a.targetType === "User").map((a) => a.targetId).filter((id): id is string => Boolean(id)) } },
    select: { id: true, name: true },
  });
  const userName = new Map(
    userTargets.map((u) => [u.id, u.name ?? undefined])
  );

  let rows: Row[] = [];

  for (const u of signups) {
    rows.push({
      id: `signup-${u.id}`,
      at: u.createdAt,
      userId: u.id,
      kind: "account",
      text: u.role === "AGENT" ? "Signed up as a professional" : "Signed up",
    });
  }

  for (const a of activity) {
    const meta = ACTIVITY_TEXT[a.action] ?? { text: humanize(a.action), kind: "account" as Kind };
    rows.push({ id: `act-${a.id}`, at: a.createdAt, userId: a.userId, kind: meta.kind, text: meta.text, detail: a.detail, device: a.device });
  }

  for (const e of statusEvents) {
    const b = e.booking;
    const service = b.service.name;
    const pro = b.agent?.name ?? "a professional";
    const ref = `booking ${shortId(b.id)}`;
    const byAgent = Boolean(e.actorId && b.agent && e.actorId === b.agent.userId);
    let text: string;
    let kind: Kind = "booking";
    switch (e.status) {
      case "PENDING_PAYMENT":
        text = `Started booking ${service} with ${pro} — ${formatRs(b.totalAmount)}, not paid yet`;
        break;
      case "AWAITING_AGENT":
        text = `Paid ${formatRs(b.totalAmount)} — ${service} booking sent to ${pro}`;
        kind = "payment";
        break;
      case "ACCEPTED":
        text = `Accepted the ${service} booking`;
        break;
      case "REJECTED":
        text = `Declined the ${service} booking`;
        break;
      case "CANCELLED":
        text = `${service} booking cancelled`;
        break;
      default:
        text = `${service} booking → ${statusLabel(e.status)}`;
    }
    rows.push({
      id: `ev-${e.id}`,
      at: e.createdAt,
      userId: byAgent ? b.agent!.userId : b.customerId,
      kind,
      text,
      detail: [e.note, ref].filter(Boolean).join(" · "),
    });
  }

  for (const r of refunds) {
    if (!r.payment) continue;
    rows.push({
      id: `ref-${r.id}`,
      at: r.createdAt,
      userId: r.payment.booking.customerId,
      kind: "payment",
      text: `Refund of ${formatRs(r.amount)} — ${r.status.toLowerCase()}`,
      detail: `${r.reason} · booking ${shortId(r.payment.booking.id)}`,
    });
  }

  for (const r of reviews) {
    rows.push({
      id: `rev-${r.id}`,
      at: r.createdAt,
      userId: r.booking.customerId,
      kind: "booking",
      text: `Rated ${r.agent?.name ?? "a professional"} ${r.rating}★`,
      detail: r.comment,
    });
  }

  for (const a of addresses) {
    rows.push({
      id: `addr-${a.id}`,
      at: a.createdAt,
      userId: a.customerId,
      kind: "account",
      text: "Added an address",
      detail: `${a.label}, ${a.city}`,
    });
  }

  for (const a of audits) {
    // Actions already say what they act on (coupon_created...); add the
    // person's name when the target is a professional or customer.
    const target =
      a.targetType === "AgentProfile" && a.targetId
        ? agentName.get(a.targetId)
        : a.targetType === "User" && a.targetId
        ? userName.get(a.targetId)
        : undefined;
    rows.push({
      id: `aud-${a.id}`,
      at: a.createdAt,
      userId: a.actorId,
      kind: "admin",
      text: target ? `${humanize(a.action)} — ${target}` : humanize(a.action),
      detail: a.reason,
    });
  }

  // Names, roles and contacts for everyone in the timeline.
  const userIds = [...new Set(rows.map((r) => r.userId).filter((id): id is string => !!id))];
  if (userFilter && !userIds.includes(userFilter)) userIds.push(userFilter);
  const users = await db.user.findMany({
    where: { id: { in: userIds } },
    select: {
      id: true,
      role: true,
      phone: true,
      email: true,
      customerProfile: { select: { name: true } },
      agentProfile: { select: { name: true } },
    },
  });
  const people = new Map(
    users.map((u) => [
      u.id,
      {
        role: u.role,
        name: u.customerProfile?.name ?? u.agentProfile?.name ?? ROLE_LABEL[u.role] ?? "—",
        contact: u.phone ?? u.email ?? "",
      },
    ])
  );

  const rolesFor: Record<string, string[]> = {
    customers: ["CUSTOMER"],
    professionals: ["AGENT"],
    admins: ["ADMIN", "REVIEWER"],
  };
  if (who !== "all") {
    rows = rows.filter((r) => r.userId && rolesFor[who].includes(people.get(r.userId)?.role ?? ""));
  }
  if (problemsOnly) rows = rows.filter((r) => r.kind === "problem");
  rows.sort((a, b) => b.at.getTime() - a.at.getTime());
  const truncated = rows.length > MAX_ROWS;
  rows = rows.slice(0, MAX_ROWS);

  const filteredPerson = userFilter ? people.get(userFilter) : null;
  const problemCount = rows.filter((r) => r.kind === "problem").length;

  function href(changes: Record<string, string | null>) {
    const params = new URLSearchParams();
    const current: Record<string, string | null> = {
      user: userFilter,
      who: who === "all" ? null : who,
      days: days === 7 ? null : String(days),
      show: problemsOnly ? "problems" : null,
      ...changes,
    };
    for (const [k, v] of Object.entries(current)) if (v) params.set(k, v);
    const qs = params.toString();
    return qs ? `/admin/activity?${qs}` : "/admin/activity";
  }

  const pill = (active: boolean) =>
    `rounded-full px-3 py-1.5 ${active ? "bg-slate-900 text-white" : "border border-slate-200 bg-white text-slate-600"}`;

  return (
    <div className="flex flex-col gap-4">
      <div>
        <AdminPageHeader eyebrow="Operations timeline" title="Activity" description="Follow recent account, booking and service events across the marketplace." />
        <p className="text-sm text-slate-500">
          Everything customers, professionals and admins did, newest first. Times are Indian time.
        </p>
      </div>

      {filteredPerson && (
        <div className="flex flex-wrap items-center gap-2 rounded-xl border border-teal-200 bg-teal-50 px-4 py-2.5 text-sm">
          <span>
            Showing only <strong>{filteredPerson.name}</strong>{" "}
            <span className="text-slate-500">{filteredPerson.contact}</span>
          </span>
          <Link href={href({ user: null })} className="font-medium text-teal-700 underline">
            Show everyone
          </Link>
        </div>
      )}

      <div className="flex flex-col gap-2 text-sm">
        <div className="flex flex-wrap gap-2">
          {(
            [
              ["all", "Everyone"],
              ["customers", "Customers"],
              ["professionals", "Professionals"],
              ["admins", "Admins"],
            ] as const
          ).map(([value, label]) => (
            <Link key={value} href={href({ who: value === "all" ? null : value })} className={pill(who === value)}>
              {label}
            </Link>
          ))}
          <Link href={href({ show: problemsOnly ? null : "problems" })} className={pill(problemsOnly)}>
            Problems only
          </Link>
        </div>
        <div className="flex flex-wrap gap-2">
          {DAY_OPTIONS.map((d) => (
            <Link key={d} href={href({ days: d === 7 ? null : String(d) })} className={pill(days === d)}>
              {d === 1 ? "Last 24 hours" : `Last ${d} days`}
            </Link>
          ))}
        </div>
      </div>

      <p className="text-xs text-slate-500">
        {rows.length} {rows.length === 1 ? "entry" : "entries"}
        {!problemsOnly && problemCount > 0 && ` · ${problemCount} problems`}
        {truncated && ` · showing the latest ${MAX_ROWS}, pick a shorter period or one person to see more`}
      </p>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2.5">When</th>
              <th className="px-4 py-2.5">Who</th>
              <th className="px-4 py-2.5">What</th>
              <th className="px-4 py-2.5">Details</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => {
              const person = r.userId ? people.get(r.userId) : null;
              return (
                <tr key={r.id} className="border-t border-slate-100 align-top">
                  <td className="whitespace-nowrap px-4 py-2.5 text-slate-500">{format(r.at, "d MMM, h:mm a")}</td>
                  <td className="px-4 py-2.5">
                    {person && r.userId ? (
                      <Link href={href({ user: r.userId })} className="hover:underline">
                        <span className="font-medium text-slate-900">{person.name}</span>
                        <span className="block text-xs text-slate-500">
                          {ROLE_LABEL[person.role]}
                          {person.contact && ` · ${person.contact}`}
                        </span>
                      </Link>
                    ) : (
                      <span className="text-slate-400">—</span>
                    )}
                  </td>
                  <td className="px-4 py-2.5">
                    <span className={`mr-2 rounded-full px-2 py-0.5 text-xs ${KIND_STYLE[r.kind]}`}>{KIND_LABEL[r.kind]}</span>
                    {r.text}
                  </td>
                  <td className="px-4 py-2.5 text-xs text-slate-500">
                    {r.detail}
                    {r.device && <span className="block text-slate-400">{r.device}</span>}
                  </td>
                </tr>
              );
            })}
            {rows.length === 0 && (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-center text-slate-500">
                  Nothing in this period.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
