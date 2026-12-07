import Link from "next/link";
import { notFound } from "next/navigation";
import { Star, BadgeCheck, MapPin, Clock } from "lucide-react";
import { db } from "@/lib/db";
import { BOOKABLE_AGENT } from "@/lib/agents";
import { getSession } from "@/lib/auth";
import { getCustomerLocation } from "@/lib/customerLocation";
import { agentCoverage, formatKm } from "@/lib/geo";
import { FavoriteButton } from "./FavoriteButton";
import { formatRsShort } from "@/lib/money";

import { describeWeek } from "@/lib/weeklyHours";

export default async function ProviderProfilePage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const session = await getSession();

  const [agent, reviews] = await Promise.all([
    db.agentProfile.findFirst({
      where: { id, ...BOOKABLE_AGENT },
      include: {
        services: { include: { service: true } },
        availability: { where: { active: true }, orderBy: { id: "asc" } },
      },
    }),
    db.review.findMany({
      where: { booking: { agentId: id } },
      orderBy: { createdAt: "desc" },
      take: 10,
    }),
  ]);
  if (!agent) notFound();
  const week = describeWeek([]);

  const near = session?.role === "CUSTOMER" ? await getCustomerLocation() : null;
  const coverage = near ? agentCoverage({ lat: near.lat, lng: near.lng }, 10, { lat: near.lat, lng: near.lng }) : { withinCoverage: true, distanceKm: null };

  const isFavorite = false;

  return (
    <div className="flex flex-col gap-5 pb-4">
      <Link href="/customer/home" className="text-sm text-slate-400 hover:text-slate-600">
        &larr; Back
      </Link>

      <div className="flex items-start gap-4">
        <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-full bg-slate-200 text-xl font-semibold text-slate-600">
          {(agent.name ?? "P").slice(0, 1)}
        </div>
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-1.5">
            <h1 className="text-xl font-bold text-slate-900">{agent.name ?? "Professional"}</h1>
            {agent.verificationStatus === "APPROVED" && (
              <BadgeCheck className="h-5 w-5 text-teal-600" aria-label="Verified" />
            )}
          </div>
          <div className="mt-1 flex items-center gap-1 text-sm text-amber-600">
            <Star className="h-4 w-4 fill-amber-500 text-amber-500" />
            {reviews.length > 0 ? `${reviews.length} reviews` : "New professional"}
          </div>
          <div className="mt-1 flex items-center gap-1 text-sm text-slate-500">
            <MapPin className="h-4 w-4" />
            {coverage.distanceKm != null ? `${formatKm(coverage.distanceKm)} away` : "Local"} &middot;{" "}
            {agent.experienceYears ?? 0} yrs experience
          </div>
          {!coverage.withinCoverage && near && (
            <p className="mt-2 rounded-lg bg-amber-50 px-3 py-2 text-xs text-amber-800">
              {agent.name ?? "This professional"} doesn&rsquo;t cover your selected location. Switch address at the top to book for another location.
            </p>
          )}
        </div>
        <FavoriteButton agentId={agent.id} initialFavorite={isFavorite} />
      </div>

      {agent.bio && (
        <section>
          <h2 className="mb-1 font-semibold text-slate-900">About</h2>
          <p className="text-sm text-slate-600">{agent.bio}</p>
        </section>
      )}

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Services & pricing</h2>
        <div className="flex flex-col gap-2">
          {agent.services.map((s) => (
            <div
              key={s.id}
              className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-3"
            >
              <div>
                <p className="font-medium text-slate-900">{s.service.name}</p>
                <p className="text-xs text-slate-500">
                  {formatRsShort(s.price)}/hr
                </p>
              </div>
              {agent.verificationStatus === "APPROVED" ? (
                <Link
                  href={`/customer/book/${s.id}`}
                  className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700"
                >
                  Book Now
                </Link>
              ) : (
                <span className="text-xs text-amber-600">Pending verification</span>
              )}
            </div>
          ))}
        </div>
      </section>

      <section>
        <h2 className="mb-2 flex items-center gap-1.5 font-semibold text-slate-900">
          <Clock className="h-4 w-4" /> Availability
        </h2>
        {!week ? (
          <p className="text-sm text-slate-500">No availability set.</p>
        ) : (
          <p className="text-sm text-slate-600">{week}</p>
        )}
      </section>

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Reviews</h2>
        {reviews.length === 0 && (
          <p className="text-sm text-slate-500">No reviews yet.</p>
        )}
        <div className="flex flex-col gap-2">
          {reviews.map((r) => (
            <div key={r.id} className="rounded-xl border border-slate-200 bg-white p-3">
              <div className="flex items-center gap-1 text-amber-600">
                {Array.from({ length: 5 }).map((_, i) => (
                  <Star
                    key={i}
                    className={`h-3.5 w-3.5 ${
                      i < r.rating ? "fill-amber-500 text-amber-500" : "text-slate-200"
                    }`}
                  />
                ))}
              </div>
              {r.comment && <p className="mt-1 text-sm text-slate-600">{r.comment}</p>}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
