import Link from "next/link";
import { Search, Star } from "lucide-react";
import { db } from "@/lib/db";
import { BOOKABLE_AGENT } from "@/lib/agents";
import { getServiceIcon } from "@/lib/icons";
import { getSession } from "@/lib/auth";
import { getCustomerLocation } from "@/lib/customerLocation";
import { agentCoverage, formatKm } from "@/lib/geo";

export default async function SearchPage({
  searchParams,
}: {
  searchParams: Promise<{ q?: string }>;
}) {
  const { q } = await searchParams;
  const query = (q ?? "").trim();

  const session = await getSession();
  const near = session ? await getCustomerLocation() : null;

  const [categories, matchedAgents] = query
    ? await Promise.all([
        db.serviceCategory.findMany({
          where: { isActive: true, name: { contains: query, mode: "insensitive" } },
        }),
        db.agentProfile.findMany({
          where: {
            ...BOOKABLE_AGENT,
            name: { contains: query, mode: "insensitive" },
          },
          include: { services: { include: { service: true }, take: 1 } },
          take: 20,
        }),
      ])
    : [[], []];

  const agents = matchedAgents
    .map((a) => ({
      ...a,
      ...(near ? agentCoverage({ lat: near.lat, lng: near.lng }, 10, { lat: near.lat, lng: near.lng }) : { withinCoverage: true, distanceKm: null }),
    }))
    .filter((a) => a.withinCoverage);

  return (
    <div className="flex flex-col gap-5">
      <form action="/customer/search" className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2.5">
        <Search className="h-4 w-4 text-slate-400" />
        <input
          name="q"
          defaultValue={query}
          autoFocus
          placeholder="Search services or providers"
          className="w-full text-sm outline-none"
        />
      </form>

      {!query && <p className="text-sm text-slate-500">Try searching for a service or provider name.</p>}

      {query && categories.length === 0 && agents.length === 0 && (
        <p className="text-sm text-slate-500">No results for &ldquo;{query}&rdquo;.</p>
      )}

      {categories.length > 0 && (
        <section>
          <h2 className="mb-2 text-sm font-semibold text-slate-900">Services</h2>
          <div className="flex flex-col gap-2">
            {categories.map((c) => {
              const Icon = getServiceIcon(c.icon);
              return (
                <Link
                  key={c.id}
                  href={`/customer/services/${c.id}`}
                  className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-3"
                >
                  <Icon />
                  <span className="font-medium text-slate-900">{c.name}</span>
                </Link>
              );
            })}
          </div>
        </section>
      )}

      {agents.length > 0 && (
        <section>
          <h2 className="mb-2 text-sm font-semibold text-slate-900">Providers</h2>
          <div className="flex flex-col gap-2">
            {agents.map((a) => (
              <Link
                key={a.id}
                href={`/customer/providers/${a.id}`}
                className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-3"
              >
                <div className="flex h-10 w-10 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
                  {(a.name ?? "Professional").slice(0, 1)}
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium text-slate-900">{a.name}</p>
                  <p className="truncate text-xs text-slate-500">
                    {a.services[0]?.service.name}
                    {a.distanceKm != null && ` · ${formatKm(a.distanceKm)} away`}
                  </p>
                </div>
                <div className="flex items-center gap-1 text-xs text-amber-600">
                  <Star className="h-3.5 w-3.5 fill-amber-500 text-amber-500" />
                  —
                </div>
              </Link>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
