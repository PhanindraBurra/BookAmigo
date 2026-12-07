import Link from "next/link";
import { Search, Star, BadgeCheck } from "lucide-react";
import { db } from "@/lib/db";
import { BOOKABLE_AGENT } from "@/lib/agents";
import { getServiceIcon } from "@/lib/icons";
import { getSession } from "@/lib/auth";
import { getCustomerLocation } from "@/lib/customerLocation";
import { agentCoverage, formatKm } from "@/lib/geo";
import { formatRsShort } from "@/lib/money";

export const dynamic = "force-dynamic";
import { couponBenefit, couponTerms } from "@/lib/coupons";

export default async function CustomerHomePage() {
  const session = await getSession();
  const near = session ? await getCustomerLocation() : null;

  const [categories, topAgents, coupons, banner, testimonials, faqs] = await Promise.all([
    db.serviceCategory.findMany({
      where: { isActive: true },
      orderBy: { sortOrder: "asc" },
    }),
    db.agentProfile.findMany({
      where: BOOKABLE_AGENT,
      orderBy: { createdAt: "desc" },
      take: 40,
      include: { services: { include: { service: true }, take: 1 } },
    }),
    db.coupon.findMany({
      where: { active: true, validFrom: { lte: new Date() }, validTo: { gte: new Date() } },
      take: 3,
    }),
    db.banner.findFirst({ where: { isActive: true }, orderBy: { sortOrder: "asc" } }),
    db.testimonial.findMany({ where: { isActive: true }, orderBy: { createdAt: "desc" }, take: 6 }),
    db.faq.findMany({ where: { isActive: true }, orderBy: { sortOrder: "asc" } }),
  ]);

  // Top-rated professionals who actually serve the customer's address.
  const featuredAgents = topAgents
    .map((a) => ({
      ...a,
      ...(near ? agentCoverage({ lat: near.lat, lng: near.lng }, 10, { lat: near.lat, lng: near.lng }) : { withinCoverage: true, distanceKm: null }),
    }))
    .filter((a) => a.withinCoverage)
    .slice(0, 6);

  return (
    <div className="flex flex-col gap-8">
      <section className="rounded-2xl bg-gradient-to-r from-teal-700 to-teal-600 p-6 text-white">
        <h1 className="text-2xl font-bold">{banner?.title ?? "Trusted help, right at home"}</h1>
        <p className="mt-1 text-teal-50">
          Verified professionals for cleaning, repairs, care and more.
        </p>
        <form action="/customer/search" className="mt-4 flex gap-2">
          <div className="flex flex-1 items-center gap-2 rounded-xl bg-white px-3 py-2.5">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              name="q"
              placeholder="Search services or providers"
              className="w-full text-sm text-slate-900 outline-none placeholder:text-slate-400"
            />
          </div>
          <button className="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-medium">
            Search
          </button>
        </form>
      </section>

      <section>
        <h2 className="mb-3 text-lg font-semibold text-slate-900">Categories</h2>
        <div className="grid grid-cols-3 gap-3 sm:grid-cols-4">
          {categories.map((c) => {
            const Icon = getServiceIcon(c.icon);
            return (
              <Link
                key={c.id}
                href={`/customer/services/${c.id}`}
                className="flex flex-col items-center gap-2 rounded-xl border border-slate-200 bg-white p-3 text-center transition hover:border-teal-400 hover:shadow-sm"
              >
                <div className="flex h-10 w-10 items-center justify-center rounded-full bg-teal-50 text-teal-600">
                  <Icon />
                </div>
                <span className="text-xs font-medium text-slate-700">{c.name}</span>
              </Link>
            );
          })}
        </div>
      </section>

      {coupons.length > 0 && (
        <section>
          <h2 className="mb-3 text-lg font-semibold text-slate-900">Offers for you</h2>
          <div className="flex gap-3 overflow-x-auto pb-1">
            {coupons.map((c) => (
              <div
                key={c.id}
                className="min-w-[220px] rounded-xl border border-dashed border-gold-500 bg-gold-50 p-4"
              >
                <p className="font-mono text-sm font-bold text-teal-700">{c.code}</p>
                <p className="mt-1 text-sm font-medium text-teal-800">{couponBenefit(c)}</p>
                <p className="mt-1 text-xs text-teal-600">{couponTerms(c)}</p>
              </div>
            ))}
          </div>
        </section>
      )}

      {featuredAgents.length > 0 && (
      <section>
        <h2 className="mb-3 text-lg font-semibold text-slate-900">Featured professionals</h2>
        <div className="grid gap-3 sm:grid-cols-2">
          {featuredAgents.map((agent) => {
            const primary = agent.services[0];
            return (
              <Link
                key={agent.id}
                href={`/customer/providers/${agent.id}`}
                className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-3 transition hover:border-teal-400 hover:shadow-sm"
              >
                <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
                  {(agent.name ?? "Professional").slice(0, 1)}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-1">
                    <p className="truncate font-medium text-slate-900">{agent.name}</p>
                    <BadgeCheck className="h-4 w-4 shrink-0 text-teal-600" />
                  </div>
                  <p className="truncate text-xs text-slate-500">
                    {primary?.service.name ?? "Service professional"}
                  </p>
                  <div className="mt-0.5 flex items-center gap-1 text-xs text-amber-600">
                    <Star className="h-3.5 w-3.5 fill-amber-500 text-amber-500" />
                    —
                    {agent.distanceKm != null && <span className="text-slate-500">&middot; {formatKm(agent.distanceKm)} away</span>}
                  </div>
                </div>
                {primary && (
                  <p className="shrink-0 text-sm font-semibold text-slate-900">
                    {formatRsShort(primary.service.basePrice)}/hr
                  </p>
                )}
              </Link>
            );
          })}
        </div>
      </section>
      )}

      {testimonials.length > 0 && (
        <section>
          <h2 className="mb-3 text-lg font-semibold text-slate-900">What customers say</h2>
          <div className="flex gap-3 overflow-x-auto pb-1">
            {testimonials.map((t) => (
              <div key={t.id} className="min-w-[240px] rounded-xl border border-slate-200 bg-white p-4">
                <div className="flex items-center gap-1 text-amber-500">
                  {Array.from({ length: t.rating }).map((_, i) => (
                    <Star key={i} className="h-3.5 w-3.5 fill-amber-500 text-amber-500" />
                  ))}
                </div>
                <p className="mt-2 text-sm text-slate-700">&ldquo;{t.quote}&rdquo;</p>
                <p className="mt-2 text-xs font-medium text-slate-500">{t.author}</p>
              </div>
            ))}
          </div>
        </section>
      )}

      {faqs.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-4">
          <h2 className="text-lg font-semibold text-slate-900">FAQs</h2>
          <div className="mt-3 space-y-3 text-sm">
            {faqs.map((f) => (
              <div key={f.id}>
                <p className="font-medium text-slate-800">{f.question}</p>
                <p className="text-slate-500">{f.answer}</p>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
