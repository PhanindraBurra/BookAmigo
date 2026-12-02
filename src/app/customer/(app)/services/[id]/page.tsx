import Link from "next/link";
import { notFound } from "next/navigation";
import { Star, BadgeCheck, MapPin } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { getCustomerLocation } from "@/lib/customerLocation";
import { agentCoverage, formatKm } from "@/lib/geo";
import { Prisma } from "@/generated/prisma/client";
import { BOOKABLE_AGENT } from "@/lib/agents";
import { formatRsShort } from "@/lib/money";
import { logActivity } from "@/lib/activity";

const SORT_OPTIONS = [
  { value: "nearest", label: "Nearest" },
  { value: "rating", label: "Top rated" },
  { value: "price_asc", label: "Price: Low to High" },
  { value: "price_desc", label: "Price: High to Low" },
  { value: "experience", label: "Most experienced" },
];

export default async function ServiceProvidersPage({
  params,
  searchParams,
}: {
  params: Promise<{ id: string }>;
  searchParams: Promise<{ sort?: string; minRating?: string }>;
}) {
  const { id } = await params;
  const sp = await searchParams;

  const service = await db.serviceCategory.findUnique({ where: { id } });
  if (!service) notFound();

  const session = await getSession();
  const location = session ? await getCustomerLocation(session.userId) : null;
  const near = location?.point ?? null;

  const sort = sp.sort ?? (near ? "nearest" : "rating");
  const minRating = sp.minRating ? Number(sp.minRating) : 0;

  const agentOrder: Prisma.AgentServiceOrderByWithRelationInput =
    sort === "price_asc"
      ? { hourlyRate: "asc" }
      : sort === "price_desc"
      ? { hourlyRate: "desc" }
      : sort === "experience"
      ? { agent: { experienceYears: "desc" } }
      : { agent: { ratingAvg: "desc" } };

  const offerings = await db.agentService.findMany({
    where: {
      serviceId: id,
      agent: {
        ...BOOKABLE_AGENT,
        ratingAvg: { gte: minRating },
      },
    },
    include: { agent: true },
    orderBy: agentOrder,
  });

  // Only professionals whose travel radius covers the customer's address.
  const withDistance = offerings.map((o) => ({ ...o, ...agentCoverage(o.agent, near) }));
  const covering = withDistance.filter((o) => o.covers);
  const outOfRange = withDistance.length - covering.length;
  // Shows admin (Activity) demand that no one can serve yet. Once per
  // customer, service and area every 30 minutes, and not for rating filters.
  if (session?.role === "CUSTOMER" && covering.length === 0 && minRating === 0) {
    const where = location?.current ? `${location.current.label}, ${location.current.city}` : "no address saved";
    await logActivity(session.userId, "no_professionals", `${service.name} — ${where}`, 30);
  }

  if (sort === "nearest") {
    // Stable sort keeps the rating order among professionals with no distance.
    covering.sort((a, b) => (a.km ?? Infinity) - (b.km ?? Infinity));
  }

  return (
    <div className="flex flex-col gap-4">
      <div>
        <Link href="/customer/home" className="text-sm text-slate-400 hover:text-slate-600">
          &larr; Back
        </Link>
        <h1 className="mt-1 text-xl font-bold text-slate-900">{service.name}</h1>
        <p className="text-sm text-slate-500">{service.description}</p>
      </div>

      <form className="flex flex-wrap items-center gap-2 text-sm" action={`/customer/services/${id}`}>
        <select
          name="sort"
          defaultValue={sort}
          className="rounded-lg border border-slate-300 px-2.5 py-1.5"
        >
          {SORT_OPTIONS.map((o) => (
            <option key={o.value} value={o.value}>
              {o.label}
            </option>
          ))}
        </select>
        <select
          name="minRating"
          defaultValue={String(minRating)}
          className="rounded-lg border border-slate-300 px-2.5 py-1.5"
        >
          <option value="0">Any rating</option>
          <option value="3">3+ stars</option>
          <option value="4">4+ stars</option>
          <option value="4.5">4.5+ stars</option>
        </select>
        <button className="rounded-lg bg-slate-900 px-3 py-1.5 font-medium text-white">
          Apply
        </button>
      </form>

      {location?.current ? (
        <p className="flex items-center gap-1 text-xs text-slate-500">
          <MapPin className="h-3.5 w-3.5" />
          Showing professionals who serve {location.current.label}, {location.current.city}
          {outOfRange > 0 && ` · ${outOfRange} more ${outOfRange === 1 ? "doesn't" : "don't"} travel that far`}
        </p>
      ) : (
        <p className="text-xs text-slate-500">
          <Link href="/customer/profile" className="text-teal-700 underline">
            Add your address
          </Link>{" "}
          to see who serves your area and how far they are.
        </p>
      )}

      <div className="flex flex-col gap-3">
        {covering.length === 0 && (
          <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            {outOfRange > 0
              ? "No professionals for this service cover your address yet."
              : "No providers match these filters yet."}
          </p>
        )}
        {covering.map((o) => (
          <Link
            key={o.id}
            href={`/customer/providers/${o.agent.id}`}
            className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-3 transition hover:border-teal-400 hover:shadow-sm"
          >
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
              {o.agent.name.slice(0, 1)}
            </div>
            <div className="min-w-0 flex-1">
              <div className="flex items-center gap-1">
                <p className="truncate font-medium text-slate-900">{o.agent.name}</p>
                {o.agent.verificationStatus === "APPROVED" && (
                  <BadgeCheck className="h-4 w-4 shrink-0 text-teal-600" />
                )}
              </div>
              <p className="text-xs text-slate-500">
                {o.agent.experienceYears} yrs experience &middot;{" "}
                {o.km != null ? `${formatKm(o.km)} away` : o.agent.serviceArea}
              </p>
              <div className="mt-0.5 flex items-center gap-1 text-xs text-amber-600">
                <Star className="h-3.5 w-3.5 fill-amber-500 text-amber-500" />
                {o.agent.ratingAvg.toFixed(1)} ({o.agent.ratingCount}) &middot;{" "}
                {o.agent.completedJobs} jobs
              </div>
            </div>
            <p className="shrink-0 text-sm font-semibold text-slate-900">
              {formatRsShort(o.hourlyRate)}/hr
            </p>
          </Link>
        ))}
      </div>
    </div>
  );
}
